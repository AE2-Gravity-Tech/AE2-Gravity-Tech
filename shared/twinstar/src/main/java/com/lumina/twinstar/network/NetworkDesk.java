package com.lumina.twinstar.network;

import com.lumina.bridge.Place;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.effect.Mark;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Desk;
import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.usage.UsageList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * What there is to know of a network, on the server: where a thing lies, what machines used up, and what the engine thinks of the ways to make a thing. The
 * page asks; only what is asked is worked out.
 */
public final class NetworkDesk implements Desk {
    public static final String ASKED = "asked", BACK = "back", REQUESTS = "requests", STORED = "stored", FIND = "find", USAGE = "usage", THEORY = "theory", LIGHT = "light", LIT = "lit", HUB = "hub",
            WHAT = "what", AMOUNT = "amount", ENDLESS = "endless", OUTSIDE = "outside", LOOK = "look", ALL = "all", WORLD = "world", POS = "pos", KNOWN = "known", LEVEL = "level", COST = "cost",
            RAW = "raw", MINED = "mined", ROUTES = "routes", MORE = "more", BEST = "best", MACHINE = "machine", IN = "in", OUT = "out", NEEDS = "needs", LOOP = "loop", STATUS = "status", ITEMS = "items",
            PATTERNS = "patterns", LOOPS = "loops", USERS = "users", ORDER = "order", SHOW = "show", MAP = "map", STATE = "state", SEEDS = "seeds", MINED_LOOP = "minedLoop";
    private static final int MOST_PLACES = 256, MOST_ROUTES = 24, MOST_LISTED = 64, MOST_NEEDS = 16, LIT_TICKS = 200, SOUGHT = 0xFF9A3C;

    private final Supplier<@Nullable NetworkEngine> network;
    private final Consumer<Player> back, requests;
    private final BiConsumer<Player, Key> order;
    private final @Nullable Key shown;
    private Player player;
    private Consumer<Data> tell;
    /**
     * @param network  asked each time: networks change while a page is open
     * @param back     opens again what the page was opened from
     * @param requests opens the page of what is to be in stock
     * @param order    opens the page to have a thing made
     * @param shown    the page starts with the ways to make it; null for the last leaf
     */
    public NetworkDesk(Supplier<@Nullable NetworkEngine> network, Consumer<Player> back, Consumer<Player> requests, BiConsumer<Player, Key> order) {
        this(network, back, requests, order, null);
    }

    public NetworkDesk(Supplier<@Nullable NetworkEngine> network, Consumer<Player> back, Consumer<Player> requests, BiConsumer<Player, Key> order, @Nullable Key shown) {
        this.network = network;
        this.back = back;
        this.requests = requests;
        this.order = order;
        this.shown = shown;
    }

    @Override
    public void opened(Player player, Consumer<Data> tell) {
        this.player = player;
        this.tell = tell;
        NetworkEngine engine = network.get();
        if (shown != null && engine != null)
            tell.accept(asked(SHOW).put(WHAT, engine.write(shown)));
    }

    private static Data asked(String what) {
        return new Data().putString(ASKED, what);
    }

    @Override
    public void told(Data said) {
        String what = said.getString(ASKED);
        if (what.equals(BACK) || what.equals(REQUESTS)) {
            (what.equals(BACK) ? back : requests).accept(player);
            return;
        }
        NetworkEngine engine = network.get();
        if (engine == null)
            return;
        Key key = said.contains(WHAT) ? engine.read(said.getData(WHAT)) : null;
        switch (what) {
            case STORED -> tell.accept(stored(engine));
            case USAGE -> tell.accept(asked(USAGE).put(ALL, UsageList.tell(engine.interfaces(), engine.network().places(), Twinstar.platform()::world, engine::write)));
            case LIGHT -> tell.accept(asked(LIGHT).putString(LIT, light(said)));
            case FIND -> {
                if (key != null)
                    tell.accept(find(engine, key));
            }
            case ORDER -> {
                if (key != null)
                    order.accept(player, key);
            }
            case STATE -> tell.accept(asked(STATE).put(STATE, engine.theoryStatus().write()));
            case MAP -> {
                Snapshot snap = engine.snapshot();
                if (snap != null)
                    for (com.lumina.twinstar.theory.TheoryMap.Part part : com.lumina.twinstar.theory.TheoryMap.parts(snap, engine::key, engine.network()::isEndless))
                        tell.accept(asked(MAP).put(MAP, part.write(engine::write)));
            }
            case THEORY -> tell.accept(key == null ? status(engine) : theory(engine, key));
            default -> {
            }
        }
    }

    private Data stored(NetworkEngine engine) {
        DataList all = new DataList();
        engine.network().storage().forEach((key, amount) -> {
            if (amount > 0)
                all.add(new Data().put(WHAT, engine.write(key)).putLong(AMOUNT, amount));
        });
        return asked(STORED).put(ALL, all);
    }

    private Data find(NetworkEngine engine, Key what) {
        DataList all = new DataList();
        List<com.lumina.bridge.network.Network.Holder> holders = new ArrayList<>(engine.network().holders(what));
        // what never runs out first, then where the most is
        holders.sort(Comparator.comparing((com.lumina.bridge.network.Network.Holder h) -> !h.endless()).thenComparing(h -> h.amount().negate()));
        for (var each : holders.subList(0, Math.min(MOST_PLACES, holders.size()))) {
            Data out = new Data().putString(AMOUNT, each.amount().toString()).putBoolean(ENDLESS, each.endless()).putBoolean(OUTSIDE, each.outside());
            if (each.look() != null)
                out.put(LOOK, engine.write(each.look()));
            if (each.at() != null)
                out.putString(WORLD, each.at().dimension()).putLong(POS, each.at().pos().packed());
            all.add(out);
        }
        return asked(FIND).put(WHAT, engine.write(what)).put(ALL, all);
    }

