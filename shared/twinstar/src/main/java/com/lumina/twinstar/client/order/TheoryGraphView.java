package com.lumina.twinstar.client.order;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Field;
import com.lumina.bridge.screen.Page;
import com.lumina.corelib.util.BigAmountFormat;
import com.lumina.twinstar.client.beside.PerfContent;
import com.lumina.twinstar.client.beside.PerfPanel;
import com.lumina.twinstar.order.PlanGraph;
import com.lumina.twinstar.order.PlanGraphBuilder;
import com.lumina.twinstar.theory.TheoryMap;
import com.lumina.twinstar.theory.TheoryStatus;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The theory viewer: the engine's whole theory layer at once, live. Every item and every pattern;
 * parts not joined to each other side by side; the engine's recommended route of each item drawn
 * with thick lines and a bright double frame, the other routes with how many times its cost they
 * are. A search shows only the found item's part (it and everything that goes into it, down to raw
 * materials). The bar's counts show one kind only: the items alone, what the patterns use and make,
 * or the loops with everything that goes into them. "All" goes back. The side panel tells the clicked item's level, cost, routes in the
 * engine's order, raw materials and loop. It is a prediction: a real order also looks at stock,
 * marks and missing machines.
 */
final class TheoryGraphView extends GraphView {
    private static final int PANEL_W = 172, SEARCH_W = 160, RESULT_H = 18, RESULTS = 10, ALL_W = 36, SEARCH_X = 6, SEARCH_Y = BAR_H + 6, SEARCH_H = 12;
    private static final int SCROLL_W = 4;
    /** the bar's filters, in button order; NONE shows everything */
    private static final int NONE = -1, ITEMS = 0, PATTERNS = 1, LOOPS = 2;
    private static final int BUTTON = 0xFF1E1C2C, BUTTON_LINE = 0xFF4E4474, BUTTON_HOT = 0xFFA082F0;

    private final Field search;
    private final TheoryData data;
    /** Java memory and speed of the theory layer (bottom left; folded at first, a click on its header opens it) */
    private static final PerfPanel PERF_PANEL = new PerfPanel(false, "theory");
    private final PerfPanel perfPanel = PERF_PANEL;
    /** stands for the game's own recipes */
    private final @Nullable Key table;
    private @Nullable TheoryMap shownMap;
    /** only this item's part; null = everything */
    private @Nullable Key focus;
    private @Nullable Key shownFocus;
    private int filter = NONE, shownFilter = NONE;
    /** the whole map was asked for (the All button): opening shows nothing until the player searches or asks for everything */
    private boolean everything, shownEverything;
    private @Nullable Key selected;

    // the graph shown: graph index → map index
    private int[] itemOf = new int[0], recipeOf = new int[0];
    /** per map item: the patterns making it */
    private int[][] producers = new int[0][];
    /** per map item: the patterns using it */
    private int[][] consumers = new int[0][];

    private List<Integer> results = List.of();
    private String resultsFor = "";
    /** the first result row shown; the scrollbar drag: where the thumb was and how far it was dragged */
    private int resultScroll, dragFrom;
    private double dragDistance;
    private boolean draggingBar;
    private int panelScroll, panelHeight;
    /** the side panel's "only its part" button, where it was drawn */
    private int partX, partY, partW;
    /**
     * In a part (one item and what goes into it) an item's recipes are shown only for the item itself and for the items
     * opened by the button under them: otherwise the whole tree below it is drawn at once, a lump.
     */
    private final Set<Key> opened = new HashSet<>();
    /** items whose uses are shown too: what they go into, up from them (also folded until asked for) */
    private final Set<Key> openedUp = new HashSet<>();
    /** which items of the map are roots of the graph shown: they show their recipes without being opened */
    private boolean[] rootOf = new boolean[0];

    TheoryGraphView(Kit kit, TheoryData data, @Nullable Key start, Runnable back) {
        super(kit, back);
        this.data = data;
        table = kit.window.named("minecraft:crafting_table");
        search = new Field(kit.window, 64, kit.say("theory.search"), t -> true);
        focus = start;
        selected = start;
    }

    public void tick() {
        TheoryMap map = data.map();
        if (map != shownMap || focus != shownFocus || filter != shownFilter || everything != shownEverything)
            rebuild(map);
        String text = search.text().trim().toLowerCase(Locale.ROOT);
        if (!text.equals(resultsFor) || map != shownMap) {
            if (!text.equals(resultsFor))
                resultScroll = 0;
            resultsFor = text;
            List<Integer> found = new ArrayList<>();
            if (map != null && !text.isEmpty())
                for (int i = 0; i < map.items().size(); i++) {
                    Key k = map.items().get(i).key();
                    if (nameMatches(k.displayName(), text)
                            || k.id().contains(text))
                        found.add(i);
                }
            results = found;
            scrollResults(resultScroll);
        }
    }

    /** JECharacters' pinyin matcher when that mod is installed (looked up once); null otherwise. */
    private static final java.lang.invoke.MethodHandle PINYIN = findPinyin();

