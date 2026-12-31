package com.lumina.bridge.modern;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.stacks.AEItemKey;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.KeySpec;
import com.lumina.bridge.content.Wear;
import com.lumina.bridge.content.Wearer;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.port.World;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
//? if >=1.21 {
import net.minecraft.core.component.DataComponents;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
//?} else {
/*import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
*///?}

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Passes on to {@link Wear} what the game says of players. */
public final class Wearers {
    static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int EVERY = 10, OFF_HAND = 40, PICK_RANGE = 8;
    /** By their name. */
    static final Map<String, KeySpec> KEYS = new LinkedHashMap<>();
    static final String PICKED = "picked";

    private Wearers() {
    }

    static Set<Wear> kinds() {
        Set<Wear> out = new HashSet<>();
        WornItem.ALL.forEach(item -> out.add(item.spec.wear()));
        return out;
    }

    public static java.util.Collection<KeySpec> keys() {
        return KEYS.values();
    }

    public static Function<Wear.Piece, @Nullable Data> worn(LivingEntity who, Wear wear) {
        return piece -> {
            WornItem item = WornItem.on(who, SLOTS[piece.ordinal()]);
            return item == null || item.spec.wear() != wear ? null : ToolItem.read(who.getItemBySlot(SLOTS[piece.ordinal()]));
        };
    }

    /** For what is asked on both sides. */
    public static boolean any(Player player, java.util.function.BiPredicate<Wear, Function<Wear.Piece, @Nullable Data>> asked) {
        for (EquipmentSlot slot : SLOTS) {
            WornItem item = WornItem.on(player, slot);
            if (item != null && asked.test(item.spec.wear(), worn(player, item.spec.wear())))
                return true;
        }
        return false;
    }

    /** From the player's computer: that. */
    public static void press(@Nullable String key, @Nullable Pos at) {
        ModernScreens.press(key, at);
    }

    /** A key was pressed, or, with a place, a block picked. */
    static void pressed(ServerPlayer player, String key, @Nullable Pos at) {
        KeySpec spec = KEYS.get(key);
        if (spec != null)
            kinds().stream().findFirst().ifPresent(wear -> spec.pressed().accept(new On(player, wear)));
        else if (PICKED.equals(key) && at != null && player.blockPosition().distSqr(Positions.toMc(at)) <= PICK_RANGE * PICK_RANGE && player.level().isLoaded(Positions.toMc(at)))
            kinds().forEach(wear -> wear.picked(new On(player, wear), at));
    }

