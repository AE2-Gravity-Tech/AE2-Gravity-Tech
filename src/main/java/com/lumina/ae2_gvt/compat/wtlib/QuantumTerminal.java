package com.lumina.ae2_gvt.compat.wtlib;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.terminal.TwinStarTerminal;
import de.mari_023.ae2wtlib.terminal.IUniversalWirelessTerminalItem;
import de.mari_023.ae2wtlib.wut.WUTHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The wireless twin-star pattern terminal when AE2 Wireless Terminals is loaded: the same item, made as one of its own terminals, so
 * it takes its cards (the quantum bridge card among them) and goes into the universal terminal. Without that mod the plain item is
 * registered under the same id (see {@link TwinStarTerminal}); nothing else in the mod refers to this class.
 */
public final class QuantumTerminal {
    private static final String ID = "wireless_" + TwinStarTerminal.ID;

    private QuantumTerminal() {
    }

    public static Item createItem() {
        return new QuantumTerminalItem();
    }

    /**
     * Tells ae2wtlib about the terminal. Called from the last-priority ITEMS register event: our item is registered by then but the
     * {@code DeferredHolder}s are only filled in after the event, so both are looked up in the registries themselves.
     */
    public static void register() {
        var item = (IUniversalWirelessTerminalItem) ForgeRegistries.ITEMS.getValue(new ResourceLocation(AE2GravityTech.MODID, ID));
        var menuType = ForgeRegistries.MENU_TYPES.getValue(new ResourceLocation(AE2GravityTech.MODID, ID));
        WUTHandler.addTerminal("twin_star_pattern",
                (player, locator, stack, returning) -> item.tryOpen(player, locator, stack, returning),
                QuantumTerminalMenuHost::new, menuType, item,
                "item.ae2_gvt." + ID);
    }
}
