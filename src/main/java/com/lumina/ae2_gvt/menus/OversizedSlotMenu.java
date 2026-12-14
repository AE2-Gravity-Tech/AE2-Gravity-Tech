package com.lumina.ae2_gvt.menus;

import java.util.IdentityHashMap;
import java.util.Map;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantic;
import appeng.util.ConfigInventory;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A menu of a machine whose slots hold more than a stack. Such a slot shows AE2's amount icon, which can't be picked up: with an
 * empty cursor a left click takes one stack of it, a right click half a stack, a shift click moves one stack into the player's
 * inventory.
 */
public abstract class OversizedSlotMenu extends AEBaseMenu {
    private final Map<Slot, Held> held = new IdentityHashMap<>();

    private record Held(ConfigInventory inventory, int index) {
    }

    protected OversizedSlotMenu(MenuType<?> menuType, int id, Inventory playerInventory, Object host) {
        super(menuType, id, playerInventory, host);
    }

    /** Adds {@code slot}, which shows {@code index} of {@code inventory}. */
    protected void addOversizedSlot(Slot slot, SlotSemantic semantic, ConfigInventory inventory, int index) {
        held.put(addSlot(slot, semantic), new Held(inventory, index));
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        Slot slot = slotId >= 0 && slotId < slots.size() ? slots.get(slotId) : null;
        Held there = slot == null ? null : held.get(slot);
        boolean pickUp = type == ClickType.PICKUP && (button == 0 || button == 1) && getCarried().isEmpty();
        if (there != null && (pickUp || type == ClickType.QUICK_MOVE)) {
            GenericStack shown = GenericStack.unwrapItemStack(slot.getItem());
            if (shown != null && shown.what() instanceof AEItemKey) {
                if (isServerSide())    // the client waits to be told
                    takeStack(there, pickUp && button == 1, type == ClickType.QUICK_MOVE, player);
                return;
            }
        }
        super.clicked(slotId, button, type, player);
    }

    private void takeStack(Held from, boolean half, boolean toInventory, Player player) {
        if (!(from.inventory().getKey(from.index()) instanceof AEItemKey key))
            return;
        int n = (int) Math.min(key.toStack().getMaxStackSize(), from.inventory().getAmount(from.index()));
        if (half)
            n = (n + 1) / 2;
        n = (int) from.inventory().extract(from.index(), key, n, Actionable.MODULATE);
        if (n <= 0)
            return;
        ItemStack stack = key.toStack(n);
        if (!toInventory) {
            setCarried(stack);
            return;
        }
        // the player's slots are the last ones added
        int first = slots.size();
        while (first > 0 && slots.get(first - 1).container == player.getInventory())
            first--;
        moveItemStackTo(stack, first, slots.size(), false);
        if (!stack.isEmpty())    // no room: back where it was
            from.inventory().insert(from.index(), key, stack.getCount(), Actionable.MODULATE);
    }
}
