package com.maixr.ae2_gvt.lgate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.lumina.ae2_gvt.hole.GravityHoleBlockEntity;
import com.maixr.ae2_gvt.hole.StellarHoles;
import com.maixr.ae2_gvt.trade.LGateTradeRecipe;
import com.maixr.ae2_gvt.trade.LGateTradeRecipes;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.network.PacketDistributor;

/** L-Gate core: structure repair detection, per-player 30 s trade sessions, 42-point unlock and portal travel. */
public final class LGateBlockEntity extends GravityHoleBlockEntity {
    public static final int UNLOCK_COUNT = 42;
    private static final int SESSION_TICKS = 600;
    private static final String NO_INTAKE = "ae2_gvt_lgate_no_intake";

    private int tradeCount;
    private boolean repaired;
    private boolean corrected;
    private boolean central;
    private final Map<UUID, Session> sessions = new LinkedHashMap<>();
    /** Players currently shown this gate's missing-cell wireframes; cleared as soon as it is repaired. */
    private final Set<UUID> highlightingPlayers = new HashSet<>();

    public LGateBlockEntity(BlockPos pos, BlockState state) {
        super(StellarHoles.L_GATE_BLOCK_ENTITY.get(), pos, state);
    }

    public int tradeCount() {
        return tradeCount;
    }

    public boolean repaired() {
        return repaired;
    }

    public int remainingForUnlock() {
        return Math.max(0, UNLOCK_COUNT - tradeCount);
    }

    public void markCentral() {
        central = true;
        setChanged();
    }

    /** Runs on the server every tick while the core chunk is loaded. */
    public void tickGate() {
        if (level == null || level.isClientSide || !(level instanceof net.minecraft.server.level.ServerLevel server))
            return;
        long now = server.getGameTime();
        if (LGateStructures.isCentral(worldPosition))
            central = true;
        if (now % 10 == 0) {
            boolean whole = LGateTemplate.isComplete(server, worldPosition);
            if (whole && !corrected) {
                LGateTemplate.autoCorrect(server, worldPosition);
                corrected = true;
                setChanged();
            } else if (!whole && corrected) {
                corrected = false;
                setChanged();
            }
            if (whole != repaired) {
                repaired = whole;
                setChanged();
            }
            if (whole && !highlightingPlayers.isEmpty()) {
                // Repaired: drop the X-ray wireframes on the clients that had them showing.
                LGateHighlightPayload clear = new LGateHighlightPayload(List.of());
                for (UUID id : highlightingPlayers) {
                    ServerPlayer viewer = server.getServer().getPlayerList().getPlayer(id);
                    if (viewer != null)
                        PacketDistributor.sendToPlayer(viewer, clear);
                }
                highlightingPlayers.clear();
            }
            if (!whole && !sessions.isEmpty())
                returnAllSessions(server);
            if (tradeCount >= UNLOCK_COUNT) {
                LGateNetwork net = LGateNetwork.of(server.getServer());
                if (!net.unlocked())
                    net.unlock(server.getServer());
            }
        }
        expireSessions(server, now);
        if (repaired) {
            intake(server, now);
            expireSessions(server, now);
        } else {
            rejectIntake(server);
        }
        if (now % 5 == 0)
            handlePortal(server);
    }

    // --------------------------------------------------------------------- portal

    private void handlePortal(net.minecraft.server.level.ServerLevel server) {
        boolean unlocked = central || LGateNetwork.of(server.getServer()).unlocked();
        boolean safe = repaired && unlocked;
        AABB zone = new AABB(worldPosition).inflate(0.25, 0.45, 0.25);
        List<LivingEntity> entities = server.getEntitiesOfClass(LivingEntity.class, zone,
                e -> e.isAlive() && !e.isPassenger() && !e.isSpectator());
        for (LivingEntity entity : entities) {
            if (entity.isOnPortalCooldown())
                continue;
            if (safe) {
                if (central)
                    LGateTeleport.fromCentral(server, entity);
                else
                    LGateTeleport.fromRuin(server, entity, worldPosition);
            } else {
                LGateTeleport.punish(server, entity, worldPosition);
            }
        }
    }

