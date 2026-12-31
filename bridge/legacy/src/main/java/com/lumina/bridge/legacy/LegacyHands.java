package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.PlayerHands;

import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
//? if >=1.8 {
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
//?}
import net.minecraft.world.WorldServer;

/** A {@link GuiFakePlayer} working one world's blocks. */
final class LegacyHands implements PlayerHands {
    private final WorldServer world;
    private @Nullable GuiFakePlayer player;

    LegacyHands(WorldServer world) {
        this.world = world;
    }

    GuiFakePlayer player(Pos at) {
        if (player == null)
            player = new GuiFakePlayer(world);
        player.setPosition(at.x() + 0.5, at.y() + 0.5, at.z() + 0.5);
        // always south: what it places turns by where it looks
        player.rotationYaw = player.rotationPitch = 0;
        return player;
    }

    static void hold(GuiFakePlayer p, @Nullable ItemStack stack) {
        p.inventory.setInventorySlotContents(p.inventory.currentItem, stack);
    }

    private static @Nullable ItemStack held(GuiFakePlayer p) {
        return p.inventory.getStackInSlot(p.inventory.currentItem);
    }

    /** Where on the block the middle of a face is, 0 to 1. */
    private static float at(int towards) {
        return 0.5f + towards * 0.5f;
    }

    /** The block's own answer to a right-click with what the player holds. */
    private boolean use(GuiFakePlayer p, Pos pos, Face face) {
        //? if >=1.8 {
        IBlockState state = world.getBlockState(Positions.toMc(pos));
        return state.getBlock().onBlockActivated(world, Positions.toMc(pos), state, p, EnumHand.MAIN_HAND, Positions.toMc(face), at(face.dx), at(face.dy), at(face.dz));
        //?} else {
        /*return world.getBlock(pos.x(), pos.y(), pos.z()).onBlockActivated(world, pos.x(), pos.y(), pos.z(), p, face.ordinal(), at(face.dx), at(face.dy), at(face.dz));
        *///?}
    }

    /** What the item in the hand does before the block is asked; true when that was all. */
    private boolean useFirst(GuiFakePlayer p, Pos pos, Face face) {
        ItemStack stack = held(p);
        //? if >=1.8 {
        return stack.getItem().onItemUseFirst(p, world, Positions.toMc(pos), Positions.toMc(face), at(face.dx), at(face.dy), at(face.dz), EnumHand.MAIN_HAND)
                != net.minecraft.util.EnumActionResult.PASS;
        //?} else {
        /*return stack.getItem().onItemUseFirst(stack, p, world, pos.x(), pos.y(), pos.z(), face.ordinal(), at(face.dx), at(face.dy), at(face.dz));
        *///?}
    }

    /** What the item in the hand does to the block. */
    private String useItem(GuiFakePlayer p, Pos pos, Face face) {
        ItemStack stack = held(p);
        //? if >=1.8 {
        return "，onItemUse=" + stack.onItemUse(p, world, Positions.toMc(pos), EnumHand.MAIN_HAND, Positions.toMc(face), at(face.dx), at(face.dy), at(face.dz));
        //?} else {
        /*return "，onItemUse=" + stack.tryPlaceItemIntoWorld(p, world, pos.x(), pos.y(), pos.z(), face.ordinal(), at(face.dx), at(face.dy), at(face.dz));
        *///?}
    }

    private void hit(GuiFakePlayer p, Pos pos) {
        //? if >=1.8 {
        BlockPos at = Positions.toMc(pos);
        world.getBlockState(at).getBlock().onBlockClicked(world, at, p);
        //?} else {
        /*world.getBlock(pos.x(), pos.y(), pos.z()).onBlockClicked(world, pos.x(), pos.y(), pos.z(), p);
        *///?}
    }

    @Override
    public Clicked click(Pos pos, Face face, @Nullable Key key, int count, boolean left, boolean sneak, boolean item) {
        GuiFakePlayer p = player(pos.relative(face, 1));
        hold(p, key == null ? Stacks.EMPTY : Stacks.of(key, count));
        p.setSneaking(sneak);
        String said;
        try {
            if (left) {
                hit(p, pos);
                said = "attack";
            } else {
                // as for a player: some items have their turn before the block does
                boolean first = item && key != null && useFirst(p, pos, face);
                boolean asks = !first && !(item && sneak && key != null);
                boolean done = first || asks && use(p, pos, face);
                said = first ? "onItemUseFirst" : asks ? "onBlockActivated=" + done : "潛行：不問方塊";
                if (item && !done && !Stacks.isEmpty(held(p)))
                    said += useItem(p, pos, face);
            }
        } catch (RuntimeException e) {
            said = "點擊時出錯：" + e;      // a block that does not expect a fake player
        } finally {
            p.setSneaking(false);
        }
        said += close(p);
        ItemStack hand = held(p);
        hold(p, Stacks.EMPTY);
        return new Clicked(Stacks.key(hand), Stacks.count(hand), empty(p), said);
    }

