package com.lumina.bridge.modern;

import com.lumina.bridge.content.Items;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.OpenView;
import com.lumina.bridge.screen.ScreenSpec;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;

/** What the screen on the player's computer asks of its menu. */
public final class ScreenSide {
    private static final Items ITEMS = new ModernItems();

    private ScreenSide() {
    }

    public static MenuType<TerminalMenu> terminal() {
        return Terminals.menu();
    }

    public static MenuType<MachineMenu> type() {
        return ModernScreens.type;
    }

    public static ScreenSpec spec(MachineMenu menu) {
        return menu.spec;
    }

    public static Data shown(MachineMenu menu) {
        return menu.shown;
    }

    public static void act(MachineMenu menu, String what, int value) {
        ModernScreens.act(menu.containerId, what, value);
    }

    /** For {@link com.lumina.bridge.screen.Beside}; false when it is too long. */
    public static boolean ask(Data data) {
        return ModernScreens.ask(data);
    }

    public static void slots(MachineMenu menu, OpenView view) {
        for (Slot slot : menu.slots)
            if (slot instanceof MachineSlot own)
                own.there = view.isThere(own.block, own.number);
    }

    /** For the development runs. */
    public static com.lumina.bridge.content.Player player(net.minecraft.server.level.ServerPlayer of) {
        return new ModernPlayer(of);
    }

    public static Items items() {
        return ITEMS;
    }

    public static Component component(Text text) {
        return ModernPlayer.component(text);
    }
}
