package com.lumina.ae2_gvt.compat.wtlib;

import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.BackgroundPanel;
import appeng.init.client.InitScreens;
import com.lumina.ae2_gvt.client.screen.TwinStarPatternTermScreen;
import com.lumina.ae2_gvt.terminal.TwinStarPatternTermMenu;
import de.mari_023.ae2wtlib.wut.CycleTerminalButton;
import de.mari_023.ae2wtlib.wut.IUniversalTerminalCapable;
import de.mari_023.ae2wtlib.wut.ItemWUT;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

/**
 * The wireless terminal's screen with AE2 Wireless Terminals: opened from its universal terminal it has the button that goes on to
 * the next terminal, as that mod's own screens do.
 */
public class QuantumTerminalScreen extends TwinStarPatternTermScreen implements IUniversalTerminalCapable {
    public QuantumTerminalScreen(TwinStarPatternTermMenu menu, Inventory playerInventory, Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);
        if (((QuantumTerminalMenuHost) menu.getHost()).getItemStack().getItem() instanceof ItemWUT)
            addToLeftToolbar(new CycleTerminalButton(button -> cycleTerminal()));
        widgets.add("singularityBackground", new BackgroundPanel(style.getImage("singularityBackground")));
    }

    public static void register(MenuType<TwinStarPatternTermMenu> menuType, String style) {
        InitScreens.register(menuType, QuantumTerminalScreen::new, style);
    }
}