    private static @Nullable java.lang.invoke.MethodHandle findPinyin() {
        try {
            var type = java.lang.invoke.MethodType.methodType(boolean.class, String.class, CharSequence.class);
            return java.lang.invoke.MethodHandles.publicLookup()
                    .findStatic(Class.forName("me.towdium.jecharacters.utils.Match"), "contains", type);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Plain text match, plus pinyin (full, initials) through JECharacters when present. */
    private static boolean nameMatches(String name, String text) {
        if (name.toLowerCase(Locale.ROOT).contains(text))
            return true;
        if (PINYIN == null)
            return false;
        try {
            return (boolean) PINYIN.invokeExact(name, (CharSequence) text);
        } catch (Throwable t) {
            return false;
        }
    }

    private void showPart(@Nullable Key key) {
        focus = key;
        filter = NONE;
        opened.clear();
        openedUp.clear();
        if (key != null) {
            selected = key;
            everything = false;
        }
        panelScroll = 0;
        tick();
    }

    // ── the graph from the map ──

    private void rebuild(@Nullable TheoryMap map) {
        // a newer version of the same view
        boolean sameGraph = shownMap != null && focus == shownFocus && filter == shownFilter && everything == shownEverything;
        shownMap = map;
        shownFocus = focus;
        shownFilter = filter;
        shownEverything = everything;
        if (map == null || isBlank()) {
            setGraph(null, false);
            return;
        }
        int n = map.items().size(), m = map.patterns().size();
        int[] count = new int[n];
        for (TheoryMap.Recipe p : map.patterns())
            for (TheoryMap.Out o : p.outputs())
                count[o.item()]++;
        producers = new int[n][];
        for (int i = 0; i < n; i++)
            producers[i] = new int[count[i]];
        Arrays.fill(count, 0);
        for (int p = 0; p < m; p++)
            for (TheoryMap.Out o : map.patterns().get(p).outputs())
                producers[o.item()][count[o.item()]++] = p;
        Arrays.fill(count, 0);
        for (TheoryMap.Recipe p : map.patterns())
            for (TheoryMap.In in : p.inputs())
                count[in.item()]++;
        consumers = new int[n][];
        for (int i = 0; i < n; i++)
            consumers[i] = new int[count[i]];
        Arrays.fill(count, 0);
        for (int p = 0; p < m; p++)
            for (TheoryMap.In in : map.patterns().get(p).inputs())
                consumers[in.item()][count[in.item()]++] = p;

        // which items and patterns: all, one kind, or the found item (or the loops) and everything that goes into it
        int[] itemAt = new int[n];
        Arrays.fill(itemAt, -1);
        List<Integer> items = new ArrayList<>(), patterns = new ArrayList<>();
        int start = focus == null ? -1 : indexOf(map, focus);
        if (focus != null && start < 0) {
            setGraph(null, false);
            return;
        }
        // the roots: what is shown with its recipes at once. The found item; the items in loops; else the end products (made by
        // some pattern, used by none). Everything below them is folded: an item's recipes show when the button under it is pressed.
        boolean[] root = new boolean[n];
        if (start >= 0) {
            root[start] = true;
        } else if (filter == LOOPS) {
            for (int i = 0; i < n; i++)
                root[i] = map.items().get(i).loop() >= 0 || map.items().get(i).is(TheoryMap.MINED);
        } else {
            boolean[] consumed = new boolean[n];
            for (TheoryMap.Recipe p : map.patterns())
                p.inputs().forEach(in -> consumed[in.item()] = true);
            boolean any = false;
            for (int i = 0; i < n; i++)
                any |= root[i] = producers[i].length > 0 && !consumed[i];
            if (!any)
                for (int i = 0; i < n; i++)
                    root[i] = producers[i].length > 0;
        }
        rootOf = root;
        boolean[] patternIn = new boolean[m];
        Deque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < n; i++)
            if (root[i]) {
                itemAt[i] = items.size();
                items.add(i);
                queue.add(i);
            }
        while (!queue.isEmpty()) {
            int x = queue.poll();
            if (openedUp.contains(map.items().get(x).key()))
                for (int p : consumers[x]) {
                    // what it goes into: those patterns, with all they take and make
                    if (patternIn[p])
                        continue;
                    patternIn[p] = true;
                    patterns.add(p);
                    for (TheoryMap.In in : map.patterns().get(p).inputs())
                        if (itemAt[in.item()] < 0) {
                            itemAt[in.item()] = items.size();
                            items.add(in.item());
                            queue.add(in.item());
                        }
                    for (TheoryMap.Out out : map.patterns().get(p).outputs())
                        if (itemAt[out.item()] < 0) {
                            itemAt[out.item()] = items.size();
                            items.add(out.item());
                            queue.add(out.item());
                        }
                }
            if (!root[x] && !opened.contains(map.items().get(x).key()))
                continue;       // its recipes are folded
            for (int p : producers[x]) {
                if (patternIn[p])
                    continue;
                patternIn[p] = true;
                patterns.add(p);
                for (TheoryMap.In in : map.patterns().get(p).inputs())
                    if (itemAt[in.item()] < 0) {
                        itemAt[in.item()] = items.size();
                        items.add(in.item());
                        queue.add(in.item());
                    }
            }
        }
        if (start < 0 && filter == ITEMS)
            patterns.clear();       // the items alone
        if (items.isEmpty()) {
            setGraph(null, false);
            return;
        }
        itemOf = items.stream().mapToInt(Integer::intValue).toArray();
        recipeOf = patterns.stream().mapToInt(Integer::intValue).toArray();

        List<List<PlanGraph.Flow>> ins = new ArrayList<>(), outs = new ArrayList<>();
        List<List<Integer>> materials = new ArrayList<>();
        for (int i = 0; i < itemOf.length; i++)
            materials.add(new ArrayList<>());
        for (int p : recipeOf) {
            TheoryMap.Recipe pat = map.patterns().get(p);
            List<PlanGraph.Flow> in = new ArrayList<>(), out = new ArrayList<>();
            for (TheoryMap.In f : pat.inputs())
                if (itemAt[f.item()] >= 0)
                    in.add(new PlanGraph.Flow(itemAt[f.item()], f.amount(), f.kind()));
            for (TheoryMap.Out f : pat.outputs())
                if (itemAt[f.item()] >= 0)
                    out.add(new PlanGraph.Flow(itemAt[f.item()], f.amount(), f.byproduct() ? 1 : 0));
            ins.add(in);
            outs.add(out);
            for (PlanGraph.Flow o : out)
                for (PlanGraph.Flow f : in)
                    materials.get(o.item()).add(f.item());
        }
        int[] loopOf = PlanGraphBuilder.loops(materials);
        int loopCount = Arrays.stream(loopOf).max().orElse(-1) + 1;

        List<PlanGraph.Item> gItems = new ArrayList<>(itemOf.length);
        for (int i = 0; i < itemOf.length; i++) {
            TheoryMap.Item it = map.items().get(itemOf[i]);
            gItems.add(new PlanGraph.Item(it.key(), "", "", "", it.is(TheoryMap.INFINITE), "", "", loopOf[i]));
        }
        List<PlanGraph.Recipe> gRecipes = new ArrayList<>(recipeOf.length);
        for (int r = 0; r < recipeOf.length; r++) {
            int loop = -1;
            for (PlanGraph.Flow o : outs.get(r))
                for (PlanGraph.Flow f : ins.get(r))
                    if (loop < 0 && loopOf[o.item()] >= 0 && loopOf[o.item()] == loopOf[f.item()])
                        loop = loopOf[o.item()];
            gRecipes.add(new PlanGraph.Recipe("", map.patterns().get(recipeOf[r]).machine(), false, loop, ins.get(r), outs.get(r)));
        }
        List<PlanGraph.Loop> loops = new ArrayList<>(loopCount);
        for (int l = 0; l < loopCount; l++)
            loops.add(new PlanGraph.Loop(List.of()));
        setGraph(new PlanGraph(gItems, gRecipes, loops, false), sameGraph);
    }

    private static int indexOf(TheoryMap map, Key key) {
        for (int i = 0; i < map.items().size(); i++)
            if (map.items().get(i).key().equals(key))
                return i;
        return -1;
    }

    private TheoryMap.Item mapItem(int item) {
        return shownMap.items().get(itemOf[item]);
    }

    private TheoryMap.Recipe pattern(int recipe) {
        return shownMap.patterns().get(recipeOf[recipe]);
    }

    /** The output a recipe is shown for: one it is the engine's route of, else its first main output. */
    private TheoryMap.@Nullable Out mainOut(int recipe) {
        TheoryMap.Out first = null;
        for (TheoryMap.Out o : pattern(recipe).outputs()) {
            if (o.byproduct())
                continue;
            if (shownMap.items().get(o.item()).best() == recipeOf[recipe])
                return o;
            if (first == null)
                first = o;
        }
        return first;
    }

    private boolean isBest(int recipe) {
        for (TheoryMap.Out o : pattern(recipe).outputs())
            if (shownMap.items().get(o.item()).best() == recipeOf[recipe])
                return true;
        return false;
    }

    // ── boxes ──

    @Override
    protected boolean oneTarget() {
        return focus != null;
    }

    @Override
    protected String title() {
        String title = "\u00a7l" + kit.say("theory.title") + "\u00a7r";
        if (focus != null)
            title += "  " + focus.displayName();
        else if (filter != NONE)
            title += "  " + kit.say("theory.only." + filter);
        return title;
    }

    /** Nothing asked for yet: no item searched, no filter, not the whole map. */
    private boolean isBlank() {
        return focus == null && filter == NONE && !everything;
    }

    @Override
    protected String emptyText() {
        if (shownMap != null && isBlank())
            return kit.say("theory.blank");
        if (shownMap != null && focus != null)
            return kit.say("theory.unknown");
        if (shownMap != null && filter != NONE)
            return kit.say("theory.none." + filter);
        if (data.status().version() < 0)
            return kit.say("theory.status.none");
        return data.partsTotal() > 0
                ? kit.say("theory.loading_parts", data.partsIn(), data.partsTotal())
                : kit.say("theory.loading");
    }

    @Override
    protected @Nullable String barStatus() {
        TheoryStatus s = data.status();
        if (s.version() < 0)
            return kit.say("theory.status.none");
        if (s.upToDate())
            return kit.say("theory.status.synced");
        return kit.say("theory.status.busy", s.upToDate() ? 0 : 1, s.queued());
    }

    @Override
    protected List<String> barFilters() {
        TheoryStatus s = data.status();
        if (s.version() < 0 || !s.upToDate())
            return filter == NONE ? List.of() : filterNames(s);     // while updating, keep the way back
        return filterNames(s);
    }

    private List<String> filterNames(TheoryStatus s) {
        return List.of(kit.say("theory.filter.0", s.items()),
                kit.say("theory.filter.1", s.patterns()),
                kit.say("theory.filter.2", s.loops()));
    }

    @Override
    protected boolean barFilterOn(int i) {
        return filter == i;
    }

    /** One kind only; the same button again goes back to everything. */
    @Override
    protected void barFilterClicked(int i) {
        filter = filter == i ? NONE : i;
        everything = true;      // the filters narrow the whole map; the same button again goes back to all of it
        opened.clear();
        openedUp.clear();
        focus = null;
        tick();
    }

    @Override
    protected int barStatusColor() {
        TheoryStatus s = data.status();
        return s.version() >= 0 && s.upToDate() ? FROM_STOCK : MISSING;
    }

    @Override
    protected String itemText(int item) {
        return "";
    }

    @Override
    protected int itemTextColor(int item) {
        return Kit.TEXT;
    }

    @Override
    protected int itemFrame(int item) {
        TheoryMap.Item it = mapItem(item);
        return it.is(TheoryMap.RAW) || it.is(TheoryMap.MINED) ? FROM_STOCK : MADE;
    }

    @Override
    protected List<Tab> itemTabs(int item) {
        TheoryMap.Item it = mapItem(item);
        List<Tab> tabs = new ArrayList<>(2);
        if (it.is(TheoryMap.CANNOT))
            tabs.add(Tab.MISSING);
        if (it.is(TheoryMap.INFINITE))
            tabs.add(Tab.INFINITE);
        return tabs;
    }

    /** A root's recipes are always shown: no button for them. The items alone have none to show. */
    @Override
    protected int sideCount(int item, Side side) {
        int at = itemOf[item];
        if (filter == ITEMS && focus == null)
            return 0;
        return side == Side.USES ? consumers[at].length : rootOf[at] ? 0 : producers[at].length;
    }

    @Override
    protected boolean sideOpen(int item, Side side) {
        return (side == Side.USES ? openedUp : opened).contains(mapItem(item).key());
    }

    @Override
    protected void sideClicked(int item, Side side) {
        Key key = mapItem(item).key();
        Set<Key> shown = side == Side.USES ? openedUp : opened;
        if (!shown.remove(key))
            shown.add(key);
        rebuild(shownMap);
    }

    @Override
    protected List<String> sideTooltip(int item, Side side) {
        String what = side == Side.USES ? "uses" : "recipes";
        return List.of(kit.say("theory.side." + what, mapItem(item).key().displayName(), sideCount(item, side)),
                Kit.tint(Kit.DIM, kit.say(sideOpen(item, side) ? "theory.side.close" : "theory.side.open")));
    }

    @Override
    protected int topRoom() {
        return SEARCH_H + 6;
    }

    @Override
    protected int bottomRoom() {
        return 16 + PerfPanel.HEADER_H;
    }

    @Override
    protected boolean wraps() {
        return true;
    }

    @Override
    protected int recipeIconSize(PlanGraph graph, int recipe) {
        return 16;
    }

    @Override
    protected void drawRecipeIcon(Brush g, int recipe, int x, int y, int size) {
        TheoryMap.Recipe pat = pattern(recipe);
        Key icon = pat.machine() != null ? pat.machine() : pat.crafting() ? table : null;
        if (icon != null)
            g.key(icon, x, y, size);
        else
            Icons.draw(g, Icons.MACHINE, x + 2, y + 2, Kit.DIM);
    }

    /** How many times the item's own cost this route's is (×1 for its best); "—" when it cannot run. */
    private String ratio(int recipe) {
        TheoryMap.Out o = mainOut(recipe);
        if (o == null || Double.isInfinite(o.logCost()))
            return "—";
        double log = o.logCost() - shownMap.items().get(o.item()).logCost();
        return Double.isNaN(log) ? "—" : "×" + logText(Math.max(0, log));
    }

    @Override
    protected String recipeText(int recipe) {
        return ratio(recipe);
    }

    @Override
    protected int recipeTextColor(int recipe) {
        if (isBest(recipe))
            return BEST;
        TheoryMap.Out o = mainOut(recipe);
        return o == null || Double.isInfinite(o.logCost()) ? Kit.DIM : Kit.CRAFT;
    }

    @Override
    protected boolean recipeBest(int recipe) {
        return isBest(recipe);
    }

    /** The recommended route: into and out of a pattern that is some item's best, out to that item. */
    @Override
    protected boolean edgeStrong(GraphLayout.Edge edge) {
        int p = recipeOf[edge.recipe()];
        if (edge.output())
            return shownMap.items().get(itemOf[edge.item()]).best() == p;
        return isBest(edge.recipe());
    }

    @Override
    protected void itemClicked(int item) {
        selected = mapItem(item).key();
        panelScroll = 0;
    }

    // ── tooltips ──

    @Override
    protected List<String> itemTooltip(int item) {
        TheoryMap.Item it = mapItem(item);
        List<String> lines = new ArrayList<>();
        lines.add(it.key().displayName());
        lines.add(Kit.tint(Kit.DIM, kit.say("theory.level", it.level())));
        if (it.is(TheoryMap.CANNOT))
            lines.add(Kit.tint(MISSING, kit.say("theory.cannot")));
        else
            lines.add(Kit.tint(Kit.DIM, kit.say("theory.cost", logText(it.logCost()))));
        if (it.is(TheoryMap.RAW))
            lines.add(Kit.tint(FROM_STOCK, kit.say("theory.raw")));
        if (it.is(TheoryMap.MINED)) {
            lines.add(Kit.tint(FROM_STOCK, kit.say("theory.mined")));
            lines.add(Kit.tint(Kit.LOOP, kit.say("theory.in_source_loop")));
        }
        if (it.is(TheoryMap.INFINITE))
            lines.add(Kit.tint(FROM_STOCK, kit.say("plan.infinite")));
        if (producers[itemOf[item]].length > 0)
            lines.add(Kit.tint(Kit.CRAFT, kit.say("theory.routes", producers[itemOf[item]].length)));
        if (it.loop() >= 0)
            lines.add(Kit.tint(Kit.LOOP, kit.say("theory.in_engine_loop")));
        lines.add(Kit.tint(Kit.DIM, kit.say("theory.click_select")));
        return lines;
    }

    @Override
    protected List<String> recipeTooltip(int recipe) {
        TheoryMap.Recipe pat = pattern(recipe);
        List<String> lines = new ArrayList<>();
        TheoryMap.Out main = mainOut(recipe);
        if (main != null)
            lines.add(Kit.tint(Kit.CRAFT, kit.say("theory.makes", shownMap.items().get(main.item()).key().displayName())));
        if (isBest(recipe))
            lines.add(Kit.tint(BEST, kit.say("theory.best")));
        else if (main == null || Double.isInfinite(main.logCost()))
            lines.add(Kit.tint(MISSING, kit.say("theory.route_cannot")));
        else
            lines.add(Kit.tint(Kit.DIM, kit.say("theory.ratio", ratio(recipe))));
        if (pat.machine() != null)
            lines.add(Kit.tint(Kit.DIM, kit.say("graph.machine", pat.machine().displayName())));
        else
            lines.add(Kit.tint(Kit.DIM, kit.say(pat.crafting() ? "theory.by_crafting" : "theory.by_provider")));
        lines.add(Kit.tint(Kit.DIM, kit.say("theory.per_run")));
        lines.add(Kit.tint(Kit.DIM, kit.say("graph.inputs")));
        for (TheoryMap.In in : pat.inputs()) {
            TheoryMap.Item m = shownMap.items().get(in.item());
            String line = stackLine(m.key(), in.amount(), inputKind(in.kind()));
            // why a route cannot run: the material the theory finds no cost for
            if (m.is(TheoryMap.CANNOT) && in.kind() != 1 && in.kind() != 3)
                line += " " + Kit.tint(MISSING, kit.say("theory.no_cost"));
            lines.add(line);
        }
        lines.add(Kit.tint(Kit.DIM, kit.say("graph.outputs")));
        for (TheoryMap.Out o : pat.outputs())
            lines.add(stackLine(shownMap.items().get(o.item()).key(), o.amount(), o.byproduct() ? "byproduct" : null));
        return lines;
    }

    @Override
    protected List<String> loopTooltip(int loop, List<Integer> items, int recipes) {
        List<String> lines = new ArrayList<>();
        lines.add(Kit.tint(Kit.LOOP, kit.say("graph.loop", items.size(), recipes)));
        for (int i : items)
            lines.add("  " + mapItem(i).key().displayName());
        lines.add(Kit.tint(Kit.DIM, kit.say("graph.loop.unfold")));
        return lines;
    }

    private String stackLine(Key key, String amount, @Nullable String note) {
        String line = "  " + key.displayName() + " ×" + Kit.full(amount, key);
        if (note != null)
            line += " " + Kit.tint(Kit.DIM, kit.say("graph." + note));
        return line;
    }

    /** 10^log as short text: 0.25, 3, 1.2K, …, ∞. */
    static String logText(double log) {
        if (Double.isNaN(log))
            return "?";
        if (Double.isInfinite(log))
            return log > 0 ? "∞" : "0";
        if (log < 4) {
            double v = Math.pow(10, log);
            if (Math.abs(v - Math.rint(v)) < 1e-6)
                return String.valueOf((long) Math.rint(v));
            return String.format(Locale.ROOT, v < 1 ? "%.3g" : "%.2f", v).replaceAll("\\.?0+$", "");
        }
        int exp = (int) Math.floor(log);
        BigInteger v = BigDecimal.valueOf(Math.pow(10, log - exp)).scaleByPowerOfTen(exp).toBigInteger();
        return BigAmountFormat.unitForm(v);
    }

    // ── search, "all" and the side panel ──

    @Override
    protected int rightPanelWidth() {
        return PANEL_W;
    }

    private int allX() {
        return SEARCH_X + SEARCH_W + 6;
    }

    /** Everywhere but in the view of the whole map itself. */
    private boolean showsAllButton() {
        return focus != null || filter != NONE || !everything;
    }

    private boolean onAll(double mx, double my) {
        return showsAllButton() && mx >= allX() && mx < allX() + ALL_W && my >= SEARCH_Y - 3 && my < SEARCH_Y + SEARCH_H - 1;
    }

    private boolean onSearch(double mx, double my) {
        return mx >= SEARCH_X - 3 && mx < SEARCH_X + SEARCH_W + 1 && my >= SEARCH_Y - 3
                && my < SEARCH_Y + SEARCH_H - 1;
    }

    private boolean inResults(double mx, double my) {
        return search.isFocused() && !results.isEmpty() && mx >= 6 && mx < 6 + SEARCH_W + 60
                && my >= SEARCH_Y + SEARCH_H && my < resultsTop() + resultRows() * RESULT_H;
    }

    private int resultsTop() {
        return SEARCH_Y + SEARCH_H + 2;
    }

    /** Result rows shown at once: at most {@link #RESULTS}, fewer on a low screen. */
    private int resultRows() {
        int fit = Math.max(1, (height - resultsTop() - 4) / RESULT_H);
        return Math.min(results.size(), Math.min(RESULTS, fit));
    }

    private void scrollResults(int to) {
        resultScroll = Math.max(0, Math.min(results.size() - resultRows(), to));
    }

    private boolean scrollable() {
        return results.size() > resultRows();
    }

    /** The scrollbar's left edge (inside the list's right border). */
    private int scrollX() {
        return SEARCH_X - 4 + SEARCH_W + 60 - SCROLL_W;
    }

    private int thumbHeight() {
        return Math.max(10, resultRows() * RESULT_H * resultRows() / results.size());
    }

    private int thumbY() {
        return resultsTop() + (resultRows() * RESULT_H - thumbHeight()) * resultScroll / (results.size() - resultRows());
    }

    /** Scrolls so that the thumb's top is at {@code y}. */
    private void dragThumbTo(double y) {
        int travel = Math.max(1, resultRows() * RESULT_H - thumbHeight());
        scrollResults((int) Math.round((y - resultsTop()) * (results.size() - resultRows()) / travel));
    }

    @Override
    protected boolean overlayContains(double mx, double my) {
        return mx >= width - PANEL_W && my >= BAR_H || inResults(mx, my) || onSearch(mx, my) || onAll(mx, my) || perfPanel.contains(mx, my);
    }

    @Override
    protected boolean overlayDragged(double dx, double dy) {
        if (draggingBar) {
            dragDistance += dy;
            if (scrollable())
                dragThumbTo(dragFrom + dragDistance);
            return true;
        }
        return perfPanel.mouseDragged(dx, dy);
    }

    @Override
    protected boolean overlayReleased(double mx, double my, int button) {
        if (draggingBar) {
            draggingBar = false;
            return true;
        }
        return perfPanel.mouseReleased(mx, my, button);
    }

    @Override
    protected boolean overlayClicked(double mx, double my, int button) {
        if (perfPanel.mousePressed(mx, my, button))
            return true;
        if (inResults(mx, my)) {
            if (scrollable() && mx >= scrollX()) {
                // beside the thumb: it jumps there first, then drags
                if (my < thumbY() || my >= thumbY() + thumbHeight())
                    dragThumbTo(my - thumbHeight() / 2.0);
                dragFrom = thumbY();
                dragDistance = 0;
                draggingBar = button == 0;
                return true;
            }
            int row = (int) Math.floor((my - resultsTop()) / RESULT_H);
            int i = resultScroll + row;
            if (row >= 0 && row < resultRows() && shownMap != null) {
                search.text("");
                type(false);
                showPart(shownMap.items().get(results.get(i)).key());
            }
            return true;
        }
        if (onSearch(mx, my)) {
            type(true);
            return true;
        }
        if (onAll(mx, my)) {
            everything = true;
            showPart(null);
            return true;
        }
        if (partW > 0 && mx >= partX && mx < partX + partW && my >= partY && my < partY + 14 && selected != null) {
            showPart(selected);
            return true;
        }
        type(false);
        return true;
    }

    @Override
    protected boolean overlayScrolled(double mx, double my, double amount) {
        if (inResults(mx, my)) {
            scrollResults(resultScroll - (int) Math.signum(amount));
        } else if (mx >= width - PANEL_W) {
            int max = Math.max(0, panelHeight - (height - BAR_H - 8));
            panelScroll = Math.max(0, Math.min(max, panelScroll - (int) (amount * 18)));
        }
        return true;
    }

    /** Clicks outside the search box take its focus away. */
    void blurSearch(double mx, double my) {
        if (!overlayContains(mx, my))
            type(false);
    }

    private void type(boolean on) {
        search.focus(on);
        kit.window.typing(on);
    }

    void pressed(Page.Press key) {
        if (search.isFocused())
            search.pressed(key);
    }

    /** Typing anywhere searches. */
    void typed(String text) {
        if (!search.isFocused()) {
            search.text("");
            type(true);
        }
        search.typed(text);
    }

    /** True when it only left the search box. */
    boolean escaped() {
        if (!search.isFocused())
            return false;
        type(false);
        return true;
    }

    @Override
    protected void drawOverlay(Brush g, int mx, int my) {
        panel(g, mx, my);
        int x = SEARCH_X, y = SEARCH_Y;
        Kit.span(g, x - 3, y - 3, x + SEARCH_W + 1, y + SEARCH_H - 1, search.isFocused() ? BUTTON_HOT : PANEL_LINE);
        Kit.span(g, x - 2, y - 2, x + SEARCH_W, y + SEARCH_H - 2, 0xFF040408);
        search.draw(g, x, y, SEARCH_W - 4);
        if (showsAllButton())
            button(g, allX(), y - 3, ALL_W, kit.say("theory.all"), onAll(mx, my));
        if (search.isFocused() && !results.isEmpty() && shownMap != null) {
            scrollResults(resultScroll);    // the screen may have been resized
            int top = resultsTop(), w = SEARCH_W + 60, rows = resultRows();
            int rowEnd = scrollable() ? scrollX() : x - 4 + w;
            Kit.span(g, x - 3, top - 1, x - 3 + w, top + rows * RESULT_H + 1, PANEL_LINE);
            Kit.span(g, x - 2, top, x - 4 + w, top + rows * RESULT_H, PANEL);
            for (int i = 0; i < rows; i++) {
                int ry = top + i * RESULT_H;
                if (mx >= x - 2 && mx < rowEnd && my >= ry && my < ry + RESULT_H)
                    Kit.span(g, x - 2, ry, rowEnd, ry + RESULT_H, 0xFF2C2642);
                Key key = shownMap.items().get(results.get(resultScroll + i)).key();
                g.key(key, x, ry + 1, 16);
                g.text(kit.window.cut(key.displayName(), rowEnd - x - 22), x + 19, ry + 5, Kit.TEXT);
            }
            if (scrollable()) {
                Kit.span(g, scrollX(), top, scrollX() + SCROLL_W, top + rows * RESULT_H, 0xFF040408);
                Kit.span(g, scrollX(), thumbY(), scrollX() + SCROLL_W, thumbY() + thumbHeight(),
                        draggingBar || mx >= scrollX() && inResults(mx, my) ? BUTTON_HOT : BUTTON_LINE);
            }
        }
        g.text(kit.say("theory.prediction"), 6, height - 12, Kit.DIM);
        PerfContent.Content perf = PerfContent.theory(data.status().report());
        g.raise();      // above the side panel's items: the panel may be dragged over them
        perfPanel.draw(new BrushCanvas(g, kit.window), 6, height - 16 - perfPanel.heightFor(perf), width, height, perf, mx, my);
        List<Text> tip = perfPanel.isPressed() ? null : perfPanel.tooltipAt(mx, my);
        if (tip != null)
            g.tip(tip.stream().map(kit.window::words).toList(), mx, my);
    }

    private void button(Brush g, int x, int y, int w, String text, boolean hot) {
        Kit.span(g, x, y, x + w, y + 14, hot ? BUTTON_HOT : BUTTON_LINE);
        Kit.span(g, x + 1, y + 1, x + w - 1, y + 13, hot ? 0xFF2C2642 : BUTTON);
        g.text(text, x + (w - kit.width(text)) / 2, y + 3, Kit.TEXT);
    }

    private void panel(Brush g, int mx, int my) {
        int px = width - PANEL_W, top = BAR_H;
        Kit.span(g, px, top, width, height, PANEL);
        Kit.span(g, px, top, px + 1, height, PANEL_LINE);
        partW = 0;
        Key key = selected;
        if (key == null) {
            wrapped(g, kit.say("theory.pick"), px + 6, top + 6, PANEL_W - 12, Kit.DIM);
            return;
        }
        g.clip(px + 1, top, width, height);
        int x = px + 6, y = top + 6 - panelScroll, w = PANEL_W - 12;
        g.key(key, x, y, 16);
        int nameEnd = wrapped(g, "\u00a7l" + key.displayName(), x + 19, y + 4, w - 19, Kit.TEXT);
        y = Math.max(nameEnd, y + 18) + 3;
        if (!key.equals(focus)) {
            String part = kit.say("theory.show_part");
            partX = x;
            partY = y;
            partW = Math.min(w, kit.width(part) + 10);
            button(g, partX, partY, partW, part, mx >= partX && mx < partX + partW && my >= partY && my < partY + 14);
            y += 18;
        }
        TheoryData.Item info = data.item(key);
        if (info == null) {
            g.text(kit.say("theory.loading"), x, y, Kit.DIM);
            g.unclip();
            return;
        }
        for (Kit.Bit fact : facts(info))
            y = wrapped(g, fact.text(), x, y, w, fact.color());

        if (!info.routes().isEmpty()) {
            y += 5;
            y = wrapped(g, kit.say("theory.routes_title"), x, y, w, Kit.TEXT);
            for (int i = 0; i < info.routes().size(); i++) {
                TheoryData.Route r = info.routes().get(i);
                int color = r.best() ? BEST : Double.isInfinite(r.logCost()) ? Kit.DIM : Kit.CRAFT;
                if (r.best())
                    Icons.draw(g, Icons.STAR, x, y, BEST);
                String ratio = Double.isInfinite(r.logCost()) ? "—" : "×" + logText(Math.max(0, r.logCost() - info.logCost()));
                String line = ((i + 1) + ". " + ratio);
                if (r.machine() != null)
                    line += " " + r.machine().displayName();
                y = wrapped(g, line, x + 9, y, w - 9, color);
            }
            if (info.moreRoutes() > 0)
                y = wrapped(g, kit.say("theory.more_routes", info.moreRoutes()), x, y, w, Kit.DIM);
        }
        if (!info.bom().isEmpty()) {
            y += 5;
            y = wrapped(g, kit.say("theory.bom"), x, y, w, Kit.TEXT);
            for (TheoryData.Raw raw : info.bom()) {
                g.key(raw.key(), x, y, 16);
                g.text("×" + logText(raw.log()), x + 19, y + 4, Kit.TEXT);
                y += 17;
            }
        }
        if (!info.loop().isEmpty()) {
            y += 5;
            y = wrapped(g, kit.say("theory.loop_members"), x, y, w, Kit.LOOP);
            for (Key mKey : info.loop()) {
                y = wrapped(g, "  " + mKey.displayName(), x, y, w, Kit.TEXT);
            }
            if (!info.seeds().isEmpty()) {
                y = wrapped(g, kit.say("graph.seeds"), x, y, w, Kit.DIM);
                for (TheoryData.Amount s : info.seeds()) {
                    y = wrapped(g, stackLine(s.key(), s.amount(), null), x, y, w, Kit.TEXT);
                }
            }
        }
        if (!info.sourceLoop().isEmpty()) {
            y += 5;
            y = wrapped(g, kit.say("theory.source_loop"), x, y, w, Kit.LOOP);
            // in recipe order, back to where it started: the last step is the pattern that closes the loop
            List<Key> steps = new ArrayList<>(info.sourceLoop());
            steps.add(info.sourceLoop().get(0));
            for (int i = 0; i < steps.size(); i++) {
                y = wrapped(g, (i == 0 ? "  " : "→ ") + steps.get(i).displayName(),
                        x, y, w, Kit.TEXT);
            }
            y = wrapped(g, kit.say("plan.mined.hint"), x, y, w, Kit.DIM);
        }
        panelHeight = y + panelScroll - top;
        g.unclip();
    }

    /** Level, cost, what kind of item. */
    private List<Kit.Bit> facts(TheoryData.Item info) {
        List<Kit.Bit> out = new ArrayList<>();
        if (!info.known()) {
            out.add(new Kit.Bit(kit.say("theory.unknown"), Kit.DIM));
            return out;
        }
        out.add(new Kit.Bit(kit.say("theory.level", info.level()), Kit.DIM));
        if (!info.raw() && !info.mined() && info.logCost() == Double.POSITIVE_INFINITY)
            out.add(new Kit.Bit(kit.say("theory.cannot"), MISSING));
        else
            out.add(new Kit.Bit(kit.say("theory.cost", logText(info.logCost())), Kit.DIM));
        if (info.raw())
            out.add(new Kit.Bit(kit.say("theory.raw"), FROM_STOCK));
        if (info.mined())
            out.add(new Kit.Bit(kit.say("theory.mined"), FROM_STOCK));
        if (info.infinite())
            out.add(new Kit.Bit(kit.say("plan.infinite"), FROM_STOCK));
        if (!info.raw())
            out.add(new Kit.Bit(kit.say("theory.routes", info.routes().size() + info.moreRoutes()), Kit.CRAFT));
        if (!info.loop().isEmpty())
            out.add(new Kit.Bit(kit.say("theory.in_loop", info.loop().size()), Kit.LOOP));
        if (!info.sourceLoop().isEmpty())
            out.add(new Kit.Bit(kit.say("theory.in_source_loop"), Kit.LOOP));
        return out;
    }

    /** Text wrapped to the width; returns the y below it. Chinese breaks anywhere, other languages between words. */
    private int wrapped(Brush g, String text, int x, int y, int w, int color) {
        String bold = text.startsWith("\u00a7l") ? "\u00a7l" : "";
        text = text.substring(bold.length());
        while (kit.width(bold + text) > w) {
            int end = 1;
            while (end < text.length() && kit.width(bold + text.substring(0, end + 1)) <= w)
                end++;
            int space = text.lastIndexOf(' ', end);
            if (space > 0 && end < text.length() && text.charAt(end) < 0x2E80)
                end = space;
            g.text(bold + text.substring(0, end), x, y, color);
            text = text.substring(end).stripLeading();
            y += 10;
        }
        g.text(bold + text, x, y, color);
        return y + 10;
    }
}
