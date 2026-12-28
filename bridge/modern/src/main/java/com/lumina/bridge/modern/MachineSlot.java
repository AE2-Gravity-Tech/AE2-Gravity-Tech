package com.lumina.bridge.modern;

import appeng.api.stacks.AEItemKey;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** A slot of a machine's screen. On the player's computer there is no machine: there it only holds what the server says. */
final class MachineSlot extends Slot {
    final String block;
    final int number;
    private final @Nullable Panel panel;
    /** The stack last given out: some callers change its count and only then say so. */
    private ItemStack given = ItemStack.EMPTY;
    /** On the player's computer: the screen shows it. */
    boolean there = true;

    MachineSlot(ScreenSpec.Slots of, int number, @Nullable Panel panel) {
        //? if >=26.4 {
        /*super(new SimpleContainer(1), 0, of.left() + number % of.columns() * 18, of.top() + number / of.columns() * 18, Section.CONTAINER);
        *///?} else {
        super(new SimpleContainer(1), 0, of.left() + number % of.columns() * 18, of.top() + number / of.columns() * 18);
        //?}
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
    public ItemStack getItem() {
        if (panel == null)
            return super.getItem();
        ItemSlots slots = slots();
        Key key = slots == null ? null : slots.key(number);
        int count = key == null ? 0 : slots.count(number);
        if (count == 0)
            return given = ItemStack.EMPTY;
        if (given.getCount() != count || !Keys.of(AEItemKey.of(given)).equals(key))
            given = key.handle(AEItemKey.class).toStack(count);
        return given;
    }

    @Override
    public boolean hasItem() {
        return !getItem().isEmpty();
    }

    @Override
    public void set(ItemStack stack) {
        if (panel == null) {
            super.set(stack);
            return;
        }
        ItemSlots slots = slots();
        if (slots == null)
            return;
        ItemStack in = stack.copy();
        if (slots.count(number) > 0)
            slots.extract(number, slots.count(number), false);
        if (!in.isEmpty())
            slots.insert(number, Keys.of(AEItemKey.of(in)), in.getCount(), false);
    }

    @Override
    public void setChanged() {
        ItemSlots slots = slots();
        if (slots != null && given.getCount() != slots.count(number) && !given.isEmpty())
            set(given);
    }

    @Override
    public ItemStack remove(int amount) {
        if (panel == null)
            return super.remove(amount);
        ItemSlots slots = slots();
        Key key = slots == null ? null : slots.key(number);
        int out = key == null ? 0 : slots.extract(number, amount, false);
        return out == 0 ? ItemStack.EMPTY : key.handle(AEItemKey.class).toStack(out);
    }

    /** The player's computer lets the click through; the server knows. */
    @Override
    public boolean mayPlace(ItemStack stack) {
        ItemSlots slots = slots();
        return panel == null || slots != null && !stack.isEmpty() && fits(slots, stack);
    }

    /** It, or what would be there without what is in it now. */
    private boolean fits(ItemSlots slots, ItemStack stack) {
        Key key = Keys.of(AEItemKey.of(stack));
        return key.equals(slots.key(number)) || slots.insert(number, key, 1, true) > 0 || slots.takes(number, key);
    }

    @Override
    public boolean mayPickup(Player player) {
        return true;
    }

    @Override
    public int getMaxStackSize() {
        ItemSlots slots = slots();
        return slots == null ? 64 : slots.limit(number);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return Math.min(getMaxStackSize(), stack.getMaxStackSize());
    }

    @Override
    public boolean isActive() {
        return there;
    }
}
