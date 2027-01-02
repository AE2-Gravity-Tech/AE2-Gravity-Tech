package com.lumina.bridge.modern;

import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEKey;
import appeng.api.storage.ISubMenuHost;
import appeng.menu.ISubMenu;
//? if >=1.21 {
import appeng.menu.locator.MenuHostLocator;
//?} else {
/*import appeng.menu.locator.MenuLocator;
*///?}
import appeng.menu.me.crafting.CraftAmountMenu;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.network.Ordering;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** Asks {@link Ordering} first when a player picks something to be made; the mixin calls it and does nothing else. */
public final class TerminalOrders {
    /** AE2's screen is wanted this time. Server thread only. */
    private static boolean original;

    private TerminalOrders() {
    }

    //? if >=1.21 {
    public static boolean open(ServerPlayer player, MenuHostLocator locator, AEKey what, int amount) {
    //?} else {
    /*public static boolean open(ServerPlayer player, MenuLocator locator, AEKey what, int amount) {
    *///?}
        if (original || player instanceof GuiFakePlayer)
            return false;
        return Ordering.open(new ModernPlayer(player), Keys.of(what), amount, new Ordering.Origin() {
            @Override
            public @Nullable NetworkService network() {
                IActionHost host = locator.locate(player, IActionHost.class);
                IGridNode node = host == null ? null : host.getActionableNode();
                return node == null || node.getGrid() == null ? null : node.getGrid().getService(Ae2Engine.class).engine();
            }

            @Override
            public void back(Player who) {
                TerminalOrders.back(player, locator);
            }

            @Override
            public void original(Player who) {
                original = true;
                try {
                    CraftAmountMenu.open(player, locator, what, amount);
                } finally {
                    original = false;
                }
            }
        });
    }

    /** Opens the terminal it was. */
    //? if >=1.21 {
    static void back(ServerPlayer player, MenuHostLocator locator) {
    //?} else {
    /*static void back(ServerPlayer player, MenuLocator locator) {
    *///?}
        ISubMenuHost host = locator.locate(player, ISubMenuHost.class);
        if (host != null)
            host.returnToMainMenu(player, new ISubMenu() {
                @Override
                //? if >=1.21 {
                public MenuHostLocator getLocator() {
                //?} else {
                /*public MenuLocator getLocator() {
                *///?}
                    return locator;
                }

                @Override
                public ISubMenuHost getHost() {
                    return host;
                }
            });
        else
            player.closeContainer();
    }
}
