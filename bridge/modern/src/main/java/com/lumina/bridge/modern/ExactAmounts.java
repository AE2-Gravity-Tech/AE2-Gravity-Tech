package com.lumina.bridge.modern;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.menu.me.common.MEStorageMenu;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.modern.client.ClientEntry;
import com.lumina.bridge.port.IBigStorage;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** AE2 tells a terminal amounts as longs. Once a second the players with one open are told how much there really is of what is more than that. */
public final class ExactAmounts {
    private static final int EVERY = 20, MOST_KEYS = 256, MOST_DIGITS = 36;
    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);
    static final String EXACT = "exact";
    /** What each was told last: the same again is not sent. */
    private static final Map<MEStorageMenu, Map<Key, BigInteger>> TOLD = new WeakHashMap<>();
    private static final String[] UNITS = {"", "K", "M", "G", "T", "P", "E", "Z", "Y", "R", "Q"};

    private ExactAmounts() {
    }

    // ── on the server ──

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % EVERY != 0)
            return;
        Map<IGrid, Map<Key, BigInteger>> known = new IdentityHashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.containerMenu instanceof MEStorageMenu menu))
                continue;
            //? if >=1.21 {
            IGridNode node = menu.getGridNode();
            //?} else {
            /*IGridNode node = menu.getNetworkNode();
            *///?}
            IGrid grid = node == null ? null : node.getGrid();
            Map<Key, BigInteger> now = grid == null ? Map.of() : known.computeIfAbsent(grid, ExactAmounts::beyondLong);
            if (now.equals(TOLD.put(menu, now)))
                continue;
            DataList list = new DataList();
            now.forEach((key, amount) -> list.add(new Data().put("key", ModernItems.tag(Keys.toAe(key))).putString("amount", amount.toString())));
            ModernScreens.send(player, new ModernLooks.Told(Pos.of(0, 0, 0), new Data().put(EXACT, list)));
        }
    }

    private static Map<Key, BigInteger> beyondLong(IGrid grid) {
        Map<Key, BigInteger> all = new LinkedHashMap<>();
        for (IBigStorage each : ((Ae2Grid) grid.getService(Ae2Engine.class)).drives.big())
            each.forEachStored((key, amount) -> all.merge(key, amount, BigInteger::add));
        all.values().removeIf(amount -> amount.compareTo(LONG_MAX) <= 0);
        while (all.size() > MOST_KEYS)
            all.remove(all.keySet().iterator().next());
        return all;
    }

    // ── on the player's computer ──

    private static WeakReference<AbstractContainerMenu> menu = new WeakReference<>(null);
    private static volatile Map<AEKey, BigInteger> amounts = Map.of();

    static void arrived(Data told) {
        Map<AEKey, BigInteger> now = new HashMap<>();
        for (Data each : told.getList(EXACT)) {
            AEKey key = ModernItems.key(each.getData("key"));
            if (key != null)
                now.put(key, new BigInteger(each.getString("amount")));
        }
        menu = new WeakReference<>(ClientEntry.player().containerMenu);
        amounts = now;
    }

    /** Null when AE2 has it right. */
    public static @Nullable String written(AEKey key, long shown, AmountFormat format) {
        BigInteger exact = shown < Long.MAX_VALUE || amounts.isEmpty() ? null : amounts.get(key);
        if (exact == null || ClientEntry.player() == null || ClientEntry.player().containerMenu != menu.get())
            return null;
        int unit = Math.max(1, key.getType().getAmountPerUnit());
        BigDecimal amount = new BigDecimal(exact).divide(BigDecimal.valueOf(unit), MathContext.DECIMAL128);
        return format == AmountFormat.FULL ? full(amount) : small(amount);
    }

    /** All its digits, as far as somebody would read them. */
    private static String full(BigDecimal amount) {
        int digits = amount.precision() - amount.scale();
        return digits <= MOST_DIGITS ? new DecimalFormat("#,##0.###").format(amount) : amount.movePointLeft(digits - 1).setScale(3, RoundingMode.DOWN).toPlainString() + "e" + (digits - 1);
    }

    /** In the four signs a slot has room for: 9.2E, 34Q, 120Q, and 1e35 past the units. */
    static String small(BigDecimal amount) {
        int digits = amount.precision() - amount.scale(), group = Math.max(0, (digits - 1) / 3);
        if (group >= UNITS.length)
            return amount.movePointLeft(digits - 1).setScale(0, RoundingMode.DOWN).toPlainString() + "e" + (digits - 1);
        BigDecimal in = amount.movePointLeft(3 * group);
        String text = in.setScale(digits - 3 * group > 1 ? 0 : 1, RoundingMode.DOWN).toPlainString();
        return (text.endsWith(".0") ? text.substring(0, text.length() - 2) : text) + UNITS[group];
    }
}
