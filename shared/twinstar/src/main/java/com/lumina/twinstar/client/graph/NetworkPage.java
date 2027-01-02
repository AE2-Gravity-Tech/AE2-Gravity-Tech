package com.lumina.twinstar.client.graph;

import com.lumina.twinstar.client.order.TheoryGraph;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Field;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.Window;
import com.lumina.corelib.util.BigAmountFormat;
import com.lumina.twinstar.monitor.Transfers;
import com.lumina.twinstar.network.NetworkDesk;
import com.lumina.twinstar.usage.Usage;
import com.lumina.twinstar.usage.UsageList;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * What there is to know of a network, on three leaves: where a thing lies, what machines used up lately, and the ways the engine sees to make a thing. On the
 * left what to choose from, on the right the chosen one. Kinds of things are told by shapes, not by colour alone.
 */
public final class NetworkPage implements Page {
    private static final int HEAD = 26, ROW = 20, TALL = 30, ASK_TICKS = 40, GREY = 0xFF8D94A3;
    private static final long TWICE_MS = 400;
    private static final String[] DISK = {".####..", ".#####.", ".#...#.", ".#...#.", ".#####.", ".###.#.", ".#####."}, OUTSIDE = {".......", "#######", "#.....#", "#######", "#..#..#", "#.....#", "#######"},
            INTO = {"...#...", "...#...", ".#####.", "..###..", "...#...", "#.....#", "#######"}, OUT = {"...#...", "..###..", ".#####.", "...#...", "...#...", "#.....#", "#######"},
            LACKS = {"...#...", "...#...", "...#...", "...#...", "...#...", ".......", "...#..."}, USES = {"..###..", ".#...#.", "#..#..#", "#.###.#", "#..#..#", ".#...#.", "..###.."};

    private enum Leaf {
        ORDER("order"), FINDER("finder"), USAGE("usage"), THEORY("theory");

        final String id;

        Leaf(String id) {
            this.id = id;
        }
    }

    private record Spot(int x, int y, int w, int h, Runnable does) {
    }

    private record Stored(Key what, long amount) {
    }

    private record Place(@Nullable Key look, BigInteger amount, boolean endless, boolean outside, String world, long pos) {
    }

    private record Row(Key what, long[] totals) {
    }

    private record Machine(@Nullable Key look, String world, long pos, boolean loaded, int kinds, boolean isSender, long by, String byName, List<Row> rows, long[] other) {
        String id() {
            return world + "|" + pos + "|" + by + "|" + isSender;
        }

        boolean isImporter() {
            return isSender && kinds == Transfers.IMPORT_BUS;
        }
    }

    private record Amount(Key what, String amount) {
    }

    private record Route(boolean best, double cost, @Nullable Key machine, List<Amount> in, List<Amount> out) {
    }

    private record Need(Key what, double log) {
    }

    private record Theory(Key what, boolean known, int level, double cost, boolean raw, boolean mined, boolean endless, List<Route> routes, int more, List<Need> needs, List<Amount> loop, List<Amount> users) {
    }

    // what the player chose last stays for the next time
    private static Leaf leaf = Leaf.ORDER;
    private static int span = 1;
    private static boolean showIdle;

    private Window window;
    private Field search;
    private boolean typing;
    private final List<Spot> presses = new ArrayList<>();
    private int width, height, scroll, side, listHigh, sideHigh, ticks;
    private double lastX;

    private @Nullable List<Stored> stored;
    private @Nullable Key sought;
    private @Nullable List<Place> places;
    private @Nullable List<Machine> machines;
    private int[] spans = {1, 1, 1};
    private long dropped;
    private @Nullable String machine;
    private @Nullable List<Key> products;
    private int items, patterns, loops;
    private boolean ready;
    private @Nullable Theory theory;
    /** Over all of this while it is open. */
    private @Nullable TheoryGraph graph;
    private final Deque<Key> before = new ArrayDeque<>();
    private String said = "";
    private String lastPick = "";
    private long lastPickMs;

    private String of(String key, Object... with) {
        return window.words(Text.of("gui.twinstar." + key, with));
    }

    @Override
    public void opened(Window window) {
        this.window = window;
        GraphText.window(window);
        search = GraphPopup.field(48, "", t -> true, "");
        turn(leaf);
    }

    private void ask(String what, @Nullable Key of) {
        Data out = new Data().putString(NetworkDesk.ASKED, what);
        if (of != null)
            out.put(NetworkDesk.WHAT, window.write(of));
        window.tell(out);
    }

