package com.lumina.twinstar.usage;

import com.lumina.bridge.Place;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.Moved;
import com.lumina.twinstar.api.IMachine;
import com.lumina.twinstar.monitor.Transfers;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * What the machines of every network used up in the last half hour, and what blocks sent on. One ledger for the whole server, kept in memory only, and tied
 * to no network, so one that is split or joined keeps its history. Server thread only.
 */
public final class Usage {
    /** A hub's run put it into the machine; an interface keeps it there. The others are {@link Transfers}'. */
    public static final int HUB = 1, STOCK = 2;

    /**
     * What used or sent something.
     *
     * @param by the interface it works through; null for a block that sends by itself
     */
    public record Source(Place at, @Nullable Place by, int side) {
    }

    private static final int PRUNE_EVERY = 200;
    private static UsageLedger<Source, Key> ledger = new UsageLedger<>(0);
    /** What stands there, as a thing to look at; as it was seen last. */
    private static final Map<Place, Key> LOOKS = new HashMap<>();
    private static long started = System.nanoTime(), pruned;

    private Usage() {
    }

    /** With each server. */
    public static void start() {
        ledger = new UsageLedger<>(0);
        LOOKS.clear();
        started = System.nanoTime();
        pruned = 0;
        Transfers.setSink((from, to, key, amount, kind) -> add(new Source(from, null, -1), key, amount, kind));
        Moved.told = (from, key, amount, how) -> add(new Source(from, null, -1), key, amount, switch (how) {
            case IN -> Transfers.IMPORT_BUS;
            case BUS -> Transfers.EXPORT_BUS;
            case INTERFACE -> Transfers.INTERFACE;
            case OTHER -> Transfers.OTHER;
        });
    }

    /** Ticks since then, whatever the game's clock does. */
    static long now() {
        return (System.nanoTime() - started) / 50_000_000L;
    }

    static UsageLedger<Source, Key> ledger() {
        ledger.prune(now());
        return ledger;
    }

    public static void add(Source source, Key key, long amount, int kind) {
        long now = now();
        ledger.add(source, key, amount, now, kind, null);
        if (now - pruned >= PRUNE_EVERY) {
            pruned = now;
            ledger.prune(now);
            if (LOOKS.size() > 4 * UsageLedger.MAX_SOURCES)
                LOOKS.clear();
        }
    }

    /** Into a machine an interface stands for. */
    public static void used(IMachine machine, Key key, long amount, int kind) {
        if (machine.getMachineWorld() == null || machine.interfacePlace() == null)
            return;
        add(new Source(machine.getMachineWorld().place(machine.getMachinePos()), machine.interfacePlace(), machine.interfaceSide()), key, amount, kind);
    }

    static @Nullable Key look(Place at, @Nullable Key seen) {
        if (seen == null)
            return LOOKS.get(at);
        LOOKS.put(at, seen);
        return seen;
    }
}
