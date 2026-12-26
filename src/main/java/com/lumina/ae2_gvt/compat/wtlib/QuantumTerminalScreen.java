package com.lumina.ae2_gvt.compat.wtlib;

import appeng.client.gui.style.ScreenStyle;
import appeng.init.client.InitScreens;
import com.lumina.ae2_gvt.client.screen.TwinStarPatternTermScreen;
import com.lumina.ae2_gvt.terminal.TwinStarPatternTermMenu;
import de.mari_023.ae2wtlib.api.gui.ScrollingUpgradesPanel;
import de.mari_023.ae2wtlib.api.terminal.IUniversalTerminalCapable;
import de.mari_023.ae2wtlib.api.terminal.ItemWUT;
import de.mari_023.ae2wtlib.api.terminal.WTMenuHost;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * The wireless terminal's screen with AE2 Wireless Terminals: opened from its universal terminal it has the button (and the keys) that
 * go on to the next terminal, as that mod's own screens do.
 */
public class QuantumTerminalScreen extends TwinStarPatternTermScreen implements IUniversalTerminalCapable {
    private final ScrollingUpgradesPanel upgrades;

    public QuantumTerminalScreen(TwinStarPatternTermMenu menu, Inventory playerInventory, Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);
        if (getHost().getItemStack().getItem() instanceof ItemWUT)
            addToLeftToolbar(cycleTerminalButton());
        // the cards, and with a quantum bridge card its singularity
        upgrades = addUpgradePanel(widgets, menu);
    }

    @Override
    public void init() {
        super.init();
        upgrades.setMaxRows(Math.max(2, getVisibleRows()));
    }

    public static void register(RegisterMenuScreensEvent event, MenuType<TwinStarPatternTermMenu> menuType, String style) {
        InitScreens.register(event, menuType, QuantumTerminalScreen::new, style);
    }

    @Override
    public WTMenuHost getHost() {
        return (WTMenuHost) menu.getHost();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return super.keyPressed(keyCode, scanCode, modifiers) || checkForTerminalKeys(keyCode, scanCode);
    }
}
