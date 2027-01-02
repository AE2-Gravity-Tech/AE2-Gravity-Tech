package com.lumina.twinstar.client.order;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Window;
import com.lumina.twinstar.network.NetworkDesk;
import com.lumina.twinstar.theory.TheoryMap;
import com.lumina.twinstar.theory.TheoryStatus;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the theory viewer has heard from its desk. The status is asked every second; a new theory version brings the whole map again and makes the item details stale (the
 * shown ones are asked again), so the viewer follows the engine live.
 */
final class TheoryData {
    /** A pattern making an item; the engine's choice first. {@code logCost}: of one through it; +∞ when it cannot be made. */
    record Route(boolean best, double logCost, @Nullable Key machine) {
    }

    /** One raw material: log10 of how much one of the item needs. */
    record Raw(Key key, double log) {
    }

    record Amount(Key key, String amount) {
    }

    /**
     * What the theory layer says about one item.
     *
     * @param loop       its policy loop; empty when it is in none
     * @param sourceLoop for a mined item, the loop that makes it mined, in recipe order from it: the only way a player sees why it is taken from stock
     */
    record Item(Key key, boolean known, int level, double logCost, boolean raw, boolean mined, boolean infinite, List<Route> routes, int moreRoutes, List<Raw> bom, List<Key> loop, List<Amount> seeds,
                List<Key> sourceLoop) {
    }

    private final Window window;
    private TheoryStatus status = TheoryStatus.NONE;
    private @Nullable TheoryMap map;
    /** the map coming in, part by part */
    private long incoming = Long.MIN_VALUE;
    private TheoryMap.Item @Nullable [] items;
    private TheoryMap.Recipe @Nullable [] patterns;
    private int partsIn, partsTotal;
    /** the version the map was last asked for (not asked again while it comes) */
    private long mapAsked = Long.MIN_VALUE;
    private final Map<Key, Item> known = new HashMap<>();
    /** asked for and not answered yet */
    private final Set<Key> asked = new HashSet<>();

    TheoryData(Window window) {
        this.window = window;
    }

    private void ask(String what, @Nullable Key of) {
        Data out = new Data().putString(NetworkDesk.ASKED, what);
        if (of != null)
            out.put(NetworkDesk.WHAT, window.write(of));
        window.tell(out);
    }

    void askStatus() {
        ask(NetworkDesk.STATE, null);
    }

    /** The item's details, asking for them if they are not here yet (null until they come). */
    @Nullable Item item(Key key) {
        Item item = known.get(key);
        if (item == null && asked.add(key))
            ask(NetworkDesk.THEORY, key);
        return item;
    }

    TheoryStatus status() {
        return status;
    }

    /** The whole layer; null until the first one has fully come. */
    @Nullable TheoryMap map() {
        return map;
    }

    int partsIn() {
        return partsIn;
    }

    int partsTotal() {
        return partsTotal;
    }

    void told(Data in) {
        switch (in.getString(NetworkDesk.ASKED)) {
            case NetworkDesk.STATE -> status(TheoryStatus.read(in.getData(NetworkDesk.STATE)));
            case NetworkDesk.MAP -> part(TheoryMap.Part.read(in.getData(NetworkDesk.MAP), window::read));
            case NetworkDesk.THEORY -> {
                if (!in.getBoolean(NetworkDesk.STATUS))
                    item(in);
            }
            default -> {
            }
        }
    }

    private void status(TheoryStatus now) {
        boolean newer = now.version() != status.version();
        status = now;
        if (newer) {        // the old details stay on screen until the new ones come
            asked.clear();
            for (Key key : Set.copyOf(known.keySet()))
                if (asked.add(key))
                    ask(NetworkDesk.THEORY, key);
        }
        if (now.version() >= 0 && now.version() != mapAsked && (map == null || map.version() != now.version())) {
            mapAsked = now.version();
            ask(NetworkDesk.MAP, null);
        }
    }

    private void part(TheoryMap.Part part) {
        if (part.version() != incoming || items == null) {
            incoming = part.version();
            items = new TheoryMap.Item[part.itemTotal()];
            patterns = new TheoryMap.Recipe[part.patternTotal()];
            partsIn = 0;
        }
        partsTotal = part.count();
        for (int i = 0; i < part.items().size(); i++)
            items[part.itemStart() + i] = part.items().get(i);
        for (int i = 0; i < part.patterns().size(); i++)
            patterns[part.patternStart() + i] = part.patterns().get(i);
        if (++partsIn < part.count())
            return;
        // one that this game cannot read would have no picture: then there is no map
        if (Arrays.stream(items).allMatch(i -> i != null && i.key() != null))
            map = new TheoryMap(part.version(), List.of(items), List.of(patterns));
        items = null;
        patterns = null;
        incoming = Long.MIN_VALUE;
        partsIn = partsTotal = 0;
    }

    private List<Amount> amounts(Data in, String name) {
        List<Amount> out = new ArrayList<>();
        for (Data each : in.getList(name)) {
            Key key = window.read(each.getData(NetworkDesk.WHAT));
            if (key != null)
                out.add(new Amount(key, each.getString(NetworkDesk.AMOUNT)));
        }
        return out;
    }

    private void item(Data in) {
        Key key = window.read(in.getData(NetworkDesk.WHAT));
        if (key == null)
            return;
        List<Route> routes = new ArrayList<>();
        for (Data each : in.getList(NetworkDesk.ROUTES))
            routes.add(new Route(each.getBoolean(NetworkDesk.BEST), each.getDouble(NetworkDesk.COST), each.contains(NetworkDesk.MACHINE) ? window.read(each.getData(NetworkDesk.MACHINE)) : null));
        // as the engine takes them
        routes.sort(java.util.Comparator.comparing((Route r) -> !r.best).thenComparingDouble(r -> r.logCost));
        List<Raw> bom = new ArrayList<>();
        for (Data each : in.getList(NetworkDesk.NEEDS)) {
            Key raw = window.read(each.getData(NetworkDesk.WHAT));
            if (raw != null)
                bom.add(new Raw(raw, each.getDouble(NetworkDesk.COST)));
        }
        List<Key> loop = amounts(in, NetworkDesk.LOOP).stream().map(Amount::key).toList();
        boolean source = in.getBoolean(NetworkDesk.MINED_LOOP);
        known.put(key, new Item(key, in.getBoolean(NetworkDesk.KNOWN), in.getInt(NetworkDesk.LEVEL), in.getDouble(NetworkDesk.COST), in.getBoolean(NetworkDesk.RAW), in.getBoolean(NetworkDesk.MINED),
                in.getBoolean(NetworkDesk.ENDLESS), routes, in.getInt(NetworkDesk.MORE), bom, source ? List.of() : loop, amounts(in, NetworkDesk.SEEDS), source ? loop : List.of()));
        asked.remove(key);
    }
}
