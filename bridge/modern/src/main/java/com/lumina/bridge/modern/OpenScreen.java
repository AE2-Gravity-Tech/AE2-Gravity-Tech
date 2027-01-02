package com.lumina.bridge.modern;

import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.menu.AEBaseMenu;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.screen.Beside;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** AE2's screen that a player has open. On the server. */
record OpenScreen(ServerPlayer player, AEBaseMenu menu) implements Beside.Open {
    static void asked(ServerPlayer player, Data said) {
        if (Beside.Line.all != null && player.containerMenu instanceof AEBaseMenu menu && menu.getLocator() != null && menu.stillValid(player))
            Beside.Line.all.asked(new ModernPlayer(player), new OpenScreen(player, menu), said, data -> ModernScreens.beside(player, data));
    }

    @Override
    public @Nullable NetworkService network() {
        IActionHost host = menu.getLocator().locate(player, IActionHost.class);
        IGridNode node = host == null ? null : host.getActionableNode();
        return node == null || node.getGrid() == null ? null : node.getGrid().getService(Ae2Engine.class).engine();
    }

    @Override
    public boolean isHub() {
        return menu instanceof HubCpu.Shown shown && shown.lumina$cpu() != null;
    }

    @Override
    public @Nullable NetworkJob job() {
        return isHub() ? ((HubCpu.Shown) menu).lumina$cpu().job() : null;
    }

    @Override
    public void back(Player who) {
        // the same one: an ME chest has another screen that comes first
        if (!appeng.menu.MenuOpener.returnTo(menu.getType(), player, menu.getLocator()))
            TerminalOrders.back(player, menu.getLocator());
    }
}
