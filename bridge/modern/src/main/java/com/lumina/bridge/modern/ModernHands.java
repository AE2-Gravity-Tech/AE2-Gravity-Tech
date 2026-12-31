package com.lumina.bridge.modern;

import appeng.api.stacks.AEItemKey;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.PlayerHands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
//? if >=1.21 && <26.1
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A {@link GuiFakePlayer} working one level's blocks. */
final class ModernHands implements PlayerHands {
    private final ModernWorld world;
    private @Nullable GuiFakePlayer player;

    ModernHands(ModernWorld world) {
        this.world = world;
    }

    GuiFakePlayer player(BlockPos at) {
        if (player == null)
            player = new GuiFakePlayer(world.level());
        player.setPos(Vec3.atCenterOf(at));
        // always south: a new player looks where the world's spawn says, and what it places turns by that
        player.setYRot(0);
        player.setXRot(0);
        return player;
    }

    /** What the block answered: whether it did something, and in words. */
    private record Answer(boolean done, String said) {
    }

    /** The block's own answer to a right-click with what the player holds, as the game asks it. */
    private static Answer use(ServerLevel level, BlockState state, GuiFakePlayer p, BlockHitResult hit) {
        //? if >=26.1 {
        /*InteractionResult r = state.useItemOn(p.getMainHandItem(), level, p, InteractionHand.MAIN_HAND, hit);
        if (r != InteractionResult.TRY_WITH_EMPTY_HAND)
            return new Answer(r.consumesAction(), "useItemOn=" + r);
        InteractionResult bare = state.useWithoutItem(level, p, hit);
        return new Answer(bare.consumesAction(), "useWithoutItem=" + bare);
        *///?} elif >=1.21 {
        // useItemOn first, with an empty hand too: a block that handles the click there (Immersive Engineering's multiblocks open their
        // GUI in it) never reaches useWithoutItem
        ItemInteractionResult r = state.useItemOn(p.getMainHandItem(), level, p, InteractionHand.MAIN_HAND, hit);
        if (r != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION)
            return new Answer(r.consumesAction(), "useItemOn=" + r);
        InteractionResult bare = state.useWithoutItem(level, p, hit);
        return new Answer(bare.consumesAction(), "useWithoutItem=" + bare);
        //?} else {
        /*InteractionResult r = state.use(level, p, InteractionHand.MAIN_HAND, hit);
        return new Answer(r.consumesAction(), "use=" + r);
        *///?}
    }

    private static BlockHitResult hit(BlockPos pos, Direction face) {
        return new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
    }