    private void turn(Leaf to) {
        leaf = to;
        scroll = side = 0;
        said = "";
        search.text("");
        ask(to == Leaf.FINDER ? NetworkDesk.STORED : to == Leaf.USAGE ? NetworkDesk.USAGE : NetworkDesk.THEORY, null);
    }

    @Override
    public void tick() {
        if (graph != null)
            graph.tick();
        if (++ticks % ASK_TICKS == 0 && leaf == Leaf.USAGE)
            ask(NetworkDesk.USAGE, null);
    }

    // ── what the desk says ──

    private @Nullable Key key(Data in, String name) {
        return in.contains(name) ? window.read(in.getData(name)) : null;
    }

    @Override
    public void told(Data in) {
        if (graph != null) {
            graph.told(in);
            return;
        }
        switch (in.getString(NetworkDesk.ASKED)) {
            case NetworkDesk.STORED -> {
                List<Stored> now = new ArrayList<>();
                for (Data each : in.getList(NetworkDesk.ALL)) {
                    Key what = key(each, NetworkDesk.WHAT);
                    if (what != null)
                        now.add(new Stored(what, each.getLong(NetworkDesk.AMOUNT)));
                }
                now.sort(Comparator.comparingDouble(s -> -(double) s.amount / Math.max(1, s.what.amountPerUnit())));
                stored = now;
            }
            case NetworkDesk.FIND -> {
                if (sought == null || !sought.equals(key(in, NetworkDesk.WHAT)))
                    return;
                places = new ArrayList<>();
                for (Data each : in.getList(NetworkDesk.ALL))
                    places.add(new Place(key(each, NetworkDesk.LOOK), new BigInteger(each.getString(NetworkDesk.AMOUNT)), each.getBoolean(NetworkDesk.ENDLESS), each.getBoolean(NetworkDesk.OUTSIDE),
                            each.getString(NetworkDesk.WORLD), each.getLong(NetworkDesk.POS)));
            }
            case NetworkDesk.USAGE -> usage(in.getData(NetworkDesk.ALL));
            case NetworkDesk.SHOW -> {
                Key what = key(in, NetworkDesk.WHAT);
                if (what == null)
                    return;
                turn(Leaf.THEORY);
                ask(NetworkDesk.THEORY, what);
            }
            case NetworkDesk.LIGHT -> said = of("usage.light." + in.getString(NetworkDesk.LIT));
            case NetworkDesk.THEORY -> {
                if (in.getBoolean(NetworkDesk.STATUS)) {
                    ready = in.getBoolean(NetworkDesk.KNOWN);
                    items = in.getInt(NetworkDesk.ITEMS);
                    patterns = in.getInt(NetworkDesk.PATTERNS);
                    loops = in.getInt(NetworkDesk.LOOPS);
                    products = new ArrayList<>();
                    for (Amount each : amounts(in, NetworkDesk.ALL))
                        products.add(each.what);
                    products.sort(Comparator.comparing(Key::displayName));
                } else
                    theory(in);
            }
            default -> {
            }
        }
    }

    private static long[] totals(Data in) {
        long[] out = new long[UsageList.WINDOWS.length];
        for (int i = 0; i < out.length; i++)
            out[i] = in.getLong(UsageList.TOTALS + i);
        return out;
    }

    private void usage(Data in) {
        spans = in.getIntArray(UsageList.SPANS);
        dropped = in.getLong(UsageList.DROPPED);
        List<Machine> now = new ArrayList<>();
        for (Data each : in.getList(UsageList.ALL)) {
            List<Row> rows = new ArrayList<>();
            for (Data row : each.getList(UsageList.ROWS)) {
                Key what = key(row, UsageList.WHAT);
                if (what != null)
                    rows.add(new Row(what, totals(row)));
            }
            now.add(new Machine(key(each, UsageList.LOOK), each.getString(UsageList.WORLD), each.getLong(UsageList.POS), each.getBoolean(UsageList.LOADED), each.getInt(UsageList.KINDS),
                    !each.contains(UsageList.BY), each.getLong(UsageList.BY), each.getString(UsageList.BY_NAME), rows, totals(each.getData(UsageList.OTHER))));
        }
        machines = now;
    }

    private List<Amount> amounts(Data in, String name) {
        List<Amount> out = new ArrayList<>();
        for (Data each : in.getList(name)) {
            Key what = key(each, NetworkDesk.WHAT);
            if (what != null)
                out.add(new Amount(what, each.getString(NetworkDesk.AMOUNT)));
        }
        return out;
    }

