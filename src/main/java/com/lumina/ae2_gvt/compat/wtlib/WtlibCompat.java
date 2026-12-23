package com.lumina.ae2_gvt.compat.wtlib;

import appeng.items.tools.powered.WirelessTerminalItem;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.fml.ModList;

/**
 * Reflection bridge to {@link QuantumTerminal}.
 *
 * <p>AE2 Wireless Terminals is optional, and its API classes ({@code de.mari_023.ae2wtlib.*}) are
 * not on the classpath without that mod. Linking to {@link QuantumTerminal} directly from
 * {@code TwinStarTerminal} made the JVM verify that class against the missing {@code ItemWT} and
 * fail the whole mod at construction even though the AE2WTLib branch was never taken. All such
 * links therefore go through reflection here; this class itself has no AE2WTLib types in its
 * signatures or constant pool.
 */
public final class WtlibCompat {
    private static final String QUANTUM_TERMINAL = "com.lumina.ae2_gvt.compat.wtlib.QuantumTerminal";

    private WtlibCompat() {
    }

    public static boolean isLoaded() {
        return ModList.get().isLoaded("ae2wtlib");
    }

    public static WirelessTerminalItem createItem() {
        return (WirelessTerminalItem) invoke("createItem");
    }

    @SuppressWarnings("unchecked")
    public static <T extends AbstractContainerMenu> MenuType<T> menuType() {
        return (MenuType<T>) invoke("menuType");
    }

    public static void register() {
        invoke("register");
    }

    private static Object invoke(String method) {
        try {
            Class<?> type = Class.forName(QUANTUM_TERMINAL);
            return type.getMethod(method).invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("AE2 Wireless Terminals compatibility call failed: " + method, e);
        }
    }
}