    /** How that went: a lang key's end. */
    private String light(Data said) {
        var world = Twinstar.platform().world(said.getString(WORLD));
        Pos at = new Pos(said.getLong(POS));
        if (world == null || !world.isLoaded(at))
            return "unloaded";
        if (!said.getString(WORLD).equals(player.world()))
            return "other_dimension";
        player.mark("sought", List.of(Mark.block(at, SOUGHT)), LIT_TICKS);
        return "done";
    }

    // ── the theory layer ──

    private Data status(NetworkEngine engine) {
        Snapshot snap = engine.snapshot();
        Data out = asked(THEORY).putBoolean(STATUS, true).putBoolean(KNOWN, snap != null);
        if (snap != null) {
            int patterns = 0;
            for (int i = 0; i < snap.patternCount(); i++)
                if (snap.pattern(i) != null)
                    patterns++;
            out.putInt(ITEMS, snap.itemCount()).putInt(PATTERNS, patterns).putInt(LOOPS, snap.sccCount() + snap.minedLoopCount());
        }
        DataList all = new DataList();
        for (Key product : engine.products())
            if (!engine.isMark(product))
                all.add(new Data().put(WHAT, engine.write(product)));
        return out.put(ALL, all);
    }

    private static DataList stacks(NetworkEngine engine, Map<Key, String> of) {
        DataList out = new DataList();
        of.forEach((key, amount) -> {
            if (out.size() < MOST_LISTED)
                out.add(new Data().put(WHAT, engine.write(key)).putString(AMOUNT, amount));
        });
        return out;
    }

    private static Data theory(NetworkEngine engine, Key what) {
        Snapshot snap = engine.snapshot();
        int x = engine.find(what);
        Data out = asked(THEORY).put(WHAT, engine.write(what));
        if (snap == null || x < 0 || x >= snap.itemCount())
            return out.putBoolean(KNOWN, false);
        out.putBoolean(KNOWN, true).putInt(LEVEL, snap.level(x)).putDouble(COST, snap.logCost(x)).putBoolean(RAW, snap.isRaw(x)).putBoolean(MINED, snap.isMined(x))
                .putBoolean(ENDLESS, engine.network().isEndless(what));
        DataList routes = new DataList();
        int[] makers = snap.producers(x);
        for (int p : makers) {
            Pattern pattern = snap.pattern(p);
            if (pattern == null || routes.size() >= MOST_ROUTES)
                continue;
            Map<Key, String> in = new LinkedHashMap<>(), made = new LinkedHashMap<>();
            for (int i = 0; i < pattern.inputCount(); i++)
                add(in, engine.key(pattern.inputItem(i)), pattern.inputAmount(i).bigValue());
            for (int i = 0; i < pattern.outputCount(); i++)
                add(made, engine.key(pattern.outputItem(i)), pattern.outputAmount(i).bigValue());
            Data route = new Data().putBoolean(BEST, p == snap.best(x)).putDouble(COST, snap.unitLogCost(p, x)).put(IN, stacks(engine, in)).put(OUT, stacks(engine, made));
            Key machine = pattern.machine >= 0 ? engine.key(pattern.machine) : null;
            if (machine != null)
                route.put(MACHINE, engine.write(machine));
            routes.add(route);
        }
        out.put(ROUTES, routes).putInt(MORE, Math.max(0, makers.length - routes.size()));
        List<Integer> order = new ArrayList<>();
        int[] needs = snap.bomItems(x);
        double[] amounts = snap.bomLog(x);
        for (int i = 0; i < needs.length; i++)
            if (needs[i] != x)
                order.add(i);
        order.sort(Comparator.comparingDouble(i -> -amounts[i]));
        DataList raw = new DataList();
        for (int i : order) {
            Key key = engine.key(needs[i]);
            if (key != null && raw.size() < MOST_NEEDS)
                raw.add(new Data().put(WHAT, engine.write(key)).putDouble(COST, amounts[i]));
        }
        out.put(NEEDS, raw);
        Map<Key, String> loop = new LinkedHashMap<>();
        if (snap.scc(x) >= 0 && snap.scc(x) < snap.sccCount()) {
            var members = snap.sccAt(snap.scc(x));
            for (int i = 0; i < members.memberCount(); i++)
                loop.put(engine.key(members.member(i)), "");
            Map<Key, String> seeds = new LinkedHashMap<>();
            for (int i = 0; i < members.seedCount(); i++)
                add(seeds, engine.key(members.seedItem(i)), members.seedAmount(i).bigValue());
            out.put(SEEDS, stacks(engine, seeds));
        } else
            for (int member : snap.minedCycle(x))
                loop.put(engine.key(member), "");
        out.putBoolean(MINED_LOOP, snap.isMined(x));
        loop.remove(null);
        Map<Key, String> users = new LinkedHashMap<>();
        for (int p : snap.consumers(x)) {
            Pattern pattern = snap.pattern(p);
            if (pattern != null && users.size() < MOST_LISTED && pattern.outputCount() > 0 && engine.key(pattern.outputItem(0)) != null)
                users.put(engine.key(pattern.outputItem(0)), "");
        }
        return out.put(LOOP, stacks(engine, loop)).put(USERS, stacks(engine, users));
    }

    private static void add(Map<Key, String> to, @Nullable Key key, java.math.BigInteger amount) {
        if (key != null)
            to.merge(key, amount.toString(), (a, b) -> new java.math.BigInteger(a).add(new java.math.BigInteger(b)).toString());
    }
}