    // --------------------------------------------------------------------- trade sessions

    private void expireSessions(net.minecraft.server.level.ServerLevel server, long now) {
        Iterator<Map.Entry<UUID, Session>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            Session session = it.next().getValue();
            if (session.expire > now)
                continue;
            Player player = server.getServer().getPlayerList().getPlayer(session.owner);
            returnUnmatched(server, player, session.items);
            it.remove();
            setChanged();
        }
    }

    /** The gate lost its completeness: hand every open session's items back immediately. */
    private void returnAllSessions(net.minecraft.server.level.ServerLevel server) {
        if (sessions.isEmpty())
            return;
        Iterator<Map.Entry<UUID, Session>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            Session session = it.next().getValue();
            Player player = server.getServer().getPlayerList().getPlayer(session.owner);
            returnUnmatched(server, player, session.items);
            it.remove();
        }
        setChanged();
    }

    /** An incomplete gate swallows a thrown item only long enough to hand it straight back. */
    private void rejectIntake(net.minecraft.server.level.ServerLevel server) {
        AABB zone = new AABB(worldPosition).inflate(5.0, 4.0, 5.0);
        for (ItemEntity item : server.getEntitiesOfClass(ItemEntity.class, zone)) {
            if (!item.isAlive() || item.getItem().isEmpty())
                continue;
            if (item.getPersistentData().getBoolean(NO_INTAKE))
                continue;
            if (!(item.getOwner() instanceof ServerPlayer owner))
                continue;
            ItemStack copy = item.getItem().copy();
            item.discard();
            ItemEntity dropped = owner.drop(copy, false);
            if (dropped != null)
                dropped.getPersistentData().putBoolean(NO_INTAKE, true);
            owner.displayClientMessage(Component.translatable("message.ae2_gvt.l_gate.incomplete_return")
                    .withStyle(ChatFormatting.RED), true);
        }
    }

    private void intake(net.minecraft.server.level.ServerLevel server, long now) {
        AABB zone = new AABB(worldPosition).inflate(5.0, 4.0, 5.0);
        for (ItemEntity item : server.getEntitiesOfClass(ItemEntity.class, zone)) {
            if (!item.isAlive() || item.getItem().isEmpty())
                continue;
            if (item.getPersistentData().getBoolean(NO_INTAKE))
                continue;
            if (!(item.getOwner() instanceof net.minecraft.server.level.ServerPlayer owner))
                continue;
            Session session = sessions.get(owner.getUUID());
            if (session == null) {
                session = new Session(owner.getUUID(), now + SESSION_TICKS);
                sessions.put(owner.getUUID(), session);
            }
            if (session.expire <= now) {
                returnUnmatched(server, owner, session.items);
                sessions.remove(owner.getUUID());
                continue;
            }
            addStack(session.items, item.getItem().copy());
            item.discard();
            setChanged();
            settle(server, owner, session);
            if (session.items.isEmpty())
                sessions.remove(owner.getUUID());
        }
    }

    private void settle(net.minecraft.server.level.ServerLevel server, net.minecraft.server.level.ServerPlayer owner, Session session) {
        if (session.items.isEmpty())
            return;
        var recipes = server.getRecipeManager().getAllRecipesFor(LGateTradeRecipes.TYPE.get());
        boolean traded;
        do {
            traded = false;
            for (RecipeHolder<LGateTradeRecipe> holder : recipes) {
                LGateTradeRecipe recipe = holder.value();
                if (!consumeIfMatches(recipe, session.items))
                    continue;
                ItemStack result = recipe.result();
                int gained = result.getCount();
                tradeCount += gained;
                owner.getInventory().placeItemBackInInventory(result);
                advertisedProgress(server, owner);
                setChanged();
                traded = true;
                if (session.items.isEmpty())
                    break;
            }
        } while (traded && !session.items.isEmpty() && !recipes.isEmpty());
        if (session.items.isEmpty())
            sessions.remove(owner.getUUID());
    }

    private void advertisedProgress(net.minecraft.server.level.ServerLevel server, net.minecraft.server.level.ServerPlayer owner) {
        LGateNetwork network = LGateNetwork.of(server.getServer());
        if (tradeCount >= UNLOCK_COUNT && !network.unlocked())
            network.unlock(server.getServer());
        owner.displayClientMessage(Component.translatable("message.ae2_gvt.l_gate.progress",
                Math.min(tradeCount, UNLOCK_COUNT), UNLOCK_COUNT).withStyle(ChatFormatting.GREEN), true);
    }

    /** Match and consume one recipe batch using the same backtracking as LGateTradeRecipe.matchesItems. */
    private static boolean consumeIfMatches(LGateTradeRecipe recipe, List<ItemStack> stacks) {
        int[] remaining = new int[stacks.size()];
        for (int i = 0; i < stacks.size(); i++)
            remaining[i] = stacks.get(i).getCount();
        List<SizedIngredient> ordered = new ArrayList<>(recipe.ingredients());
        ordered.sort(Comparator.comparingInt(req -> candidateSlots(req, stacks)));
        if (!matchRequirement(ordered, 0, stacks, remaining))
            return false;
        for (int i = 0; i < stacks.size(); i++)
            stacks.get(i).setCount(remaining[i]);
        stacks.removeIf(ItemStack::isEmpty);
        return true;
    }

    private static int candidateSlots(SizedIngredient requirement, List<ItemStack> stacks) {
        int count = 0;
        for (ItemStack stack : stacks)
            if (!stack.isEmpty() && requirement.ingredient().test(stack))
                count++;
        return count;
    }

    private static boolean matchRequirement(List<SizedIngredient> reqs, int index, List<ItemStack> stacks, int[] remaining) {
        if (index == reqs.size())
            return true;
        SizedIngredient req = reqs.get(index);
        long available = 0;
        for (int i = 0; i < stacks.size(); i++)
            if (remaining[i] > 0 && req.ingredient().test(stacks.get(i)))
                available += remaining[i];
        if (available < req.count())
            return false;
        return allocate(reqs, index, req, 0, req.count(), stacks, remaining);
    }

    private static boolean allocate(List<SizedIngredient> reqs, int reqIndex, SizedIngredient req, int slot, int needed,
                                    List<ItemStack> stacks, int[] remaining) {
        if (needed == 0)
            return matchRequirement(reqs, reqIndex + 1, stacks, remaining);
        if (slot >= stacks.size())
            return false;
        if (remaining[slot] == 0 || !req.ingredient().test(stacks.get(slot)))
            return allocate(reqs, reqIndex, req, slot + 1, needed, stacks, remaining);
        int max = Math.min(needed, remaining[slot]);
        for (int take = max; take >= 0; take--) {
            remaining[slot] -= take;
            if (allocate(reqs, reqIndex, req, slot + 1, needed - take, stacks, remaining))
                return true;
            remaining[slot] += take;
        }
        return false;
    }

    private static void addStack(List<ItemStack> stacks, ItemStack input) {
        for (ItemStack existing : stacks)
            if (ItemStack.isSameItemSameComponents(existing, input)) {
                existing.grow(input.getCount());
                return;
            }
        stacks.add(input);
    }

    private void returnUnmatched(net.minecraft.server.level.ServerLevel server, Player owner, List<ItemStack> stacks) {
        if (stacks.isEmpty())
            return;
        if (owner != null) {
            for (ItemStack stack : stacks) {
                ItemEntity dropped = owner.drop(stack.copy(), false);
                if (dropped != null)
                    dropped.getPersistentData().putBoolean(NO_INTAKE, true);
            }
        } else {
            for (ItemStack stack : stacks) {
                ItemEntity dropped = new ItemEntity(server, worldPosition.getX() + 0.5, worldPosition.getY() - 1.0,
                        worldPosition.getZ() + 0.5, stack.copy());
                dropped.getPersistentData().putBoolean(NO_INTAKE, true);
                server.addFreshEntity(dropped);
            }
        }
        stacks.clear();
        setChanged();
    }

    /**
     * Called by item interaction (core or placeholder proxy): complete gates show status and
     * progress; incomplete gates send a grouped chat summary and highlight every missing cell for
     * this player for ten seconds.
     */
    public void inspectTo(Player player) {
        if (level == null || level.isClientSide || !(level instanceof ServerLevel server))
            return;
        boolean whole = LGateTemplate.isComplete(server, worldPosition);
        if (whole) {
            if (!repaired) {
                repaired = true;
                setChanged();
            }
            if (!corrected) {
                LGateTemplate.autoCorrect(server, worldPosition);
                corrected = true;
                setChanged();
            }
            boolean unlocked = LGateNetwork.of(server.getServer()).unlocked();
            player.displayClientMessage(Component.translatable("message.ae2_gvt.l_gate.status_complete",
                    Math.min(tradeCount, UNLOCK_COUNT), UNLOCK_COUNT,
                    unlocked ? Component.translatable("message.ae2_gvt.l_gate.unlocked")
                            : Component.translatable("message.ae2_gvt.l_gate.locked_short"))
                    .withStyle(ChatFormatting.AQUA), false);
            return;
        }
        if (repaired || corrected) {
            repaired = false;
            corrected = false;
            setChanged();
        }
        List<LGateTemplate.Missing> missing = LGateTemplate.missing(server, worldPosition);
        if (missing.isEmpty())
            return;
        Map<String, Integer> counts = new LinkedHashMap<>();
        List<BlockPos> positions = new ArrayList<>(missing.size());
        for (LGateTemplate.Missing m : missing) {
            counts.merge(m.blockId(), 1, Integer::sum);
            positions.add(m.pos());
        }
        MutableComponent entries = Component.empty();
        boolean first = true;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (!first)
                entries.append(Component.translatable("message.ae2_gvt.l_gate.missing_separator"));
            net.minecraft.world.level.block.Block block = LGateTemplate.block(e.getKey());
            Component name = block == null ? Component.literal(e.getKey())
                    : Component.translatable(block.getDescriptionId());
            entries.append(Component.translatable("message.ae2_gvt.l_gate.missing_entry", name, e.getValue()));
            first = false;
        }
        player.displayClientMessage(Component.translatable("message.ae2_gvt.l_gate.missing_summary", entries)
                .withStyle(ChatFormatting.RED), false);
        if (player instanceof ServerPlayer serverPlayer) {
            highlightingPlayers.add(serverPlayer.getUUID());
            PacketDistributor.sendToPlayer(serverPlayer, new LGateHighlightPayload(positions));
        }
    }

    // --------------------------------------------------------------------- persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("trade_count", tradeCount);
        tag.putBoolean("repaired", repaired);
        tag.putBoolean("state_corrected", corrected);
        ListTag list = new ListTag();
        for (Session session : sessions.values()) {
            if (session.items.isEmpty())
                continue;
            CompoundTag entry = new CompoundTag();
            entry.putUUID("owner", session.owner);
            entry.putLong("expire", session.expire);
            ListTag items = new ListTag();
            for (ItemStack stack : session.items) {
                if (stack.isEmpty())
                    continue;
                CompoundTag stackTag = (CompoundTag) stack.save(registries);
                items.add(stackTag);
            }
            entry.put("items", items);
            list.add(entry);
        }
        tag.put("sessions", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradeCount = tag.getInt("trade_count");
        repaired = tag.getBoolean("repaired");
        corrected = tag.getBoolean("state_corrected");
        central = LGateStructures.isCentral(worldPosition);
        sessions.clear();
        ListTag list = tag.getList("sessions", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Session session = new Session(entry.getUUID("owner"), entry.getLong("expire"));
            ListTag items = entry.getList("items", Tag.TAG_COMPOUND);
            for (int j = 0; j < items.size(); j++) {
                ItemStack stack = ItemStack.parseOptional(registries, items.getCompound(j));
                if (!stack.isEmpty())
                    addStack(session.items, stack);
            }
            if (!session.items.isEmpty())
                sessions.put(session.owner, session);
        }
    }

    private static final class Session {
        private final UUID owner;
        private final long expire;
        private final List<ItemStack> items = new ArrayList<>();

        private Session(UUID owner, long expire) {
            this.owner = owner;
            this.expire = expire;
        }
    }

    private static final Map<BlockPos, Long> UNUSED = new HashMap<>();
}
