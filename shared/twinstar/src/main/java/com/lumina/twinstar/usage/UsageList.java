package com.lumina.twinstar.usage;

import com.lumina.bridge.Face;
import com.lumina.bridge.Place;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.twinstar.api.IMachineAccess;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** What the machines of one network used up, and what its blocks sent on, as it is told to a page. */
public final class UsageList {
    /** The last 1, 5 and 30 minutes, in ticks. */
    public static final int[] WINDOWS = {1200, 6000, 36000};
    public static final String SPANS = "spans", ALL = "all", WORLD = "world", POS = "pos", KINDS = "kinds", LOOK = "look", LOADED = "loaded", BY = "by", BY_NAME = "byName", ROWS = "rows", WHAT = "what",
            TOTALS = "totals", OTHER = "other", DROPPED = "dropped";
    private static final int MOST = 600, MOST_ROWS = 40;

    private UsageList() {
    }

    /**
     * @param places where the network's nodes are: a sender that is one of them, or beside one, is listed
     * @param worlds by name; null for one that is not loaded
     */
    public static Data tell(Collection<IMachineAccess> interfaces, Set<Place> places, Function<String, @Nullable World> worlds, Function<Key, Data> write) {
        UsageLedger<Usage.Source, Key> ledger = Usage.ledger();
        long now = Usage.now();
        int[] buckets = new int[WINDOWS.length], spans = new int[WINDOWS.length];
        for (int i = 0; i < buckets.length; i++) {
            buckets[i] = ledger.bucketsFor(WINDOWS[i]);
            spans[i] = (int) ledger.spanTicks(now, buckets[i]);
        }
        Map<Usage.Source, IMachineAccess> sources = new LinkedHashMap<>();
        Map<Place, IMachineAccess> byPlace = new LinkedHashMap<>();
        for (IMachineAccess each : interfaces) {
            if (each.interfacePlace() == null)
                continue;
            byPlace.put(each.interfacePlace(), each);
            for (IMachineAccess machine : each.accessPoints())
                if (machine.getMachineWorld() != null)
                    sources.putIfAbsent(new Usage.Source(machine.getMachineWorld().place(machine.getMachinePos()), each.interfacePlace(), each.interfaceSide()), each);
        }
        for (Usage.Source each : ledger.sources())
            if (each.by() != null && byPlace.containsKey(each.by()))
                sources.putIfAbsent(each, byPlace.get(each.by()));
            else if (each.by() == null && isIn(places, each.at()))
                sources.putIfAbsent(each, null);
        DataList all = new DataList();
        sources.forEach((source, by) -> {
            if (all.size() >= MOST)
                return;
            UsageLedger.Usage<Key> used = ledger.usage(source, now, buckets);
            World world = worlds.apply(source.at().dimension());
            boolean loaded = world != null && world.isLoaded(source.at().pos());
            Key look = Usage.look(source.at(), loaded ? world.blockItem(source.at().pos()) : null);
            Data out = new Data().putString(WORLD, source.at().dimension()).putLong(POS, source.at().pos().packed()).putBoolean(LOADED, loaded).putInt(KINDS, used == null ? 0 : used.kinds());
            if (look != null)
                out.put(LOOK, write.apply(look));
            if (by != null) {
                out.putLong(BY, source.by().pos().packed());
                if (by.interfaceName() != null)
                    out.putString(BY_NAME, by.interfaceName());
            }
            DataList rows = new DataList();
            if (used != null) {
                for (int i = 0; i < Math.min(MOST_ROWS, used.keys().size()); i++)
                    rows.add(totals(new Data().put(WHAT, write.apply(used.keys().get(i))), used.of(i)));
                out.put(OTHER, totals(new Data(), used.other()));
            }
            all.add(out.put(ROWS, rows));
        });
        return new Data().putIntArray(SPANS, spans).put(ALL, all).putLong(DROPPED, ledger.droppedSources());
    }

    private static Data totals(Data to, long[] of) {
        for (int i = 0; i < of.length; i++)
            to.putLong(TOTALS + i, of[i]);
        return to;
    }

    private static boolean isIn(Set<Place> places, Place at) {
        if (places.contains(at))
            return true;
        for (Face face : Face.values())
            if (places.contains(new Place(at.dimension(), at.pos().relative(face, 1))))
                return true;
        return false;
    }
}