    @Override
    public Clicked click(Pos at, Face side, @Nullable Key held, int count, boolean left, boolean sneak, boolean item) {
        ServerLevel level = world.level();
        BlockPos pos = Positions.toMc(at);
        Direction face = Positions.toMc(side);
        GuiFakePlayer p = player(pos.relative(face));
        p.setItemInHand(InteractionHand.MAIN_HAND, held == null ? ItemStack.EMPTY : held.handle(AEItemKey.class).toStack(count));
        p.setShiftKeyDown(sneak);
        String said;
        try {
            BlockState state = level.getBlockState(pos);
            if (left) {
                state.attack(level, pos, p);
                said = "attack";
            } else {
                // as for a player: some items have their turn before the block does
                InteractionResult first = item && held != null
                        ? p.getMainHandItem().onItemUseFirst(new UseOnContext(p, InteractionHand.MAIN_HAND, hit(pos, face))) : InteractionResult.PASS;
                Answer a = first != InteractionResult.PASS ? new Answer(true, "onItemUseFirst=" + first)
                        : item && sneak && held != null ? new Answer(false, "潛行：不問方塊") : use(level, state, p, hit(pos, face));
                said = a.said;
                if (item && !a.done && !p.getMainHandItem().isEmpty())
                    said += "，useOn=" + p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit(pos, face)));
            }
        } catch (RuntimeException e) {
            said = "點擊時出錯：" + e;      // a block that does not expect a fake player
        } finally {
            p.setShiftKeyDown(false);
        }
        said += close(p);
        ItemStack hand = p.getItemInHand(InteractionHand.MAIN_HAND);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return new Clicked(hand.isEmpty() ? null : Keys.of(AEItemKey.of(hand)), hand.getCount(), empty(p), said);
    }

    /** A GUI the player has open is closed (what it holds goes to the player's inventory). */
    private static String close(GuiFakePlayer p) {
        try {
            if (p.containerMenu != p.inventoryMenu)
                p.doCloseContainer();
            return "";
        } catch (RuntimeException e) {
            return "，關 GUI 時出錯：" + e;
        }
    }

    private static Map<Key, Long> empty(GuiFakePlayer p) {
        Map<Key, Long> out = new LinkedHashMap<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.isEmpty()) {
                out.merge(Keys.of(AEItemKey.of(s)), (long) s.getCount(), Long::sum);
                p.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
        return out;
    }

    /**
     * By an empty-hand right-click on the face, on the others (a multiblock's part that answers only some of its faces), and when that
     * opens nothing by making the block's menu ourselves from its menu provider.
     */
    @Override
    public Opened open(Pos at, Face side) {
        ServerLevel level = world.level();
        BlockPos pos = Positions.toMc(at);
        Direction face = Positions.toMc(side);
        GuiFakePlayer p = player(pos.relative(face));
        close(p);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockState state = level.getBlockState(pos);
        StringBuilder said = new StringBuilder("空手右鍵：").append(tryUse(level, state, p, hit(pos, face)));
        for (Direction other : Direction.values()) {
            if (p.containerMenu != p.inventoryMenu)
                return new Opened(new Open(p, p.containerMenu), said.toString());
            if (other != face)
                said.append("；").append(other).append(" 面：").append(tryUse(level, state, p, hit(pos, other)));
        }
        if (p.containerMenu != p.inventoryMenu)
            return new Opened(new Open(p, p.containerMenu), said.toString());
        try {
            MenuProvider provider = state.getMenuProvider(level, pos);
            if (provider == null && level.getBlockEntity(pos) instanceof MenuProvider own)
                provider = own;
            if (provider == null)
                return new Opened(null, said + "；方塊和方塊實體都沒有 MenuProvider");
            p.openMenu(provider);
            said.append("；GUI 由 MenuProvider（").append(provider.getClass().getSimpleName()).append("）直接建立");
        } catch (RuntimeException e) {
            said.append("；用 MenuProvider 建選單時出錯：").append(e);
        }
        return new Opened(p.containerMenu != p.inventoryMenu ? new Open(p, p.containerMenu) : null, said.toString());
    }

    private static String tryUse(ServerLevel level, BlockState state, GuiFakePlayer p, BlockHitResult hit) {
        try {
            return use(level, state, p, hit).said;
        } catch (RuntimeException e) {
            return "點擊時出錯：" + e;
        }
    }

    private static final class Open implements Gui {
        private final GuiFakePlayer p;
        private final AbstractContainerMenu menu;
        private final List<Slot> slots = new ArrayList<>();

        Open(GuiFakePlayer p, AbstractContainerMenu menu) {
            this.p = p;
            this.menu = menu;
            for (Slot s : menu.slots)
                if (s.container != p.getInventory())
                    slots.add(s);
        }

        @Override
        public int size() {
            return slots.size();
        }

        @Override
        public @Nullable Key key(int slot) {
            ItemStack in = slots.get(slot).getItem();
            return in.isEmpty() ? null : Keys.of(AEItemKey.of(in));
        }

        @Override
        public int count(int slot) {
            return slots.get(slot).getItem().getCount();
        }

        @Override
        public boolean mayPlace(int slot, Key key, int count) {
            return slots.get(slot).mayPlace(key.handle(AEItemKey.class).toStack(count));
        }

        @Override
        public boolean mayTake(int slot) {
            return slots.get(slot).mayPickup(p);
        }

        @Override
        public int put(int slot, Key key, int count) {
            return count - slots.get(slot).safeInsert(key.handle(AEItemKey.class).toStack(count)).getCount();
        }

        @Override
        public int take(int slot, int count) {
            return slots.get(slot).safeTake(count, count, p).getCount();
        }

        @Override
        public Map<Key, Long> close() {
            try {
                menu.broadcastChanges();
            } catch (RuntimeException e) {
                // the menu wants a real player to tell: what is in the slots stays as it is
            }
            ModernHands.close(p);
            return empty(p);
        }
    }
}
