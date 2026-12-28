//? if >=1.8 {
package com.lumina.bridge.legacy;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.ItemSlots;

import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

/** A machine's {@link ItemSlots} as hoppers and pipes see them. */
final class SlotHandler implements IItemHandler {
    private final ItemSlots slots;

    SlotHandler(ItemSlots slots) {
        this.slots = slots;
    }

    @Override
    public int getSlots() {
        return slots.size();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return slots.key(slot) == null ? ItemStack.EMPTY : Stacks.of(slots.key(slot), slots.count(slot));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return stack.isEmpty() ? stack : Stacks.withCount(stack, stack.getCount() - slots.insert(slot, Keys.of(stack), stack.getCount(), simulate));
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        Key key = slots.key(slot);
        int out = key == null ? 0 : slots.extract(slot, Math.min(amount, key.stackLimit()), simulate);
        return out == 0 ? ItemStack.EMPTY : Stacks.of(key, out);
    }

    @Override
    public int getSlotLimit(int slot) {
        return slots.limit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return !stack.isEmpty() && slots.insert(slot, Keys.of(stack), 1, true) > 0;
    }
}
//?}
