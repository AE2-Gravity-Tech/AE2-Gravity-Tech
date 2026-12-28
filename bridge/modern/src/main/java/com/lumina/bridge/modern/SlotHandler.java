package com.lumina.bridge.modern;

import appeng.api.stacks.AEItemKey;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.ItemSlots;
import net.minecraft.world.item.ItemStack;
//? if >=26.1 {
/*import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.ArrayList;
import java.util.List;
*///?} elif >=1.21 {
import net.neoforged.neoforge.items.IItemHandler;
//?} else {
/*import net.minecraftforge.items.IItemHandler;
*///?}

/** A machine's {@link ItemSlots} as hoppers and pipes of other mods see them. */
//? if >=26.1 {
/*final class SlotHandler extends SnapshotJournal<Integer> implements ResourceHandler<ItemResource> {
    // moved for good only when the transaction is: until then each is remembered. {@code amount} below 0 is taken out
    private record Move(int slot, Key key, int amount) {
    }

    private final ItemSlots slots;
    private final List<Move> moves = new ArrayList<>();

    SlotHandler(ItemSlots slots) {
        this.slots = slots;
    }

    @Override
    protected Integer createSnapshot() {
        return moves.size();
    }

    @Override
    protected void revertToSnapshot(Integer before) {
        moves.subList(before, moves.size()).clear();
    }

    @Override
    protected void onRootCommit(Integer before) {
        for (Move m : moves)
            if (m.amount > 0)
                slots.insert(m.slot, m.key, m.amount, false);
            else
                slots.extract(m.slot, -m.amount, false);
        moves.clear();
    }

    @Override
    public int size() {
        return slots.size();
    }

    @Override
    public ItemResource getResource(int slot) {
        Key key = slots.key(slot);
        return key == null ? ItemResource.EMPTY : ItemResource.of(key.handle(AEItemKey.class).toStack(1));
    }

    @Override
    public long getAmountAsLong(int slot) {
        return slots.count(slot);
    }

    @Override
    public long getCapacityAsLong(int slot, ItemResource what) {
        return slots.limit(slot);
    }

    @Override
    public boolean isValid(int slot, ItemResource what) {
        return !what.isEmpty() && slots.insert(slot, key(what), 1, true) > 0;
    }

    private static Key key(ItemResource what) {
        return Keys.of(AEItemKey.of(what.toStack(1)));
    }

    // One kind of move at a time in a slot: a second one in the same transaction, of another item or the other way, waits for the next.
    private int move(int slot, Key key, int amount, boolean in, TransactionContext transaction) {
        int before = 0;
        for (Move m : moves)
            if (m.slot == slot) {
                if (!m.key.equals(key) || m.amount > 0 != in)
                    return 0;
                before += Math.abs(m.amount);
            }
        int most = in ? slots.insert(slot, key, before + amount, true) : slots.extract(slot, before + amount, true);
        int moved = Math.max(0, most - before);
        if (moved > 0) {
            updateSnapshots(transaction);
            moves.add(new Move(slot, key, in ? moved : -moved));
        }
        return moved;
    }

    @Override
    public int insert(int slot, ItemResource what, int amount, TransactionContext transaction) {
        return what.isEmpty() || amount <= 0 ? 0 : move(slot, key(what), amount, true, transaction);
    }

    @Override
    public int extract(int slot, ItemResource what, int amount, TransactionContext transaction) {
        return what.isEmpty() || amount <= 0 || !key(what).equals(slots.key(slot)) ? 0 : move(slot, slots.key(slot), amount, false, transaction);
    }
}
*///?} else {
final class SlotHandler implements IItemHandler {
    private final ItemSlots slots;

    SlotHandler(ItemSlots slots) {
        this.slots = slots;
    }

    @Override
    public int getSlots() {
        return slots.size();
    }

    private static ItemStack stack(Key key, int count) {
        return key == null || count <= 0 ? ItemStack.EMPTY : key.handle(AEItemKey.class).toStack(count);
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return stack(slots.key(slot), slots.count(slot));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty())
            return stack;
        Key key = Keys.of(AEItemKey.of(stack));
        return stack(key, stack.getCount() - slots.insert(slot, key, stack.getCount(), simulate));
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        Key key = slots.key(slot);
        return key == null ? ItemStack.EMPTY : stack(key, slots.extract(slot, Math.min(amount, key.stackLimit()), simulate));
    }

    @Override
    public int getSlotLimit(int slot) {
        return slots.limit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return !stack.isEmpty() && slots.insert(slot, Keys.of(AEItemKey.of(stack)), 1, true) > 0;
    }
}
//?}
