package com.lumina.ae2_gvt.compat.wtlib;

import appeng.menu.locator.ItemMenuHostLocator;
import de.mari_023.ae2wtlib.api.terminal.ItemWT;
import de.mari_023.ae2wtlib.api.terminal.ItemWUT;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * The twin-star pattern terminal as one of AE2 Wireless Terminals' own: its upgrade slots (the quantum bridge card among them),
 * its universal terminal. It exists only when that mod is there. Like the plain wireless one it opens only when it is connected.
 */
public class QuantumTerminalItem extends ItemWT {
    @Override
    public MenuType<?> getMenuType(ItemMenuHostLocator locator, Player player) {
        return QuantumTerminal.menuType();
    }

    @Override
    public boolean open(Player player, ItemMenuHostLocator locator, boolean returningFromSubmenu) {
        if (!player.level().isClientSide()) {
            ItemStack stack = locator.locateItem(player);
            // the universal terminal already counts as this one: refused, it could neither be opened nor switched any more,
            // so there it opens without a network, as that mod's own terminals do
            if (!stack.isEmpty() && !(stack.getItem() instanceof ItemWUT)) {
                if (!player.isCreative() && getAECurrentPower(stack) <= 0) {
                    player.displayClientMessage(Component.translatable("ae2_gvt.wireless_terminal.no_power"), true);
                    return false;
                }
                if (getMenuHost(player, locator, null) instanceof QuantumTerminalMenuHost host) {
                    host.refreshLink();
                    if (!host.getLinkStatus().connected()) {
                        player.displayClientMessage(host.getLinkStatus().statusDescription(), true);
                        return false;
                    }
                }
            }
        }
        return super.open(player, locator, returningFromSubmenu);
    }
}