    private static String close(GuiFakePlayer p) {
        try {
            p.close();
            return "";
        } catch (RuntimeException e) {
            return "，關 GUI 時出錯：" + e;
        }
    }

    private static Map<Key, Long> empty(GuiFakePlayer p) {
        // what the mouse holds as a GUI closes
        ItemStack mouse = p.inventory.getItemStack();
        p.inventory.setItemStack(Stacks.EMPTY);
        Map<Key, Long> out = new LinkedHashMap<>();
        if (!Stacks.isEmpty(mouse))
            out.put(Stacks.key(mouse), (long) Stacks.count(mouse));
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            ItemStack s = p.inventory.getStackInSlot(i);
            if (!Stacks.isEmpty(s)) {
                out.merge(Stacks.key(s), (long) Stacks.count(s), Long::sum);
                p.inventory.setInventorySlotContents(i, Stacks.EMPTY);
            }
        }
        return out;
    }

    /** By an empty-hand right-click on the face, then on the others (a multiblock's part that answers only some of its faces). */
    @Override
    public Opened open(Pos pos, Face face) {
        GuiFakePlayer p = player(pos.relative(face, 1));
        close(p);
        hold(p, Stacks.EMPTY);
        StringBuilder said = new StringBuilder("空手右鍵：").append(tryUse(p, pos, face));
        for (Face other : Face.values())
            if (!p.hasOpen() && other != face)
                said.append("；").append(other.getName()).append(" 面：").append(tryUse(p, pos, other));
        return new Opened(p.hasOpen() ? new Open(p) : null, said.toString());
    }

    private String tryUse(GuiFakePlayer p, Pos pos, Face face) {
        try {
            return String.valueOf(use(p, pos, face));
        } catch (RuntimeException e) {
            return "點擊時出錯：" + e;
        }
    }

    private static final class Open implements Gui {
        private final GuiFakePlayer p;
        private final Container container;
        private final List<Slot> slots = new ArrayList<>();

        Open(GuiFakePlayer p) {
            this.p = p;
            this.container = p.openContainer;
            IInventory own = p.inventory;
            for (Object each : container.inventorySlots)
                if (((Slot) each).inventory != own)
                    slots.add((Slot) each);
        }

        @Override
        public int size() {
            return slots.size();
        }

        @Override
        public @Nullable Key key(int slot) {
            return Stacks.key(slots.get(slot).getStack());
        }

        @Override
        public int count(int slot) {
            return Stacks.count(slots.get(slot).getStack());
        }

        @Override
        public boolean mayPlace(int slot, Key key, int count) {
            return slots.get(slot).isItemValid(Stacks.of(key, count));
        }

        @Override
        public boolean mayTake(int slot) {
            return slots.get(slot).canTakeStack(p);
        }

        @Override
        public int put(int slot, Key key, int count) {
            Slot s = slots.get(slot);
            ItemStack stack = Stacks.of(key, count), there = s.getStack();
            int had = Stacks.count(there);
            if (had > 0 && !Stacks.same(there, stack))
                return 0;
            int in = Math.min(count, Math.min(s.getSlotStackLimit(), stack.getMaxStackSize()) - had);
            if (in <= 0)
                return 0;
            s.putStack(Stacks.withCount(stack, had + in));
            return in;
        }

        @Override
        public int take(int slot, int count) {
            Slot s = slots.get(slot);
            ItemStack out = s.decrStackSize(count);
            if (Stacks.isEmpty(out))
                return 0;
            int n = Stacks.count(out);
            //? if >=1.8 {
            s.onTake(p, out);
            //?} else {
            /*s.onPickupFromSlot(p, out);
            *///?}
            s.onSlotChanged();
            return n;
        }

        @Override
        public Map<Key, Long> close() {
            LegacyHands.close(p);
            return empty(p);
        }
    }
}
