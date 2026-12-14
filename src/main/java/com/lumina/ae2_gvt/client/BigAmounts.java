package com.lumina.ae2_gvt.client;

import java.lang.ref.WeakReference;
import java.math.BigInteger;
import java.util.Map;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import org.jetbrains.annotations.Nullable;
import com.lumina.ae2_gvt.AE2GravityTech;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The exact amounts of the keys the open terminal's network holds beyond AE2's long (see {@code BigAmountSync}). */
@Mod.EventBusSubscriber(modid = AE2GravityTech.MODID, value = Dist.CLIENT)
public final class BigAmounts {
    private static WeakReference<AbstractContainerMenu> menu = new WeakReference<>(null);
    private static volatile Map<AEKey, BigInteger> amounts = Map.of();

    private BigAmounts() {
    }

    public static void set(Map<AEKey, BigInteger> exact) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            menu = new WeakReference<>(player.containerMenu);
            amounts = Map.copyOf(exact);
        }
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        amounts = Map.of();
        menu.clear();
    }

    /** Text for a key AE2 lists as the long maximum, or null when the key is not one of the oversized ones. */
    public static @Nullable String format(AEKey key, AmountFormat format) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu != menu.get())
            return null;
        BigInteger exact = amounts.get(key);
        if (exact == null)
            return null;
        int perUnit = (int) Math.min(Integer.MAX_VALUE, Math.max(1, key.getType().getAmountPerUnit()));
        return format == AmountFormat.FULL
                ? com.lumina.corelib.util.BigAmountFormat.fullForm(exact, perUnit, "")
                : slotForm(exact, perUnit);
    }

    private static final String[] UNITS = {"", "K", "M", "G", "T", "P", "E", "Z", "Y", "R", "Q"};

    /** As AE2 writes a slot label: one decimal and a unit (9.2E, 34Q); past the units, 1.2e33 (the screen draws that smaller). */
    private static String slotForm(BigInteger exact, int perUnit) {
        java.math.BigDecimal d = new java.math.BigDecimal(exact).divide(java.math.BigDecimal.valueOf(perUnit), java.math.MathContext.DECIMAL128);
        int digits = d.precision() - d.scale();
        int group = Math.max(0, (digits - 1) / 3);
        if (group < UNITS.length)
            return trimmed(d.movePointLeft(3 * group)) + UNITS[group];
        return trimmed(d.movePointLeft(digits - 1)) + "e" + (digits - 1);
    }

    private static String trimmed(java.math.BigDecimal d) {
        String s = d.setScale(1, java.math.RoundingMode.DOWN).toPlainString();
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
}