    private void theory(Data in) {
        Key what = key(in, NetworkDesk.WHAT);
        if (what == null)
            return;
        List<Route> routes = new ArrayList<>();
        for (Data each : in.getList(NetworkDesk.ROUTES))
            routes.add(new Route(each.getBoolean(NetworkDesk.BEST), each.getDouble(NetworkDesk.COST), key(each, NetworkDesk.MACHINE), amounts(each, NetworkDesk.IN), amounts(each, NetworkDesk.OUT)));
        List<Need> needs = new ArrayList<>();
        for (Data each : in.getList(NetworkDesk.NEEDS)) {
            Key raw = key(each, NetworkDesk.WHAT);
            if (raw != null)
                needs.add(new Need(raw, each.getDouble(NetworkDesk.COST)));
        }
        theory = new Theory(what, in.getBoolean(NetworkDesk.KNOWN), in.getInt(NetworkDesk.LEVEL), in.getDouble(NetworkDesk.COST), in.getBoolean(NetworkDesk.RAW), in.getBoolean(NetworkDesk.MINED),
                in.getBoolean(NetworkDesk.ENDLESS), routes, in.getInt(NetworkDesk.MORE), needs, amounts(in, NetworkDesk.LOOP), amounts(in, NetworkDesk.USERS));
        side = 0;
    }

    // ── numbers ──

    private static String brief(BigInteger amount, Key what) {
        return BigAmountFormat.shortForm(amount, Math.max(1, what.amountPerUnit()), what.unit());
    }

    private static String brief(long amount, Key what) {
        return brief(BigInteger.valueOf(amount), what);
    }

    private String rate(Row row) {
        return of("usage.per_min", brief(Math.max(0, Math.round(row.totals[0] * 1200.0 / Math.max(1, spans[0]))), row.what));
    }

    /** Out of its logarithm. */
    private static String power(double log) {
        if (log < 6)
            return String.format(Locale.ROOT, log < 1 ? "%.2f" : "%,.0f", Math.pow(10, log));
        return String.format(Locale.ROOT, "%.1fe%d", Math.pow(10, log - Math.floor(log)), (long) Math.floor(log));
    }

    private String at(String world, long pos) {
        Pos at = new Pos(pos);
        String name = world.startsWith("minecraft:") && window.hasWords("gui.twinstar.finder.dim." + world.substring(10)) ? of("finder.dim." + world.substring(10)) : world;
        return at.x() + ", " + at.y() + ", " + at.z() + "  " + name;
    }

