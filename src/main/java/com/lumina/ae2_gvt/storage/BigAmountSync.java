package com.lumina.ae2_gvt.storage;

import java.math.BigInteger;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.menu.me.common.MEStorageMenu;
import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.payload.BigAmountsPayload;
import com.lumina.ae2_gvt.payload.ModNet;
import com.lumina.twinstar.api.ITwinStarService;
import com.lumina.twinstar.service.TwinStarService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * AE2 sends a terminal amounts as longs, so a key held beyond that shows as the long maximum. Once a second the players with a
 * terminal open are sent the exact totals of just those keys (counted as the engine counts them).
 */
@Mod.EventBusSubscriber(modid = AE2GravityTech.MODID)
public final class BigAmountSync {
    private static final int PERIOD_TICKS = 20;
    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);
    /** What each player was last sent, so an unchanged state costs no packet. */
    private static final Map<MEStorageMenu, Map<AEKey, BigInteger>> SENT = new WeakHashMap<>();

    private BigAmountSync() {
    }

    @SubscribeEvent
    static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % PERIOD_TICKS != 0)
            return;
        Map<IGrid, Map<AEKey, BigInteger>> snapshots = new IdentityHashMap<>();
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!(player.containerMenu instanceof MEStorageMenu menu))
                continue;
            var node = menu.getNetworkNode();
            IGrid grid = node == null ? null : node.getGrid();
            Map<AEKey, BigInteger> now = grid == null ? Map.of() : snapshots.computeIfAbsent(grid, BigAmountSync::oversized);
            // A newly opened menu always gets a full snapshot, including an empty one.
            if (now.equals(SENT.put(menu, now)))
                continue;
            ModNet.toPlayer(player, new BigAmountsPayload(now));
        }
    }

    private static Map<AEKey, BigInteger> oversized(IGrid grid) {
        // the keys the network lists as the long maximum are the ones AE2 cannot say; the engine counts them exactly, over
        // every big storage it knows (disks in drives, big storage blocks, other mods' through their adapters)
        var service = (TwinStarService) grid.getService(ITwinStarService.class);
        Map<AEKey, BigInteger> over = new LinkedHashMap<>();
        java.util.function.Function<AEKey, BigInteger> stock = null;
        for (var entry : grid.getStorageService().getCachedInventory()) {
            if (entry.getLongValue() != Long.MAX_VALUE && entry.getLongValue() >= 0)
                continue;
            if (stock == null)
                stock = service.stockReader();
            BigInteger exact = stock.apply(entry.getKey());
            if (exact.compareTo(LONG_MAX) > 0)
                over.put(entry.getKey(), exact);
        }
        return over;
    }
}
