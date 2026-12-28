package com.lumina.bridge.legacy;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** A slot of a machine's screen. On the player's computer there is no machine: there it only holds what the server says. */
final class MachineSlot extends Slot {
    final String block;
    final int number;
    private final @Nullable Panel panel;
    /** The stack last given out: the game changes its count and only then says so. */
    private @Nullable ItemStack given = Stacks.EMPTY;
    /** On the player's computer: the screen shows it. */
    boolean there = true;

    MachineSlot(ScreenSpec.Slots of, int number, @Nullable Panel panel) {
        super(new InventoryBasic("machine", false, 1), 0, of.left() + number % of.columns() * 18, of.top() + number / of.columns() * 18);
        this.block = of.name();
        this.number = number;
        this.panel = panel;
    }

    /** Null when the block is shorter now. */
    private @Nullable ItemSlots slots() {
        ItemSlots slots = panel == null ? null : panel.slots(block);
        return slots == null || number >= slots.size() ? null : slots;
    }

    @Override
    public @Nullable ItemStack getStack() {
        if (panel == null)
            return super.getStack();
        ItemSlots slots = slots();
        Key key = slots == null ? null : slots.key(number);
        int count = key == null ? 0 : slots.count(number);
        if (count == 0)
            return given = Stacks.EMPTY;
        if (Stacks.count(given) != count || !Keys.of(given).equals(key))
            given = Stacks.of(key, count);
        return given;
    }

    @Override
    public boolean getHasStack() {
        return !Stacks.isEmpty(getStack());
    }

    @Override
    public void putStack(@Nullable ItemStack stack) {
        if (panel == null) {
            super.putStack(stack);
            return;
        }
        ItemSlots slots = slots();
        if (slots == null)
            return;
        Key in = Stacks.key(stack);
        int count = Stacks.count(stack);
        if (slots.count(number) > 0)
            slots.extract(number, slots.count(number), false);
        if (in != null)
            slots.insert(number, in, count, false);
    }

    @Override
    public void onSlotChanged() {
        ItemSlots slots = slots();
        if (slots != null && !Stacks.isEmpty(given) && Stacks.count(given) != slots.count(number))
            putStack(given);
    }

    @Override
    public @Nullable ItemStack decrStackSize(int amount) {
        if (panel == null)
            return super.decrStackSize(amount);
        ItemSlots slots = slots();
        Key key = slots == null ? null : slots.key(number);
        int out = key == null ? 0 : slots.extract(number, amount, false);
        given = Stacks.EMPTY;
        return out == 0 ? Stacks.EMPTY : Stacks.of(key, out);
    }

    /** The player's computer lets the click through; the server knows. */
    @Override
    public boolean isItemValid(ItemStack stack) {
        ItemSlots slots = slots();
        Key key = Stacks.key(stack);
        return panel == null || slots != null && key != null && (key.equals(slots.key(number)) || slots.takes(number, key) || slots.insert(number, key, 1, true) > 0);
    }

    @Override
    public boolean canTakeStack(EntityPlayer player) {
        return true;
    }

    @Override
    public int getSlotStackLimit() {
        ItemSlots slots = slots();
        return slots == null ? 64 : slots.limit(number);
    }

    //? if >=1.8 {
    @Override
    public boolean isEnabled() {
        return there;
    }
    //?} else {
    /*@Override
    public boolean func_111238_b() {
        return there;
    }
    *///?}
}