    static void start() {
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> tick(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                float left = hurt(player, event.getSource(), event.getAmount());
                if (left <= 0 && event.getAmount() > 0)
                    event.setCanceled(true);
                else
                    event.setAmount(left);
            }
        });
        NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player)
                giveBack(player, event.getSource());
        });
        NeoForge.EVENT_BUS.addListener((LivingFallEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && lands(player))
                event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.BreakSpeed event) -> event.setNewSpeed(digs(event.getEntity(), event.getNewSpeed())));
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener((TickEvent.PlayerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END)
                tick(event.player);
        });
        MinecraftForge.EVENT_BUS.addListener((LivingHurtEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                float left = hurt(player, event.getSource(), event.getAmount());
                if (left <= 0 && event.getAmount() > 0)
                    event.setCanceled(true);
                else
                    event.setAmount(left);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((LivingDamageEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player)
                giveBack(player, event.getSource());
        });
        MinecraftForge.EVENT_BUS.addListener((LivingFallEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && lands(player))
                event.setCanceled(true);
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.BreakSpeed event) -> event.setNewSpeed(digs(event.getEntity(), event.getNewSpeed())));
        // here a tick of theirs begins after that is set anew, and before they move
        MinecraftForge.EVENT_BUS.addListener((LivingEvent.LivingTickEvent event) -> {
            if (event.getEntity() instanceof Player player && player.getAbilities().flying && any(player, Wear::goesThrough))
                player.noPhysics = true;
        });
        MinecraftForge.EVENT_BUS.addListener((LivingEvent.LivingJumpEvent event) -> {
            if (event.getEntity() instanceof Player player) {
                double more = amount(player, Wear.Stat.JUMP);
                if (more > 0)
                    player.setDeltaMovement(player.getDeltaMovement().add(0, more, 0));
            }
        });
        *///?}
    }

    private static double amount(Player player, Wear.Stat stat) {
        double all = 0;
        for (Wear wear : kinds())
            all += wear.amount(stat, worn(player, wear));
        return all;
    }

    /** One of a player who may wear anything. */
    public static Wearer of(ServerPlayer player) {
        return new On(player, kinds().iterator().next());
    }

    public static void tick(Player player) {
        if (!(player instanceof ServerPlayer who) || who.isSpectator())
            return;
        for (Wear wear : kinds())
            wear.tick(new On(who, wear));
        if (who.tickCount % EVERY == 0)
            for (Wear.Stat stat : Wear.Stat.values())
                change(who, stat, amount(who, stat));
    }

    /** What is left of a blow. */
    public static float hurt(ServerPlayer player, DamageSource by, float amount) {
        Wear.Hurt kind = by.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? Wear.Hurt.ALWAYS : by.is(DamageTypes.LAVA) ? Wear.Hurt.LAVA : by.is(DamageTypeTags.IS_FIRE) ? Wear.Hurt.FIRE : Wear.Hurt.OTHER;
        for (Wear wear : kinds())
            amount = wear.hurt(new On(player, wear), kind, amount);
        return amount;
    }

    private static void giveBack(ServerPlayer player, DamageSource by) {
        if (by.is(DamageTypes.THORNS) || by.getDirectEntity() == null || by.getDirectEntity() != by.getEntity() || !(by.getEntity() instanceof LivingEntity attacker) || attacker == player)
            return;
        for (Wear wear : kinds()) {
            float back = wear.returned(new On(player, wear));
            if (back > 0)
                //? if >=26.1 {
                /*attacker.hurtServer((ServerLevel) player.level(), player.damageSources().thorns(player), back);
                *///?} else {
                attacker.hurt(player.damageSources().thorns(player), back);
                //?}
        }
    }

    public static boolean lands(ServerPlayer player) {
        for (Wear wear : kinds())
            if (wear.landsSoftly(new On(player, wear)))
                return true;
        return false;
    }

    private static float digs(Player player, float speed) {
        if (!any(player, Wear::digsAnywhere))
            return speed;
        if (!player.onGround())
            speed *= 5;
        //? if >=1.21 {
        if (player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER))
            speed /= (float) Math.max(0.01, Math.min(1, player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED)));
        //?} else {
        /*if (player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) && !net.minecraft.world.item.enchantment.EnchantmentHelper.hasAquaAffinity(player))
            speed *= 5;
        *///?}
        return speed;
    }

    // ── numbers ──

    //? if >=1.21 {
    private static List<Holder<Attribute>> attributes(Wear.Stat stat) {
        return switch (stat) {
            case MAX_HEALTH -> List.of(Attributes.MAX_HEALTH);
            case DAMAGE -> List.of(Attributes.ATTACK_DAMAGE);
            case ATTACK_SPEED -> List.of(Attributes.ATTACK_SPEED);
            case SPEED -> List.of(Attributes.MOVEMENT_SPEED);
            case SWIMMING -> List.of(NeoForgeMod.SWIM_SPEED);
            case JUMP -> List.of(Attributes.JUMP_STRENGTH);
            case STEP -> List.of(Attributes.STEP_HEIGHT);
            case REACH -> List.of(Attributes.BLOCK_INTERACTION_RANGE, Attributes.ENTITY_INTERACTION_RANGE);
            case LUCK -> List.of(Attributes.LUCK);
        };
    }

    private static void change(ServerPlayer player, Wear.Stat stat, double amount) {
        var id = ModernScreens.id("armor_" + stat.name().toLowerCase(java.util.Locale.ROOT));
        for (Holder<Attribute> each : attributes(stat)) {
            AttributeInstance of = player.getAttribute(each);
            if (of == null)
                continue;
            AttributeModifier now = of.getModifier(id);
            if ((now == null ? 0 : now.amount()) == amount)
                continue;
            of.removeModifier(id);
            if (amount != 0)
                of.addTransientModifier(new AttributeModifier(id, amount, part(stat) ? AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL : AttributeModifier.Operation.ADD_VALUE));
        }
    //?} else {
    /*private static List<Attribute> attributes(Wear.Stat stat) {
        return switch (stat) {
            case MAX_HEALTH -> List.of(Attributes.MAX_HEALTH);
            case DAMAGE -> List.of(Attributes.ATTACK_DAMAGE);
            case ATTACK_SPEED -> List.of(Attributes.ATTACK_SPEED);
            case SPEED -> List.of(Attributes.MOVEMENT_SPEED);
            case SWIMMING -> List.of(ForgeMod.SWIM_SPEED.get());
            case JUMP -> List.of();
            case STEP -> List.of(ForgeMod.STEP_HEIGHT_ADDITION.get());
            case REACH -> List.of(ForgeMod.BLOCK_REACH.get(), ForgeMod.ENTITY_REACH.get());
            case LUCK -> List.of(Attributes.LUCK);
        };
    }

    private static void change(ServerPlayer player, Wear.Stat stat, double amount) {
        java.util.UUID id = java.util.UUID.nameUUIDFromBytes((ModId.ID + ":armor_" + stat).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        for (Attribute each : attributes(stat)) {
            AttributeInstance of = player.getAttribute(each);
            if (of == null)
                continue;
            AttributeModifier now = of.getModifier(id);
            if ((now == null ? 0 : now.getAmount()) == amount)
                continue;
            of.removeModifier(id);
            if (amount != 0)
                of.addTransientModifier(new AttributeModifier(id, "armor", amount, part(stat) ? AttributeModifier.Operation.MULTIPLY_TOTAL : AttributeModifier.Operation.ADDITION));
        }
    *///?}
        if (stat == Wear.Stat.MAX_HEALTH && player.getHealth() > player.getMaxHealth())
            player.setHealth(player.getMaxHealth());
    }

    private static boolean part(Wear.Stat stat) {
        return stat == Wear.Stat.SPEED || stat == Wear.Stat.SWIMMING;
    }

    // ── one of them ──

    private record On(ServerPlayer who, Wear wear) implements Wearer {
        private static final String MEMORY = ModId.ID + ":wear";

        @Override
        public com.lumina.bridge.content.Player player() {
            return new ModernPlayer(who);
        }

        @Override
        public World world() {
            return Worlds.of((ServerLevel) who.level());
        }

        @Override
        public @Nullable Data piece(Wear.Piece place) {
            return worn(who, wear).apply(place);
        }

        @Override
        public void piece(Wear.Piece place, Data data) {
            ToolItem.write(who.getItemBySlot(SLOTS[place.ordinal()]), data);
        }

        @Override
        public Data memory() {
            //? if >=26.1 {
            /*return Nbt.fromNbt(who.getPersistentData().getCompoundOrEmpty(MEMORY));
            *///?} else {
            return Nbt.fromNbt(who.getPersistentData().getCompound(MEMORY));
            //?}
        }

        @Override
        public void memory(Data data) {
            who.getPersistentData().put(MEMORY, Nbt.toNbt(data));
        }

        @Override
        public int ticks() {
            return who.tickCount;
        }

        @Override
        public float random() {
            return who.getRandom().nextFloat();
        }

        @Override
        public boolean isCreative() {
            return who.isCreative() || who.isSpectator();
        }

        @Override
        public void mayFly(boolean on) {
            if (who.getAbilities().mayfly != on) {
                who.getAbilities().mayfly = on;
                who.onUpdateAbilities();
            }
        }

        @Override
        public boolean isFlying() {
            return who.getAbilities().flying;
        }

        @Override
        public void stopFlying() {
            who.getAbilities().flying = false;
            who.onUpdateAbilities();
        }

        @Override
        public float health() {
            return who.getHealth();
        }

        @Override
        public float maxHealth() {
            return who.getMaxHealth();
        }

        @Override
        public void health(float to) {
            who.setHealth(to);
        }

        @Override
        public float absorption() {
            return who.getAbsorptionAmount();
        }

        @Override
        public int food() {
            return who.getFoodData().getFoodLevel();
        }

        @Override
        public void feed(int food, float saturation) {
            who.getFoodData().eat(food, saturation);
        }

        @Override
        public void eat() {
            for (int i = 0; i < who.getInventory().getContainerSize(); i++) {
                ItemStack stack = who.getInventory().getItem(i);
                //? if >=1.21 {
                var food = stack.get(DataComponents.FOOD);
                if (food == null || food.nutrition() <= 0)
                    continue;
                who.getFoodData().eat(food);
                //?} else {
                /*var food = stack.getFoodProperties(who);
                if (food == null || food.getNutrition() <= 0)
                    continue;
                who.getFoodData().eat(food.getNutrition(), food.getSaturationModifier());
                *///?}
                stack.shrink(1);
                return;
            }
        }

        @Override
        public void potion(Wear.Potion potion, int ticks, int level) {
            var effect = switch (potion) {
                case NIGHT_VISION -> MobEffects.NIGHT_VISION;
                case WATER_BREATHING -> MobEffects.WATER_BREATHING;
                case REGENERATION -> MobEffects.REGENERATION;
                case FIRE_RESISTANCE -> MobEffects.FIRE_RESISTANCE;
                case ABSORPTION -> MobEffects.ABSORPTION;
            };
            MobEffectInstance now = who.getEffect(effect);
            if (now == null || now.getDuration() < ticks / 2 || now.getAmplifier() < level)
                who.addEffect(new MobEffectInstance(effect, ticks, level, true, false, true));
        }

        @Override
        public void cleanse() {
            for (MobEffectInstance each : List.copyOf(who.getActiveEffects()))
                //? if >=1.21 {
                if (each.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                //?} else {
                /*if (each.getEffect().getCategory() == MobEffectCategory.HARMFUL)
                *///?}
                    who.removeEffect(each.getEffect());
        }

        @Override
        public void putOut() {
            who.clearFire();
        }

        @Override
        public void pull(int blocks) {
            AABB box = who.getBoundingBox().inflate(blocks);
            List<Entity> all = new ArrayList<>(who.level().getEntitiesOfClass(ItemEntity.class, box, item -> !item.hasPickUpDelay() && !item.getItem().isEmpty()));
            all.addAll(who.level().getEntitiesOfClass(ExperienceOrb.class, box));
            Vec3 to = who.position().add(0, who.getBbHeight() * 0.5, 0);
            for (Entity each : all) {
                Vec3 way = to.subtract(each.position());
                if (way.lengthSqr() < 0.04)
                    continue;
                each.setDeltaMovement(way.normalize().scale(Math.min(0.5, 0.15 + way.length() * 0.05)));
                //? if >=26.1 {
                /*each.needsSync = true;
                *///?} else {
                each.hasImpulse = true;
                //?}
            }
        }

        @Override
        public void dash(double speed) {
            who.setDeltaMovement(who.getLookAngle().scale(speed));
            //? if >=26.4 {
            /*who.syncVelocity = true;
            *///?} else {
            who.hurtMarked = true;
            //?}
            who.fallDistance = 0;
        }

        @Override
        public void craftingTable() {
            who.openMenu(new SimpleMenuProvider((id, inventory, player) -> new CraftingMenu(id, inventory, ContainerLevelAccess.NULL) {
                @Override
                public boolean stillValid(Player player) {
                    return true;
                }
            }, Component.translatable("container.crafting")));
        }

        @Override
        public @Nullable NetworkService service() {
            for (EquipmentSlot slot : SLOTS) {
                Data link = WornItem.on(who, slot) == null ? null : WornItem.link(who.getItemBySlot(slot));
                World at = link == null ? null : Worlds.named(link.getString("world"));
                BlockPos pos = link == null ? null : Positions.toMc(new Pos(link.getLong("pos")));
                if (at instanceof ModernWorld world && world.level().isLoaded(pos) && world.level().getBlockEntity(pos) instanceof IWirelessAccessPoint point && point.isActive() && point.getGrid() != null)
                    return point.getGrid().getService(Ae2Engine.class).engine();
            }
            return null;
        }

        private static int mc(int slot) {
            return slot < READY ? slot : slot == READY ? OFF_HAND : slot - 1;
        }

        @Override
        public int slots() {
            return 37;
        }

        private ItemStack stack(int slot) {
            return who.getInventory().getItem(mc(slot));
        }

        @Override
        public @Nullable Key key(int slot) {
            return stack(slot).isEmpty() ? null : Keys.of(AEItemKey.of(stack(slot)));
        }

        @Override
        public int count(int slot) {
            return stack(slot).getCount();
        }

        @Override
        public void add(int slot, Key key, int count) {
            if (stack(slot).isEmpty())
                who.getInventory().setItem(mc(slot), key.handle(AEItemKey.class).toStack(count));
            else
                stack(slot).grow(count);
        }

        @Override
        public int chosen() {
            //? if >=26.1 {
            /*return who.getInventory().getSelectedSlot();
            *///?} else {
            return who.getInventory().selected;
            //?}
        }

        @Override
        public void choose(int slot) {
            //? if >=26.1 {
            /*who.getInventory().setSelectedSlot(slot);
            who.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(slot));
            *///?} else {
            who.getInventory().selected = slot;
            who.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(slot));
            //?}
        }

        @Override
        public long charge(int slot, long energy, boolean simulate) {
            int most = (int) Math.min(Integer.MAX_VALUE, energy);
            //? if >=26.1 {
            /*var of = stack(slot).getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM, net.neoforged.neoforge.transfer.access.ItemAccess.forPlayerSlot(who, mc(slot)));
            if (of == null)
                return 0;
            try (var t = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                int in = of.insert(most, t);
                if (!simulate)
                    t.commit();
                return in;
            }
            *///?} elif >=1.21 {
            var of = stack(slot).getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM);
            return of == null || !of.canReceive() ? 0 : of.receiveEnergy(most, simulate);
            //?} else {
            /*return stack(slot).getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).map(of -> of.canReceive() ? of.receiveEnergy(most, simulate) : 0).orElse(0);
            *///?}
        }

        @Override
        public @Nullable Key blockAt(Pos pos) {
            BlockPos at = Positions.toMc(pos);
            //? if >=26.1 {
            /*ItemStack of = who.level().getBlockState(at).getCloneItemStack(at, who.level(), false, who);
            *///?} else {
            ItemStack of = who.level().getBlockState(at).getCloneItemStack(new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false), who.level(), at, who);
            //?}
            return of.isEmpty() ? null : Keys.of(AEItemKey.of(of));
        }
    }
}