    // ── drawing ──

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return GraphPopup.in(mx, my, x, y, w, h);
    }

    private int split() {
        return Math.max(150, Math.min(260, width * 2 / 5));
    }

    private void press(int x, int y, int w, int h, int top, Runnable does) {
        int from = Math.max(top, y);
        if (y + h > from)
            presses.add(new Spot(x, from, w, y + h - from, does));
    }

    /** @param on it is the chosen one: framed, not only coloured */
    private int button(Brush g, String text, int x, int y, boolean on, int mx, int my, Runnable does) {
        int w = window.width(text) + 12;
        GraphPaint.framed(g, x, y, w, 15, 3, on ? GraphPaint.CARD_MIDDLE : in(mx, my, x, y, w, 15) ? GraphPaint.CARD_HOT : GraphPaint.CARD, on ? GraphPaint.ACCENT : GraphPaint.LINE);
        g.text(text, x + 6, y + 4, on ? GraphPaint.TEXT : GraphPaint.DIM);
        presses.add(new Spot(x, y, w, 15, does));
        return x + w + 5;
    }

    private static void sign(Brush g, String[] rows, int x, int y, int color) {
        for (int r = 0; r < rows.length; r++)
            for (int c = 0; c < rows[r].length(); c++)
                if (rows[r].charAt(c) == '#')
                    GraphPaint.box(g, x + c, y + r, x + c + 1, y + r + 1, color);
    }

    private boolean row(Brush g, int x, int y, int w, int h, boolean on, int top, int mx, int my) {
        boolean hot = my >= top && in(mx, my, x, y, w, h);
        GraphPaint.framed(g, x, y, w, h, 3, on ? GraphPaint.CARD_MIDDLE : hot ? GraphPaint.CARD_HOT : GraphPaint.CARD, on ? GraphPaint.ACCENT : GraphPaint.LINE);
        return hot;
    }

    private static void bar(Brush g, int x, int top, int bottom, int offset, int all) {
        int seen = bottom - top;
        if (all > seen) {
            int size = Math.max(12, seen * seen / all);
            g.fill(x, top + (seen - size) * offset / (all - seen), 3, size, GraphPaint.LINE);
        }
    }

    @Override
    public void draw(Brush g, int mx, int my) {
        if (graph != null) {
            graph.draw(g, mx, my);
            return;
        }
        width = window.width();
        height = window.height();
        lastX = mx;
        presses.clear();
        g.fill(0, 0, width, height, GraphPaint.BACK);
        int sx = split(), top = HEAD + 24;
        g.fill(sx, HEAD, width - sx, height - HEAD, GraphPaint.PANEL);
        g.fill(sx, HEAD, 1, height - HEAD, GraphPaint.LINE);
        GraphPaint.framed(g, 6, HEAD + 5, sx - 13, 15, 3, GraphPaint.FIELD, typing ? GraphPaint.ACCENT : GraphPaint.LINE);
        if (search.text().isEmpty() && !typing)
            g.text(window.cut(of(leaf == Leaf.USAGE ? "usage.search" : leaf == Leaf.FINDER ? "finder.search" : "theory.search"), sx - 24), 11, HEAD + 9, GraphPaint.DIM);
        else
            search.draw(g, 11, HEAD + 9, sx - 24);
        presses.add(new Spot(6, HEAD + 5, sx - 13, 15, () -> typing(true)));
        g.clip(0, top, sx, height);
        listHigh = switch (leaf) {
            case FINDER -> items(g, sx, top, mx, my);
            case USAGE -> machines(g, sx, top, mx, my);
            case THEORY, ORDER -> products(g, sx, top, mx, my);
        };
        g.unclip();
        scroll = Math.max(0, Math.min(scroll, listHigh - (height - top)));
        bar(g, sx - 5, top, height, scroll, listHigh);
        int from = HEAD + 1;
        g.clip(sx + 1, from, width, height);
        sideHigh = switch (leaf) {
            case FINDER -> places(g, sx + 8, width - sx - 16, from, mx, my);
            case USAGE -> machine(g, sx + 8, width - sx - 16, from, mx, my);
            case ORDER -> words(g, of("order.pick"), sx + 8, from + 8, width - sx - 16, GraphPaint.TEXT) - from;
            case THEORY -> theory(g, sx + 8, width - sx - 16, from, mx, my);
        };
        g.unclip();
        side = Math.max(0, Math.min(side, sideHigh - (height - from)));
        bar(g, width - 4, from, height, side, sideHigh);
        g.fill(0, 0, width, HEAD, GraphPaint.PANEL);
        g.fill(0, HEAD - 1, width, 1, GraphPaint.LINE);
        int x = button(g, "< " + of("requests.back"), 6, 5, false, mx, my, () -> ask(NetworkDesk.BACK, null)) + 6;
        for (Leaf each : Leaf.values())
            x = button(g, of(each == Leaf.ORDER ? "network.order" : each.id + ".title"), x, 5, leaf == each, mx, my, () -> turn(each));
        x = button(g, of("requests.title"), x, 5, false, mx, my, () -> ask(NetworkDesk.REQUESTS, null));
        if (!said.isEmpty())
            g.text(window.cut(said, width - x - 12), x + 6, 9, GraphPaint.ORANGE);
    }

    private boolean isFound(@Nullable Key what) {
        String wanted = search.text().trim().toLowerCase(Locale.ROOT);
        return wanted.isEmpty() || what != null && (what.displayName().toLowerCase(Locale.ROOT).contains(wanted) || what.id().contains(wanted));
    }

    private int words(Brush g, String text, int x, int y, int w, int color) {
        for (String each : split(text, w)) {
            g.text(each, x, y, color);
            y += 11;
        }
        return y;
    }

    /** Chinese breaks anywhere, other languages between words. */
    private List<String> split(String text, int w) {
        List<String> out = new ArrayList<>();
        while (window.width(text) > w) {
            int end = 1;
            while (end < text.length() && window.width(text.substring(0, end + 1)) <= w)
                end++;
            int space = text.lastIndexOf(' ', end);
            if (space > 0 && end < text.length() && text.charAt(end) < 0x2E80)
                end = space;
            out.add(text.substring(0, end).trim());
            text = text.substring(end).trim();
        }
        out.add(text);
        return out;
    }

    // ── where it is ──

    private int items(Brush g, int sx, int top, int mx, int my) {
        if (stored == null) {
            g.text(of("theory.loading"), 10, top + 8, GraphPaint.DIM);
            return 0;
        }
        int y = top - scroll, n = 0;
        for (Stored each : stored) {
            if (!isFound(each.what))
                continue;
            n++;
            if (y + ROW > top && y < height) {
                row(g, 6, y, sx - 16, ROW - 3, each.what.equals(sought), top, mx, my);
                g.key(each.what, 8, y, 16);
                String amount = brief(each.amount, each.what);
                g.text(amount, sx - 14 - window.width(amount), y + 5, GraphPaint.DIM);
                g.text(window.cut(each.what.displayName(), sx - 46 - window.width(amount)), 28, y + 5, GraphPaint.TEXT);
                press(6, y, sx - 16, ROW - 3, top, () -> seek(each.what));
            }
            y += ROW;
        }
        if (n == 0)
            words(g, of("finder.no_items"), 10, top + 8, sx - 24, GraphPaint.DIM);
        return n * ROW;
    }

    private void seek(Key what) {
        sought = what;
        places = null;
        side = 0;
        said = "";
        ask(NetworkDesk.FIND, what);
    }

    private int places(Brush g, int x, int w, int top, int mx, int my) {
        int y = top + 8 - side, from = y;
        if (sought == null) {
            y = words(g, of("finder.empty.title"), x, y, w, GraphPaint.TEXT) + 2;
            words(g, of("finder.pick"), x, y, w, GraphPaint.DIM);
            return 0;
        }
        g.key(sought, x, y, 16);
        g.text(window.cut(sought.displayName(), w - 22), x + 22, y + 4, GraphPaint.TEXT);
        y += 22;
        if (places == null)
            return words(g, of("finder.waiting"), x, y, w, GraphPaint.DIM) - from;
        if (places.isEmpty())
            return words(g, of("finder.none"), x, y, w, GraphPaint.DIM) - from;
        BigInteger sum = BigInteger.ZERO;
        boolean endless = false;
        for (Place each : places) {
            sum = each.endless ? sum : sum.add(each.amount);
            endless |= each.endless;
        }
        y = words(g, of("finder.summary", places.size(), endless ? of("finder.endless") : brief(sum, sought)), x, y, w, GraphPaint.DIM) + 1;
        y = words(g, of("finder.light.tip"), x, y, w, GraphPaint.DIM) + 4;
        for (Place each : places) {
            if (y + TALL > top && y < height) {
                row(g, x, y, w, TALL - 4, false, top, mx, my);
                if (each.look != null)
                    g.key(each.look, x + 3, y + 5, 16);
                String amount = each.endless ? of("finder.endless") : brief(each.amount, sought);
                g.text(amount, x + w - 6 - window.width(amount), y + 4, GraphPaint.TEXT);
                g.text(window.cut(each.look == null ? of("finder.type." + (each.outside ? "external" : "disk")) : each.look.displayName(), w - 36 - window.width(amount)), x + 24, y + 4, GraphPaint.TEXT);
                sign(g, each.outside ? OUTSIDE : DISK, x + 24, y + 15, GREY);
                g.text(window.cut(of("finder.type." + (each.outside ? "external" : "disk")) + "  " + at(each.world, each.pos), w - 40), x + 35, y + 15, GraphPaint.DIM);
                press(x, y, w, TALL - 4, top, () -> twice(each.world, each.pos));
            }
            y += TALL;
        }
        return y - from;
    }

    /** The second click soon after the first points it out in the world. */
    private void twice(String world, long pos) {
        long now = System.currentTimeMillis();
        String id = world + pos;
        if (id.equals(lastPick) && now - lastPickMs < TWICE_MS && !world.isEmpty())
            window.tell(new Data().putString(NetworkDesk.ASKED, NetworkDesk.LIGHT).putString(NetworkDesk.WORLD, world).putLong(NetworkDesk.POS, pos));
        lastPick = id;
        lastPickMs = now;
    }

    // ── what is used up ──

    private double sum(Machine of) {
        double out = 0;
        for (Row row : of.rows)
            out += (double) row.totals[span] / Math.max(1, row.what.amountPerUnit());
        return out;
    }

    private String name(Machine of) {
        return of.look == null ? of("usage.unknown_machine") : of.look.displayName();
    }

    private int machines(Brush g, int sx, int top, int mx, int my) {
        int y = top - scroll, from = y, x = 6;
        for (int i = 0; i < UsageList.WINDOWS.length; i++) {
            int chosen = i;
            x = button(g, of("usage.window." + i), x, y, span == i, mx, my, () -> span = chosen);
        }
        y += 20;
        if (machines == null)
            return words(g, of("usage.loading"), 10, y, sx - 24, GraphPaint.DIM) - from;
        List<Machine> shown = new ArrayList<>();
        int idle = 0;
        for (Machine each : machines) {
            boolean found = isFound(each.look) || each.rows.stream().anyMatch(r -> isFound(r.what));
            boolean rests = sum(each) <= 0;
            idle += rests ? 1 : 0;
            if (found && (showIdle || !rests))
                shown.add(each);
        }
        button(g, of(showIdle ? "usage.idle_hide" : "usage.idle_show", idle), 6, y, false, mx, my, () -> showIdle = !showIdle);
        y += 21;
        // machines, then those that send on, then those that only bring in
        shown.sort(Comparator.comparingInt((Machine m) -> m.isImporter() ? 2 : m.isSender ? 1 : 0).thenComparingDouble(m -> -sum(m)));
        if (shown.isEmpty())
            return words(g, of(machines.isEmpty() ? "usage.empty" : !search.text().isEmpty() ? "usage.nomatch" : "usage.all_idle"), 10, y, sx - 24, GraphPaint.DIM) - from;
        for (Machine each : shown) {
            if (y + TALL > top && y < height) {
                row(g, 6, y, sx - 16, TALL - 4, each.id().equals(machine), top, mx, my);
                if (each.look != null)
                    g.key(each.look, 9, y + 5, 16);
                sign(g, each.isImporter() ? INTO : each.isSender ? OUT : USES, sx - 21, y + 4, GREY);
                g.text(window.cut(name(each), sx - 56), 30, y + 4, GraphPaint.TEXT);
                int at = 30;
                for (Row row : each.rows) {
                    String text = brief(row.totals[span], row.what);
                    if (row.totals[span] <= 0 || at + 14 + window.width(text) > sx - 14)
                        continue;
                    g.key(row.what, at, y + 14, 10);
                    g.text(text, at + 12, y + 15, GraphPaint.DIM);
                    at += 18 + window.width(text);
                }
                press(6, y, sx - 16, TALL - 4, top, () -> {
                    machine = each.id();
                    side = 0;
                    twice(each.world, each.pos);
                });
            }
            y += TALL;
        }
        return y - from;
    }

    private String kinds(Machine of) {
        List<String> out = new ArrayList<>();
        int[] bits = {Usage.HUB, Usage.STOCK, Transfers.PROVIDER, Transfers.EXPORT_BUS, Transfers.INTERFACE, Transfers.OTHER, Transfers.IMPORT_BUS};
        String[] names = {"hub", "stock", "provider", "export", "interface", "other", "import"};
        for (int i = 0; i < bits.length; i++)
            if ((of.kinds & bits[i]) != 0)
                out.add(of("usage.kind." + names[i]));
        return String.join("・", out);
    }

    private int machine(Brush g, int x, int w, int top, int mx, int my) {
        int y = top + 8 - side, from = y;
        Machine chosen = null;
        if (machines != null)
            for (Machine each : machines)
                if (each.id().equals(machine))
                    chosen = each;
        if (chosen == null) {
            y = words(g, of("usage.pick"), x, y, w, GraphPaint.DIM) + 6;
            if (dropped > 0)
                y = words(g, of("usage.dropped", dropped), x, y, w, GraphPaint.ORANGE);
            return y - from;
        }
        if (chosen.look != null)
            g.key(chosen.look, x, y, 16);
        g.text(window.cut(name(chosen), w - 22), x + 22, y + 4, GraphPaint.TEXT);
        y = words(g, at(chosen.world, chosen.pos), x, y + 22, w, GraphPaint.DIM);
        if (!chosen.isSender) {
            Pos by = new Pos(chosen.by);
            y = words(g, of("usage.via", chosen.byName.isEmpty() ? of("usage.interface_default") : chosen.byName, by.x() + ", " + by.y() + ", " + by.z()), x, y, w, GraphPaint.DIM);
        }
        if (chosen.kinds != 0)
            y = words(g, kinds(chosen), x, y, w, GraphPaint.DIM);
        if (!chosen.loaded)
            y = words(g, of("usage.unloaded"), x, y, w, GraphPaint.ORANGE);
        y = words(g, of("finder.light.tip"), x, y, w, GraphPaint.DIM) + 6;
        if (chosen.rows.isEmpty())
            return words(g, of("usage.none_used"), x, y, w, GraphPaint.DIM) - from;
        int third = Math.max(36, (w - 90) / 3), first = x + w - 3 * third;
        for (int i = 0; i < 3; i++)
            right(g, of("usage.window." + i), first + (i + 1) * third, y, i == span ? GraphPaint.TEXT : GraphPaint.DIM);
        y += 13;
        for (Row row : chosen.rows) {
            row(g, x, y, w, ROW - 3, false, top, mx, my);
            g.key(row.what, x + 2, y, 16);
            g.text(window.cut(row.what.displayName(), first - x - 24), x + 22, y + 5, GraphPaint.TEXT);
            for (int i = 0; i < 3; i++)
                right(g, brief(row.totals[i], row.what), first + (i + 1) * third - 4, y + 5, i == span ? GraphPaint.TEXT : GraphPaint.DIM);
            y += ROW;
        }
        if (chosen.other[2] > 0)
            y = words(g, of("usage.other") + "  " + chosen.other[span], x, y + 2, w, GraphPaint.DIM);
        return y - from;
    }

    private void right(Brush g, String text, int right, int y, int color) {
        g.text(text, right - window.width(text), y, color);
    }

    // ── what the engine thinks of it ──

    private int products(Brush g, int sx, int top, int mx, int my) {
        if (products == null) {
            g.text(of("theory.loading"), 10, top + 8, GraphPaint.DIM);
            return 0;
        }
        int y = top - scroll, n = 0;
        for (Key each : products) {
            if (!isFound(each))
                continue;
            n++;
            if (y + ROW > top && y < height) {
                row(g, 6, y, sx - 16, ROW - 3, leaf == Leaf.THEORY && theory != null && each.equals(theory.what), top, mx, my);
                g.key(each, 8, y, 16);
                g.text(window.cut(each.displayName(), sx - 46), 28, y + 5, GraphPaint.TEXT);
                press(6, y, sx - 16, ROW - 3, top, () -> {
                    if (leaf == Leaf.ORDER)
                        ask(NetworkDesk.ORDER, each);
                    else
                        look(each);
                });
            }
            y += ROW;
        }
        if (n == 0)
            words(g, of(ready ? "theory.none.0" : "theory.status.none"), 10, top + 8, sx - 24, GraphPaint.DIM);
        return n * ROW;
    }

    private void look(Key what) {
        if (theory != null && !theory.what.equals(what))
            before.push(theory.what);
        ask(NetworkDesk.THEORY, what);
    }

    /** Things side by side, in as many rows as they need; each can be looked at. */
    private int things(Brush g, List<Amount> all, int x, int y, int w, int top, int mx, int my) {
        int at = x;
        for (Amount each : all) {
            String text = each.amount.isEmpty() ? "" : brief(new BigInteger(each.amount), each.what);
            int wide = 18 + (text.isEmpty() ? 0 : window.width(text) + 4);
            if (at > x && at + wide > x + w) {
                at = x;
                y += 19;
            }
            if (my >= top && in(mx, my, at, y, wide, 17))
                g.fill(at - 1, y - 1, wide, 18, GraphPaint.CARD_HOT);
            g.key(each.what, at, y, 16);
            g.text(text, at + 18, y + 5, GraphPaint.DIM);
            press(at, y, wide, 17, top, () -> look(each.what));
            at += wide + 4;
        }
        return y + 20;
    }

    /** Opens the graph, with one item's part of it or for the player to search. */
    private void whole(Brush g, int x, int y, @Nullable Key start, int top, int mx, int my) {
        if (y >= top)
            button(g, of("theory.whole"), x, y, false, mx, my, () -> {
                typing(false);
                graph = new TheoryGraph(window, start, () -> graph = null);
            });
    }

    private int theory(Brush g, int x, int w, int top, int mx, int my) {
        int y = top + 8 - side, from = y;
        if (theory == null) {
            y = words(g, of("theory.pick"), x, y, w, GraphPaint.TEXT) + 4;
            if (ready)
                y = words(g, of("theory.filter.0", items) + "　" + of("theory.filter.1", patterns) + "　" + of("theory.filter.2", loops), x, y, w, GraphPaint.DIM) + 4;
            y = words(g, of("theory.prediction"), x, y, w, GraphPaint.DIM) + 6;
            whole(g, x, y, null, top, mx, my);
            return y + 20 - from;
        }
        Theory t = theory;
        int left = x;
        if (!before.isEmpty())
            left = button(g, "<", x, y, false, mx, my, () -> ask(NetworkDesk.THEORY, before.pop()));
        g.key(t.what, left, y, 16);
        int whole = window.width(of("theory.whole")) + 12;
        g.text(window.cut(t.what.displayName(), x + w - left - 28 - whole), left + 22, y + 4, GraphPaint.TEXT);
        whole(g, x + w - whole, y, t.what, top, mx, my);
        y += 22;
        if (!t.known)
            return words(g, of("theory.unknown"), x, y, w, GraphPaint.DIM) - from;
        y = words(g, of("theory.level", t.level) + (t.raw ? "　" + of("theory.raw") : "") + (t.endless ? "　" + of("finder.endless") : ""), x, y, w, GraphPaint.DIM);
        y = words(g, t.mined ? of("theory.mined") : Double.isInfinite(t.cost) ? of("theory.cannot") : of("theory.cost", power(t.cost)), x, y, w, GraphPaint.DIM);
        if (!t.loop.isEmpty()) {
            y = words(g, of("theory.loop_members"), x, y + 5, w, GraphPaint.TEXT) + 2;
            y = things(g, t.loop, x, y, w, top, mx, my);
        }
        if (!t.needs.isEmpty()) {
            y = words(g, of("theory.bom"), x, y + 5, w, GraphPaint.TEXT) + 2;
            int half = (w - 6) / 2;
            for (int i = 0; i < t.needs.size(); i++) {
                Need need = t.needs.get(i);
                int nx = x + i % 2 * (half + 6), ny = y + i / 2 * 19;
                String amount = power(need.log - Math.log10(Math.max(1, need.what.amountPerUnit())) + Math.log10(Math.max(1, t.what.amountPerUnit())));
                g.key(need.what, nx, ny, 16);
                g.text(window.cut(amount + "  " + need.what.displayName(), half - 20), nx + 19, ny + 5, GraphPaint.DIM);
                press(nx, ny, half, 17, top, () -> look(need.what));
            }
            y += (t.needs.size() + 1) / 2 * 19;
        }
        if (!t.routes.isEmpty())
            y = words(g, of("theory.routes", t.routes.size() + t.more), x, y + 5, w, GraphPaint.TEXT) + 2;
        double best = Double.POSITIVE_INFINITY;
        for (Route each : t.routes)
            if (each.best)
                best = each.cost;
        for (Route each : t.routes) {
            int start = y;
            String word = each.best ? of("theory.best") : Double.isInfinite(each.cost) ? of("theory.route_cannot") : Double.isInfinite(best) ? "" : of("theory.ratio", power(each.cost - best) + "×");
            // a bar at its side marks the one the engine takes
            int inner = x + 8, wide = w - 12;
            y += 4;
            if (each.machine != null) {
                g.key(each.machine, inner, y, 12);
                g.text(window.cut(each.machine.displayName(), wide - 20 - window.width(word)), inner + 15, y + 3, GraphPaint.DIM);
            }
            right(g, word, inner + wide, y + 3, each.best ? GraphPaint.ACCENT : GraphPaint.DIM);
            y = things(g, each.in, inner, y + 15, wide, top, mx, my) - 2;
            g.text("↓", inner + 4, y, GraphPaint.DIM);
            y = things(g, each.out, inner, y + 10, wide, top, mx, my) + 2;
            g.fill(x, start, each.best ? 3 : 1, y - start - 3, each.best ? GraphPaint.ACCENT : GraphPaint.LINE);
        }
        if (t.more > 0)
            y = words(g, of("theory.more_routes", t.more), x, y + 2, w, GraphPaint.DIM);
        if (!t.users.isEmpty()) {
            y = words(g, of("theory.used_for"), x, y + 5, w, GraphPaint.TEXT) + 2;
            y = things(g, t.users, x, y, w, top, mx, my);
        }
        return words(g, of("theory.prediction"), x, y + 5, w, GraphPaint.DIM) + 6 - from;
    }

    // ── the mouse and the keys ──

    private void typing(boolean on) {
        typing = on;
        search.focus(on);
        window.typing(on);
    }

    @Override
    public void dragged(double x, double y, double dx, double dy) {
        if (graph != null)
            graph.dragged(dx, dy);
    }

    @Override
    public void released(double x, double y) {
        if (graph != null)
            graph.released(x, y);
    }

    @Override
    public void pressed(double x, double y, int button) {
        if (graph != null) {
            graph.pressed(x, y, button);
            return;
        }
        boolean was = typing;
        // what was drawn last lies on top
        for (int i = presses.size() - 1; i >= 0; i--) {
            Spot p = presses.get(i);
            if (in(x, y, p.x, p.y, p.w, p.h)) {
                if (was)
                    typing(false);
                p.does.run();
                return;
            }
        }
        if (was)
            typing(false);
    }

    @Override
    public void wheel(double x, double y, double up) {
        if (graph != null) {
            graph.wheel(x, y, up);
            return;
        }
        int by = (int) Math.round(-up * 24);
        if (lastX < split())
            scroll = Math.max(0, scroll + by);
        else
            side = Math.max(0, side + by);
    }

    @Override
    public void pressed(Page.Press key) {
        if (graph != null) {
            graph.pressed(key);
            return;
        }
        if (typing) {
            search.pressed(key);
            scroll = 0;
        }
    }

    @Override
    public void typed(String text) {
        if (graph != null) {
            graph.typed(text);
            return;
        }
        if (typing) {
            search.typed(text);
            scroll = 0;
        }
    }

    @Override
    public boolean escaped() {
        if (graph != null) {
            if (!graph.escaped())
                graph = null;
            return true;
        }
        if (typing) {
            typing(false);
            return true;
        }
        ask(NetworkDesk.BACK, null);
        return true;
    }
}
