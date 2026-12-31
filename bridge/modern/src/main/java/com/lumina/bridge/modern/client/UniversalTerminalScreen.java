package com.lumina.bridge.modern.client;

//? if <26.1 {
import appeng.client.gui.style.ScreenStyle;
import com.lumina.bridge.modern.TerminalMenu;
import com.lumina.bridge.modern.UniversalTerminal;
//? if >=1.21 {
import de.mari_023.ae2wtlib.api.gui.ScrollingUpgradesPanel;
import de.mari_023.ae2wtlib.api.terminal.IUniversalTerminalCapable;
import de.mari_023.ae2wtlib.api.terminal.ItemWUT;
import de.mari_023.ae2wtlib.api.terminal.WTMenuHost;
//?} else {
/*import appeng.client.gui.widgets.BackgroundPanel;
import de.mari_023.ae2wtlib.wut.CycleTerminalButton;
import de.mari_023.ae2wtlib.wut.IUniversalTerminalCapable;
import de.mari_023.ae2wtlib.wut.ItemWUT;
*///?}
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** {@link TerminalScreen} of an {@link UniversalTerminal}: that mod's cards, and out of a universal terminal its button to the next one. */
final class UniversalTerminalScreen extends TerminalScreen implements IUniversalTerminalCapable {
    /** Ours with the places of what that mod adds. */
    //? if >=1.21 {
    static final String STYLE = "/screens/terminals/ae2_gvt_universal_terminal.json";
    //?} else {
    /*static final String STYLE = "/screens/terminals/ae2_gvt_universal_terminal_1201.json";
    *///?}
    private final UniversalTerminal.Host host;
    //? if >=1.21
    private final ScrollingUpgradesPanel cards;

    private UniversalTerminalScreen(TerminalMenu menu, Inventory inventory, Component title, ScreenStyle style, UniversalTerminal.Host host) {
        super(menu, inventory, title, style);
        this.host = host;
        boolean universal = host.getItemStack().getItem() instanceof ItemWUT;
        //? if >=1.21 {
        if (universal)
            addToLeftToolbar(cycleTerminalButton());
        cards = addUpgradePanel(widgets, menu);
        //?} else {
        /*if (universal)
            addToLeftToolbar(new CycleTerminalButton(button -> cycleTerminal()));
        widgets.add("singularityBackground", new BackgroundPanel(style.getImage("singularityBackground")));
        *///?}
    }

    /** The part on a cable shares the menu, not the cards. */
    static TerminalScreen of(TerminalMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        return menu.getHost() instanceof UniversalTerminal.Host host ? new UniversalTerminalScreen(menu, inventory, title, style, host) : new TerminalScreen(menu, inventory, title, style);
    }

    //? if >=1.21 {
    @Override
    public void init() {
        super.init();
        cards.setMaxRows(Math.max(2, getVisibleRows()));
    }

    @Override
    public WTMenuHost getHost() {
        return host;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return super.keyPressed(key, scan, modifiers) || checkForTerminalKeys(key, scan);
    }
    //?}
}
//?}
