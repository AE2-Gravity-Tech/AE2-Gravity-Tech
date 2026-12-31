package com.lumina.twinstar.client.graph;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Field;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.Window;
import com.lumina.twinstar.graph.GraphNode;
import com.lumina.twinstar.graph.GraphData;
import com.lumina.twinstar.graph.GraphData.Card;
import com.lumina.twinstar.graph.NodeKind;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The network's patterns as a graph, and what is attached to them. The player picks a pattern; it stands in the middle with the
 * patterns that make its materials on the left and those that use its products on the right, one step each way. Its nodes hang
 * under it. Every change is sent at once; the server answers with how the pattern stands then.
 */
public final class PatternGraphPage implements Page {
    private static final int HEAD = 26, SIDE = 108, SIDE_ROW = 16, CARD_W = 112, ROW = 18, BAR = 20, CHIP = 14, LANE = 6, MOST_ROWS = 8;
    /** Ticks an unanswered change blocks the next one: a new node has no number until the answer is here. */
    private static final int ANSWER_TICKS = 40;
    private static final int MOST_UNDO = 50, ASK_AGAIN_TICKS = 20;

    /** The pattern shown last, to open with again. */
    private static @Nullable Key lastShown;

    private Window window;
    /** the window's, as last drawn */
    private int width, height;
    private List<Named> products = List.of();
    private Field search, nodeSearch;
    private @Nullable Field typedInto;
    private @Nullable String asked;
    private int listNumber, noHub;
    private int sideScroll, listScroll;
    /** the left edge of the field over the list, as last drawn */
    private int searchX;

    private boolean choosing = true;
    private GraphData.@Nullable Listed list;
    private GraphData.@Nullable View view;
    private List<GraphNode> roots = List.of();
    private final Deque<List<GraphNode>> undo = new ArrayDeque<>();
    private int waiting;

    private double panX, panY;
    private float zoom = 1;
    private boolean panning;
    private @Nullable GraphPopup popup;
    private @Nullable Path selected;
    private @Nullable Drag drag;
    private @Nullable String tip;
    private boolean fitNext;

    /** Where a node is: the root's place in the list, then the place in each group. */
    record Path(List<Integer> at) {
        static Path root(int i) {
            return new Path(List.of(i));
        }

        Path kid(int i) {
            List<Integer> l = new ArrayList<>(at);
            l.add(i);
            return new Path(List.copyOf(l));
        }

        Path parent() {
            return new Path(at.subList(0, at.size() - 1));
        }

        int last() {
            return at.get(at.size() - 1);
        }

        boolean isRoot() {
            return at.size() == 1;
        }

        Path afterRemoving(Path from) {
            int depth = from.at.size() - 1;
            if (!isIn(from.parent()) || at.size() <= depth || at.get(depth) <= from.last())
                return this;
            List<Integer> shifted = new ArrayList<>(at);
            shifted.set(depth, shifted.get(depth) - 1);
            return new Path(List.copyOf(shifted));
        }

        boolean isIn(Path group) {
            return at.size() >= group.at.size() && at.subList(0, group.at.size()).equals(group.at);
        }
    }

    /** A node on its way: new from the list on the left, or {@code from} where it is. */
    private static final class Drag {
        final GraphNode node;
        final @Nullable Path from;
        final double startX, startY;
        boolean moved;

        Drag(GraphNode node, @Nullable Path from, double startX, double startY) {
            this.node = node;
            this.from = from;
            this.startX = startX;
            this.startY = startY;
        }
    }

    // what is drawn, in the graph's own units; made again after every change
    private record CardBox(Card card, int x, int y, int w, int h, boolean middle) {
    }

    private record NodeBox(GraphNode node, Path path, int x, int y, int w, int h, List<Chip> chips) {
    }

    private record Chip(int x, int y, int w, String text, @Nullable Key icon, int color, boolean plain, Runnable press) {
    }

    private record Wire(int color, boolean dashed, int[] points) {
    }

    private final List<CardBox> cards = new ArrayList<>();
    private final List<NodeBox> nodes = new ArrayList<>();
    private final List<Wire> wires = new ArrayList<>();

    /** With its name as it is searched: asking a stack for its name is slow when there are thousands. */
    private record Named(Key key, String name) {
    }

    @Override
    public void opened(Window window) {
        this.window = window;
        width = window.width();
        height = window.height();
        GraphText.window(window);
        search = new Field(window, 48, GraphText.of("search"), t -> true);
        nodeSearch = new Field(window, 48, GraphText.of("search_nodes"), t -> true);
        focus(search);
        if (lastShown != null)
            tell(GraphData.show(lastShown, null, 0));
    }

    private static Window window() {
        return GraphText.window();
    }

    private void tell(GraphData.Asked asked) {
        window.tell(asked.save(window::write));
    }

    /** What the keys go to; null for the page itself. */
    private void focus(@Nullable Field field) {
        if (typedInto != null)
            typedInto.focus(false);
        typedInto = field;
        if (field != null)
            field.focus(true);
        window.typing(field != null);
    }

    // ───────────────────────────── what the server says ─────────────────────────────

    @Override
    public void told(Data said) {
        GraphData.Answer answer = GraphData.Answer.read(said, window::read);
        if (answer.products() != null) {
            products = answer.products().stream().map(k -> new Named(k, k.displayName().toLowerCase(Locale.ROOT))).sorted(Comparator.comparing(Named::name)).toList();
            asked = null;
        }
        if (answer.listed() != null && answer.listed().number() == listNumber)
            list = answer.listed();
        if (answer.view() != null)
            show(answer.view());
    }

    @Override
    public void tick() {
        // the hub may begin to work while this is open
        if (choosing && list != null && !list.hasHub() && ++noHub % ASK_AGAIN_TICKS == 0)
            asked = null;
        ask();
        if (waiting > 0)
            waiting--;
    }

    /** The list for what is typed; the names are known only here, so the server is asked by the products found. */
    private void ask() {
        String now = search.text().trim().toLowerCase(Locale.ROOT);
        if (!choosing || now.equals(asked))
            return;
        asked = now;
        listScroll = 0;
        List<Key> found = new ArrayList<>();
        for (Named p : products)
            if (found.size() < GraphData.MAX_KEYS && p.name.contains(now))
                found.add(p.key);
        if (found.isEmpty() && !now.isEmpty()) {
            list = new GraphData.Listed(++listNumber, true, List.of());
            return;
        }
        tell(GraphData.list(++listNumber, found));
    }

    private void show(GraphData.View v) {
        waiting = 0;
        if (v.centre() == null) {
            lastShown = null;
            view = null;
            choose();
            return;
        }
        boolean other = view == null || !view.pattern().equals(v.pattern());
        if (other) {
            undo.clear();
            selected = null;
        }
        choosing = false;
        lastShown = v.pattern();
        view = v;
        roots = v.attached();
        layout();
        if (other || fitNext)
            fit();
        fitNext = false;
    }

    private void open(Card card) {
        tell(GraphData.show(card.definition(), null, 0));
    }

    private void choose() {
        choosing = true;
        asked = null;
        popup = null;
        focus(search);
    }

    /** Makes {@code now} what is attached to the pattern. */
    private void change(List<GraphNode> now) {
        if (view == null || waiting > 0 || now.equals(roots))
            return;
        undo.push(roots);
        if (undo.size() > MOST_UNDO)
            undo.removeLast();
        send(now);
    }

    private void send(List<GraphNode> now) {
        roots = List.copyOf(now);
        waiting = ANSWER_TICKS;
        tell(GraphData.show(view.pattern(), roots, 0));
        layout();
    }

    private void undo() {
        if (view != null && waiting == 0 && !undo.isEmpty()) {
            selected = null;
            send(undo.pop());
        }
    }

    // ───────────────────────────── editing ─────────────────────────────

    private GraphNode at(Path path) {
        GraphNode n = roots.get(path.at().get(0));
        for (int i : path.at().subList(1, path.at().size()))
            n = n.kids().get(i);
        return n;
    }

    private List<GraphNode> replaced(List<GraphNode> in, List<Integer> at, @Nullable GraphNode now) {
        List<GraphNode> out = new ArrayList<>(in);
        int i = at.get(0);
        if (at.size() == 1) {
            if (now == null)
                out.remove(i);
            else
                out.set(i, now);
        } else {
            out.set(i, out.get(i).withKids(replaced(out.get(i).kids(), at.subList(1, at.size()), now)));
        }
        return out;
    }

    private void set(Path path, GraphNode now) {
        change(replaced(roots, path.at(), now));
    }

    private void set(Path path, String name, Object value) {
        set(path, at(path).with(name, value));
    }

    private void remove(Path path) {
        selected = null;
        change(replaced(roots, path.at(), null));
    }

    private int flowAt() {
        for (int i = 0; i < roots.size(); i++)
            if (roots.get(i).kind() == NodeKind.FLOW)
                return i;
        return -1;
    }

    /** Attaches a node to the pattern: an action goes to the end of its flow, which is made when there is none. */
    private void attach(GraphNode node) {
        List<GraphNode> now = new ArrayList<>(roots);
        int flow = flowAt();
        if (node.kind().standsAlone()) {
            if (node.kind() == NodeKind.FLOW && flow >= 0)
                now.set(flow, node);
            else
                now.add(node);
        } else if (flow >= 0) {
            List<GraphNode> kids = new ArrayList<>(now.get(flow).kids());
            kids.add(node.withId(0));
            now.set(flow, now.get(flow).withKids(kids));
        } else {
            now.add(newFlow().withKids(List.of(node.withId(0))));
        }
        change(now);
    }

    private GraphNode newFlow() {
        String product = view == null || view.centre() == null ? "" : name(view.centre());
        return GraphNode.of(NodeKind.FLOW).with("title", GraphText.of("flow_title", product));
    }

    private GraphNode fresh(NodeKind kind) {
        return kind == NodeKind.FLOW ? newFlow() : GraphNode.of(kind);
    }

    private record Insertion(NodeBox group, int index, int y) {
    }

    private @Nullable Insertion insertion(Drag d, double gx, double gy) {
        NodeBox into = null;
        for (NodeBox b : nodes)     // the innermost group comes last
            if (b.node.kind().isGroup() && b.node.kind().takes(d.node.kind()) && gx >= b.x && gx < b.x + b.w && gy >= b.y && gy < b.y + b.h
                    && (d.from == null || !b.path.isIn(d.from)))
                into = b;
        if (into == null)
            return null;
        int index = 0, y = into.y + BAR;
        for (NodeBox b : nodes) {
            if (!b.path.isRoot() && b.path.parent().equals(into.path) && gy > b.y + b.h / 2.0) {
                index = b.path.last() + 1;
                y = b.y + b.h + 1;
            }
        }
        return new Insertion(into, index, y);
    }

    /** Lets go of a node over the graph. */
    private void drop(Drag d, double gx, double gy) {
        Insertion slot = insertion(d, gx, gy);
        if (slot == null) {
            if (d.from == null || !d.from.isRoot() && d.node.kind().standsAlone()) {
                if (d.from == null) {
                    attach(d.node);
                } else {
                    List<GraphNode> now = replaced(roots, d.from.at(), null);
                    selected = null;
                    now.add(d.node.withId(GraphNode.NEW));
                    change(now);
                }
            }
            return;
        }
        int index = slot.index;
        Path group = slot.group.path;
        List<GraphNode> now = roots;
        if (d.from != null) {
            now = replaced(now, d.from.at(), null);
            if (!d.from.isRoot() && d.from.parent().equals(group)) {
                if (d.from.last() < index)
                    index--;
                if (index == d.from.last())
                    return;
            } else {
                group = group.afterRemoving(d.from);
            }
        }
        GraphNode g = now.get(group.at().get(0));
        for (int i : group.at().subList(1, group.at().size()))
            g = g.kids().get(i);
        List<GraphNode> kids = new ArrayList<>(g.kids());
        kids.add(Math.min(index, kids.size()), d.node.withId(0));
        selected = null;
        change(replaced(now, group.at(), g.withKids(kids)));
    }

    private void moveSelected(int by) {
        if (selected == null || selected.isRoot())
            return;
        List<GraphNode> kids = new ArrayList<>(at(selected.parent()).kids());
        int from = selected.last(), to = from + by;
        if (to < 0 || to >= kids.size() || waiting > 0)
            return;
        kids.add(to, kids.remove(from));
        Path parent = selected.parent();
        selected = parent.kid(to);
        set(parent, at(parent).withKids(kids));
    }

    // ───────────────────────────── settings ─────────────────────────────

    private void openAt(GraphPopup p, int gx, int gy) {
        popup = p;
        p.place((int) (SIDE + panX + gx * zoom), (int) (HEAD + panY + gy * zoom), window.width(), window.height());
        focus(p.box);
    }

    private List<Key> likely() {
        LinkedHashSet<Key> out = new LinkedHashSet<>();
        if (view != null && view.centre() != null) {
            view.centre().inputs().forEach(s -> out.add(s.key()));
            view.centre().outputs().forEach(s -> out.add(s.key()));
            if (view.centre().machine() != null)
                out.add(view.centre().machine());
        }
        out.addAll(window.carried());
        products.forEach(p -> out.add(p.key));
        return new ArrayList<>(out);
    }

    private void chooseKey(boolean blocks, int gx, int gy, Consumer<Key> done) {
        openAt(new GraphPopup.Keys(likely(), blocks, done), gx, gy);
    }

    private Data saved(Key key) {
        return window.write(key);
    }

    private void edit(Path path, NodeKind.Field field, int gx, int gy) {
        GraphNode node = at(path);
        String name = field.name();
        switch (field.input()) {
            case CHOICE -> {
                List<GraphPopup.Option> options = new ArrayList<>();
                for (int i = 0; i < field.choices().size(); i++) {
                    int value = i;
                    options.add(new GraphPopup.Option(GraphText.choice(node.kind(), field.choices().get(i)), null, () -> set(path, name, value)));
                }
                openAt(new GraphPopup.Options(options), gx, gy);
            }
            case ITEM -> chooseKey(false, gx, gy, k -> set(path, name, saved(k)));
            case MACHINE -> chooseKey(true, gx, gy, k -> set(path, name, saved(k)));
            case TOOL -> openAt(new GraphPopup.Options(List.of(
                    new GraphPopup.Option(GraphText.of("empty_hand"), null, () -> {
                        set(path, new GraphNode(node.id(), node.kind(), GraphNode.without(node.values(), name), node.kids()));
                    }),
                    new GraphPopup.Option(GraphText.of("choose_tool"), null, () -> chooseKey(false, gx, gy, k -> {
                        if (k.kind() == Key.Kind.ITEM)
                            set(path, name, saved(k));
                    })))), gx, gy);
            case TEXT -> openAt(new GraphPopup.Typed(node.values().getString(name), 32, null, s -> set(path, name, s.trim())), gx, gy);
            case NUMBER, INTEGER, AMOUNT -> {
                long now = node.values().getLong(name);
                boolean below = field.input() == NodeKind.Input.INTEGER;
                openAt(new GraphPopup.Typed(field.input() == NodeKind.Input.AMOUNT && now == 0 ? "" : "" + now, 18, below ? "-?[0-9]*" : "[0-9]*", s -> {
                    long n = s.isEmpty() || s.equals("-") ? 0 : Long.parseLong(s);
                    set(path, name, n);
                }), gx, gy);
            }
            case SLOT, SLOT_OR_PRODUCT -> {
                List<GraphPopup.Option> options = slotOptions(i -> set(path, name, i));
                if (field.input() == NodeKind.Input.SLOT_OR_PRODUCT)
                    options.add(new GraphPopup.Option(GraphText.slot(NodeKind.PRODUCT), null, () -> set(path, name, NodeKind.PRODUCT)));
                openAt(new GraphPopup.Options(options), gx, gy);
            }
            case THING -> openAt(new GraphPopup.Options(thingOptions(path, name, gx, gy)), gx, gy);
            case PLACE -> editPlace(path, name, gx, gy);
        }
    }

    private void editPlace(Path path, String name, int gx, int gy) {
        openAt(new GraphPopup.Place(at(path).values().getData(name), pick -> chooseKey(true, gx, gy, pick), t -> set(path, name, t)), gx, gy);
    }

    private List<GraphPopup.Option> slotOptions(Consumer<Integer> done) {
        List<GraphPopup.Option> out = new ArrayList<>();
        List<NetworkPattern.Stack> inputs = view.centre().inputs();
        for (int i = 0; i < Math.max(inputs.size(), 1); i++) {
            int slot = i;
            out.add(new GraphPopup.Option(GraphText.slot(i), i < inputs.size() ? inputs.get(i).key() : null, () -> done.accept(slot)));
        }
        return out;
    }

    private List<GraphPopup.Option> thingOptions(Path path, String name, int gx, int gy) {
        Consumer<Data> done = t -> set(path, name, t);
        List<GraphPopup.Option> out = new ArrayList<>();
        for (String what : List.of("inputs", "products", "byproducts"))
            if (at(path).kind() != NodeKind.PUT || what.equals("inputs"))
                out.add(new GraphPopup.Option(GraphText.of("thing." + what), null, () -> done.accept(thing(what))));
        out.addAll(slotOptions(i -> {
            Data t = thing("slot");
            t.putInt("slot", i);
            done.accept(t);
        }));
        out.add(new GraphPopup.Option(GraphText.of("choose_item"), null, () -> chooseKey(false, gx, gy, k -> {
            Data t = thing("item");
            t.put("item", saved(k));
            done.accept(t);
        })));
        // a tag is found by one of the items in it: nobody knows their names
        out.add(new GraphPopup.Option(GraphText.of("choose_tag"), null, () -> chooseKey(false, gx, gy, k -> {
            List<GraphPopup.Option> tags = new ArrayList<>();
            for (String id : window.tags(k))
                tags.add(new GraphPopup.Option("#" + id, null, () -> {
                    Data t = thing("tag");
                    t.putString("tag", id);
                    done.accept(t);
                }));
            if (tags.isEmpty())
                tags.add(new GraphPopup.Option(GraphText.of("no_tags"), null, () -> {
                }));
            openAt(new GraphPopup.Options(tags), gx, gy);
        })));
        return out;
    }

    private static Data thing(String what) {
        Data t = new Data();
        t.putString("what", what);
        return t;
    }

    // ───────────────────────────── layout ─────────────────────────────

    private static String name(Card card) {
        return card.outputs().isEmpty() ? "?" : card.outputs().get(0).key().displayName();
    }

    private static int rows(Card card) {
        return Math.max(1, Math.min(MOST_ROWS, Math.max(card.inputs().size(), card.outputs().size())));
    }

    private static int cardHeight(Card card) {
        return 18 + rows(card) * ROW + 4;
    }

    private void layout() {
        cards.clear();
        nodes.clear();
        wires.clear();
        if (view == null || view.centre() == null)
            return;
        Card middle = view.centre();
        int h = cardHeight(middle);
        cards.add(new CardBox(middle, 0, 0, CARD_W, h, true));

        // the nodes, one under the other; each has a lane of its own up to the pattern
        int lanes = 12 + roots.size() * LANE;
        int y = h + 14, right = CARD_W;
        for (int i = 0; i < roots.size(); i++) {
            int first = nodes.size();
            NodeBox box = nodeBox(roots.get(i), Path.root(i), lanes, y);
            nodes.add(first, box);
            int lane = 8 + (roots.size() - 1 - i) * LANE;
            wires.add(new Wire(GraphPaint.color(box.node.kind().category), true, new int[]{box.x - 1, box.y + BAR / 2, lane, box.y + BAR / 2, lane, h + 1}));
            y += box.h + 8;
            right = Math.max(right, box.x + box.w);
        }

        column(view.before(), middle, true, 0);
        column(view.after(), middle, false, right);
    }

    private void column(List<Card> side, Card middle, boolean before, int edge) {
        int links = 0;
        for (Card c : side)
            links += links(c, middle, before).size();
        int gap = 16 + links * LANE;
        int x = before ? -gap - CARD_W : edge + gap;
        int y = 0, lane = 0;
        int[] used = new int[MOST_ROWS];
        for (Card c : side) {
            CardBox box = new CardBox(c, x, y, CARD_W, cardHeight(c), false);
            cards.add(box);
            for (int[] link : links(c, middle, before)) {
                int own = box.y + 18 + link[0] * ROW + ROW / 2;
                // several wires to one slot end side by side
                int slot = 18 + link[1] * ROW + 4 + used[link[1]]++ % 4 * 3;
                int color = GraphPaint.WIRES[lane % GraphPaint.WIRES.length];
                int at = 6 + lane++ * LANE;
                wires.add(before
                        ? new Wire(color, false, new int[]{box.x + CARD_W, own, box.x + CARD_W + at, own, box.x + CARD_W + at, slot, -2, slot})
                        : new Wire(color, false, new int[]{CARD_W, slot, box.x - gap + at, slot, box.x - gap + at, own, box.x - 2, own}));
            }
            y += box.h + 10;
        }
    }

    /** Which row of a neighbour goes with which row of the middle one. */
    private static List<int[]> links(Card c, Card middle, boolean before) {
        List<NetworkPattern.Stack> from = before ? c.outputs() : c.inputs(), to = before ? middle.inputs() : middle.outputs();
        List<int[]> out = new ArrayList<>();
        for (int j = 0; j < to.size(); j++)
            for (int i = 0; i < from.size(); i++)
                if (from.get(i).key().equals(to.get(j).key())) {
                    out.add(new int[]{Math.min(i, MOST_ROWS - 1), Math.min(j, MOST_ROWS - 1)});
                    break;
                }
        return out;
    }

    private NodeBox nodeBox(GraphNode node, Path path, int x, int y) {
        List<Chip> chips = new ArrayList<>();
        int cx = x + 6, cy = y + (BAR - CHIP) / 2;
        cx = plain(chips, cx, cy, node.kind().isGroup() ? "" : GraphText.name(node.kind()), GraphPaint.TEXT);
        if (node.kind().isGroup()) {
            if (node.kind() == NodeKind.FLOW) {
                String title = node.values().getString("title");
                cx = chip(chips, cx, cy, title.isEmpty() ? GraphText.name(NodeKind.FLOW) : title, null, GraphPaint.TEXT,
                        (gx, gy) -> openAt(new GraphPopup.Typed(title, 32, null, s -> set(path, "title", s.trim())), gx, gy));
            } else {
                boolean all = node.kind() == NodeKind.ALL;
                cx = chip(chips, cx, cy, GraphText.of(all ? "all" : "any"), null, GraphPaint.ACCENT,
                        (gx, gy) -> set(path, new GraphNode(node.id(), all ? NodeKind.ANY : NodeKind.ALL, node.values(), node.kids())));
            }
        }
        for (NodeKind.Field f : node.kind().fields) {
            if (!GraphText.shows(node, f))
                continue;
            cx = plain(chips, cx, cy, GraphText.before(node.kind(), f), GraphPaint.DIM);
            cx = chip(chips, cx, cy, value(node, f), icon(node, f), GraphPaint.TEXT, (gx, gy) -> edit(path, f, gx, gy));
        }
        if (!node.kind().fields.isEmpty() && GraphText.shows(node, node.kind().fields.get(node.kind().fields.size() - 1)))
            cx = plain(chips, cx, cy, GraphText.after(node.kind()), GraphPaint.DIM);
        if (path.isRoot() && node.any(n -> n.kind().isCondition())) {
            boolean skip = node.values().getBoolean("skip");
            cx = chip(chips, cx, cy, GraphText.of(skip ? "then_skip" : "then_use"), null, skip ? GraphPaint.ORANGE : GraphPaint.ACCENT,
                    (gx, gy) -> set(path, "skip", !skip));
        }
        int uses = path.isRoot() && path.last() < view.uses().length && node.id() > 0 ? view.uses()[path.last()] : 1;
        if (uses > 1)
            cx = chip(chips, cx, cy, GraphText.of("shared", uses), null, GraphPaint.DIM, (gx, gy) -> openAt(new GraphPopup.Options(List.of(
                    new GraphPopup.Option(GraphText.of("change_all", uses), null, () -> {
                    }),
                    new GraphPopup.Option(GraphText.of("change_this"), null, () -> set(path, node.withId(GraphNode.NEW))))), gx, gy));
        int w = cx - x + 2, h = BAR;
        if (node.kind().isGroup()) {
            int inner = x + (node.kind() == NodeKind.FLOW ? 18 : 8), ky = y + BAR + 2;
            for (int i = 0; i < node.kids().size(); i++) {
                int first = nodes.size();
                NodeBox kid = nodeBox(node.kids().get(i), path.kid(i), inner, ky);
                nodes.add(first, kid);
                w = Math.max(w, kid.x + kid.w - x + 6);
                ky += kid.h + 3;
            }
            if (node.kids().isEmpty()) {
                w = Math.max(w, window().width(GraphText.of("empty_group")) + 16);
                ky += 14;
            }
            h = ky - y + 3;
        }
        return new NodeBox(node, path, x, y, w, h, chips);
    }

    private interface Opening {
        void at(int gx, int gy);
    }

    private int plain(List<Chip> chips, int x, int y, String text, int color) {
        if (text.isEmpty())
            return x;
        chips.add(new Chip(x, y, window().width(text), text, null, color, true, () -> {
        }));
        return x + window().width(text) + 4;
    }

    private int chip(List<Chip> chips, int x, int y, String text, @Nullable Key icon, int color, Opening press) {
        String cut = window().cut(text, 110);
        int w = window().width(cut) + 8 + (icon != null ? 13 : 0);
        chips.add(new Chip(x, y, w, cut, icon, color, false, () -> press.at(x, y + CHIP + 3)));
        return x + w + 3;
    }

    private String value(GraphNode node, NodeKind.Field f) {
        Data v = node.values();
        return switch (f.input()) {
            case CHOICE -> GraphText.choice(node.kind(), f.choices().get(Math.max(0, Math.min(f.choices().size() - 1, v.getInt(f.name())))));
            case ITEM, MACHINE -> {
                Key k = GraphText.key(v, f.name());
                yield k == null ? GraphText.of("choose") : k.displayName();
            }
            case TOOL -> {
                Key k = GraphText.key(v, f.name());
                yield k == null ? GraphText.of("empty_hand") : k.displayName();
            }
            case TEXT -> v.getString(f.name()).isEmpty() ? GraphText.of("choose_name") : v.getString(f.name());
            case NUMBER, INTEGER -> "" + v.getLong(f.name());
            case AMOUNT -> v.getLong(f.name()) == 0 ? GraphText.of("everything") : "" + v.getLong(f.name());
            case SLOT, SLOT_OR_PRODUCT -> GraphText.slot(v.getInt(f.name()));
            case THING -> GraphText.thing(v.getData(f.name()));
            case PLACE -> GraphText.place(v.getData(f.name()));
        };
    }

    private @Nullable Key icon(GraphNode node, NodeKind.Field f) {
        Data v = node.values();
        return switch (f.input()) {
            case ITEM, MACHINE, TOOL -> GraphText.key(v, f.name());
            case SLOT, SLOT_OR_PRODUCT -> slotIcon(v.getInt(f.name()));
            case THING -> {
                Data t = v.getData(f.name());
                yield switch (t.getString("what")) {
                    case "item" -> GraphText.key(t, "item");
                    case "slot" -> slotIcon(t.getInt("slot"));
                    default -> null;
                };
            }
            default -> null;
        };
    }

    private @Nullable Key slotIcon(int slot) {
        List<NetworkPattern.Stack> inputs = view.centre().inputs();
        return slot >= 0 && slot < inputs.size() ? inputs.get(slot).key() : null;
    }

    /** Screen pixels to one unit: whole numbers only, or the strokes of Chinese characters fall between the pixels. */
    private int pixels() {
        return Math.max(1, Math.round(zoom * (float) window.scale()));
    }

    private void setPixels(int pixels) {
        double scale = window.scale();
        zoom = (float) (Math.max(1, Math.min(2 * scale, pixels)) / scale);
    }

    /** Shows all of it, as large as it goes up to its natural size; what is too large for readable text is shown from its top. */
    private void fit() {
        int x1 = 0, y1 = 0, x2 = CARD_W, y2 = 0;
        for (CardBox b : cards) {
            // a long column must not make everything tiny: what is beside the pattern and its nodes counts
            x1 = Math.min(x1, b.x);
            x2 = Math.max(x2, b.x + b.w);
            if (b.middle)
                y2 = Math.max(y2, b.y + b.h);
        }
        for (NodeBox b : nodes) {
            x2 = Math.max(x2, b.x + b.w);
            y2 = Math.max(y2, b.y + b.h);
        }
        int vw = width - SIDE, vh = height - HEAD;
        int natural = (int) Math.round(window.scale());
        float fits = Math.min((vw - 24f) / Math.max(1, x2 - x1), (vh - 24f) / Math.max(1, y2 - y1));
        setPixels(Math.max(Math.min(2, natural), Math.min(natural, (int) (fits * natural))));
        boolean wide = (x2 - x1) * zoom > vw - 24;
        // too wide: the pattern and its nodes stay in view, the neighbours are cut off
        panX = wide ? Math.min(vw / 3.0, (vw - CARD_W * zoom) / 2) : (vw - (x1 + x2) * zoom) / 2;
        panY = Math.max(14, (vh - (y1 + y2) * zoom) / 3);
    }

    // ───────────────────────────── drawing ─────────────────────────────

    private double graphX(double mx) {
        return (mx - SIDE - panX) / zoom;
    }

    private double graphY(double my) {
        return (my - HEAD - panY) / zoom;
    }

    @Override
    public void draw(Brush g, int mouseX, int mouseY) {
        tip = null;
        width = window.width();
        height = window.height();
        boolean over = popup != null && popup.has(mouseX, mouseY);
        int mx = popup == null ? mouseX : -10000, my = popup == null ? mouseY : -10000;
        GraphPaint.box(g, 0, 0, width, height, GraphPaint.BACK);
        if (choosing) {
            drawList(g, mx, my);
        } else {
            drawGraph(g, mx, my);
            drawSide(g, mx, my);
        }
        drawHead(g, mx, my);
        if (drag != null && drag.moved)
            above(g, () -> {
                String text = GraphText.name(drag.node.kind());
                int w = window().width(text) + 14;
                GraphPaint.framed(g, mouseX + 6, mouseY - 8, w, 16, 4, GraphPaint.CARD, GraphPaint.color(drag.node.kind().category));
                g.text(text, mouseX + 13, mouseY - 4, GraphPaint.TEXT);
            });
        if (popup != null) {
            GraphPopup p = popup;
            above(g, () -> {
                GraphPaint.framed(g, p.x, p.y, p.w, p.h, 5, GraphPaint.PANEL, GraphPaint.GROUP_LINE);
                p.draw(g, mouseX, mouseY);
            });
            if (over)
                tip = p.hint(mouseX, mouseY);
        }
        if (tip != null)
            g.tip(List.of(tip.split("\n")), mouseX, mouseY);
    }

    private static void above(Brush g, Runnable draw) {
        g.raise();
        draw.run();
    }

    private void drawHead(Brush g, int mx, int my) {
        GraphPaint.box(g, 0, 0, width, HEAD, GraphPaint.PANEL);
        GraphPaint.box(g, 0, HEAD - 1, width, HEAD, GraphPaint.LINE);
        int x = 8;
        x = headButton(g, x, GraphText.of("back_to_hub"), true, mx, my) + 4;
        if (!choosing || view != null) {
            Card c = view != null ? view.centre() : null;
            x = headButton(g, x, choosing ? GraphText.of("back_to_graph") : GraphText.of("choose_pattern"), true, mx, my) + 8;
            if (!choosing && c != null && !c.outputs().isEmpty()) {
                g.key(c.outputs().get(0).key(), x, 5, 16);
                String notice = notice(c);
                String name = window().cut(name(c), 140);
                g.text(name, x + 20, 9, GraphPaint.TEXT);
                x += 28 + window().width(name);
                if (notice != null) {
                    GraphPaint.diamond(g, x + 4, 13, 4, GraphPaint.ORANGE);
                    String text = window().cut(notice, width - x - 130);
                    g.text(text, x + 12, 9, GraphPaint.ORANGE);
                    if (GraphPopup.in(mx, my, x, 4, window().width(text) + 14, 16))
                        tip = notice;
                }
            }
        } else {
            g.text(GraphText.of("title"), x + 4, 9, GraphPaint.TEXT);
        }
        if (!choosing) {
            int w = window().width(GraphText.of("undo")) + 14;
            headButton(g, width - w - 8, GraphText.of("undo"), !undo.isEmpty(), mx, my);
            int fw = window().width(GraphText.of("fit")) + 14;
            headButton(g, width - w - fw - 12, GraphText.of("fit"), true, mx, my);
        }
    }

    /** What still keeps the nodes of the pattern from working. */
    private @Nullable String notice(Card c) {
        if (roots.stream().noneMatch(GraphNode::needsHub))
            return null;
        if (!c.inHub())
            return GraphText.of("needs_hub");
        boolean machine = c.machine() != null || roots.stream().anyMatch(r -> r.any(n -> n.kind() == NodeKind.MACHINE && n.values().contains("item")));
        return machine ? null : GraphText.of("needs_machine");
    }

    private int headButton(Brush g, int x, String text, boolean active, int mx, int my) {
        int w = window().width(text) + 14;
        boolean hot = active && GraphPopup.in(mx, my, x, 5, w, 16);
        GraphPaint.round(g, x, 5, w, 16, 4, hot ? GraphPaint.CARD_HOT : GraphPaint.CARD);
        g.text(text, x + 7, 9, active ? GraphPaint.TEXT : 0xFF6B707B);
        return x + w;
    }

    private boolean pressHead(double mx, double my) {
        int x = 8, w = window().width(GraphText.of("back_to_hub")) + 14;
        if (GraphPopup.in(mx, my, x, 5, w, 16)) {
            back();
            return true;
        }
        x += w + 4;
        if (!choosing || view != null) {
            w = window().width(GraphText.of(choosing ? "back_to_graph" : "choose_pattern")) + 14;
            if (GraphPopup.in(mx, my, x, 5, w, 16)) {
                if (choosing)
                    choosing = false;
                else
                    choose();
                return true;
            }
        }
        if (!choosing) {
            w = window().width(GraphText.of("undo")) + 14;
            if (GraphPopup.in(mx, my, width - w - 8, 5, w, 16))
                undo();
            int fw = window().width(GraphText.of("fit")) + 14;
            if (GraphPopup.in(mx, my, width - w - fw - 12, 5, fw, 16))
                fit();
        }
        return my < HEAD;
    }

    // the list on the left

    private sealed interface SideRow {
    }

    private record SideTitle(String text, boolean hub) implements SideRow {
    }

    private record SideNode(NodeKind kind) implements SideRow {
    }

    private record SideFlow(GraphNode flow) implements SideRow {
    }

    private List<SideRow> sideRows() {
        String now = nodeSearch.text().trim().toLowerCase(Locale.ROOT);
        List<SideRow> out = new ArrayList<>();
        for (NodeKind.Category c : NodeKind.Category.values()) {
            int at = out.size();
            for (NodeKind k : NodeKind.values())
                if (k.category == c && GraphText.name(k).toLowerCase(Locale.ROOT).contains(now))
                    out.add(new SideNode(k));
            if (out.size() > at)
                out.add(at, new SideTitle(GraphText.of("category." + c.name().toLowerCase(Locale.ROOT)),
                        c == NodeKind.Category.ACTION || c == NodeKind.Category.MACHINE));
        }
        if (view != null) {
            int at = out.size();
            for (GraphNode f : view.flows())
                if (f.values().getString("title").toLowerCase(Locale.ROOT).contains(now))
                    out.add(new SideFlow(f));
            if (out.size() > at)
                out.add(at, new SideTitle(GraphText.of("flows"), true));
        }
        return out;
    }

    private void drawSide(Brush g, int mx, int my) {
        GraphPaint.box(g, 0, HEAD, SIDE, height, GraphPaint.PANEL);
        GraphPaint.box(g, SIDE - 1, HEAD, SIDE, height, GraphPaint.LINE);
        GraphPaint.framed(g, 6, HEAD + 6, SIDE - 13, 16, 3, GraphPaint.FIELD, nodeSearch.isFocused() ? GraphPaint.ACCENT : GraphPaint.LINE);
        nodeSearch.draw(g, 11, HEAD + 10, SIDE - 24);
        List<SideRow> rows = sideRows();
        int top = HEAD + 26;
        sideScroll = Math.max(0, Math.min(sideScroll, rows.size() * SIDE_ROW - (height - top - 4)));
        g.clip(0, top, SIDE - 1, height);
        for (int i = 0; i < rows.size(); i++) {
            int y = top + i * SIDE_ROW - sideScroll;
            if (y < top - SIDE_ROW || y > height)
                continue;
            boolean hot = my >= top && GraphPopup.in(mx, my, 3, y, SIDE - 7, SIDE_ROW);
            SideRow row = rows.get(i);
            if (row instanceof SideTitle t) {
                g.text(window.cut(t.text, SIDE - 26), 8, y + 5, GraphPaint.DIM);
                if (t.hub) {
                    GraphPaint.diamond(g, SIDE - 11, y + 8, 3, GraphPaint.ORANGE);
                    if (hot)
                        tip = GraphText.of("hub_only");
                }
            } else if (row instanceof SideNode n) {
                if (hot) {
                    GraphPaint.round(g, 3, y, SIDE - 7, SIDE_ROW, 3, GraphPaint.CARD);
                    tip = GraphText.tip(n.kind);
                }
                GraphPaint.diamond(g, 13, y + 8, 3, GraphPaint.color(n.kind.category));
                g.text(window.cut(GraphText.name(n.kind), SIDE - 28), 21, y + 4, view == null ? GraphPaint.DIM : GraphPaint.TEXT);
            } else if (row instanceof SideFlow f) {
                if (hot) {
                    GraphPaint.round(g, 3, y, SIDE - 7, SIDE_ROW, 3, GraphPaint.CARD);
                    tip = GraphText.of("use_flow");
                    boolean cross = mx >= SIDE - 18;
                    g.text("×", SIDE - 14, y + 4, cross ? GraphPaint.TEXT : GraphPaint.DIM);
                    if (cross)
                        tip = GraphText.of("drop_flow");
                }
                GraphPaint.round(g, 10, y + 5, 6, 6, 1, GraphPaint.ORANGE);
                g.text(window.cut(f.flow.values().getString("title"), SIDE - 40), 21, y + 4, GraphPaint.TEXT);
            }
        }
        g.unclip();
    }

    private void pressSide(double mx, double my) {
        int top = HEAD + 26;
        List<SideRow> rows = sideRows();
        int i = (int) Math.floor((my - top + sideScroll) / SIDE_ROW);
        if (my < top || i < 0 || i >= rows.size() || view == null)
            return;
        if (rows.get(i) instanceof SideNode n)
            drag = new Drag(fresh(n.kind), null, mx, my);
        else if (rows.get(i) instanceof SideFlow f) {
            if (mx >= SIDE - 18)
                tell(GraphData.show(view.pattern(), null, f.flow.id()));
            else
                attach(f.flow);
        }
    }

    // choosing a pattern

    private static final int LIST_W = 128, LIST_H = 26, SEARCH_W = 150;

    private int listColumns() {
        return Math.max(1, (width - 16) / (LIST_W + 6));
    }

    private void drawList(Brush g, int mx, int my) {
        int x = 12, y = HEAD + 10;
        String head = GraphText.of("choose_title");
        g.text(head, x, y + 4, GraphPaint.TEXT);
        int bx = Math.min(x + window().width(head) + 10, width - 90), bw = Math.min(SEARCH_W, width - bx - 10);
        GraphPaint.framed(g, bx, y, bw, 16, 3, GraphPaint.FIELD, search.isFocused() ? GraphPaint.ACCENT : GraphPaint.LINE);
        searchX = bx + 5;
        search.draw(g, searchX, y + 4, bw - 10);
        int top = y + 24;
        if (list == null)
            return;
        if (list.cards().isEmpty()) {
            g.text(window.cut(GraphText.of(list.hasHub() ? "no_patterns" : "no_hub"), width - x - 12), x, top + 4, GraphPaint.DIM);
            return;
        }
        int columns = listColumns();
        int rows = (list.cards().size() + columns - 1) / columns;
        listScroll = Math.max(0, Math.min(listScroll, rows * (LIST_H + 6) - (height - top - 4)));
        g.clip(0, top - 2, width, height);
        for (int i = 0; i < list.cards().size(); i++) {
            Card c = list.cards().get(i);
            int cx = x + i % columns * (LIST_W + 6), cy = top + i / columns * (LIST_H + 6) - listScroll;
            if (cy < top - LIST_H || cy > height)
                continue;
            boolean hot = my >= top && GraphPopup.in(mx, my, cx, cy, LIST_W, LIST_H);
            GraphPaint.framed(g, cx, cy, LIST_W, LIST_H, 5, hot ? GraphPaint.CARD_HOT : GraphPaint.CARD, hot ? GraphPaint.ACCENT : GraphPaint.LINE);
            int ix = cx + 5;
            for (int k = 0; k < Math.min(2, c.inputs().size()); k++, ix += 15)
                g.key(c.inputs().get(k).key(), ix, cy + 6, 14);
            g.text(c.inputs().size() > 2 ? "…→" : "→", ix, cy + 9, GraphPaint.DIM);
            ix += c.inputs().size() > 2 ? 14 : 9;
            if (!c.outputs().isEmpty())
                g.key(c.outputs().get(0).key(), ix, cy + 6, 14);
            ix += 17;
            String count = c.nodes() > 0 ? "" + c.nodes() : "";
            g.text(window().cut(name(c), cx + LIST_W - ix - 6 - (c.nodes() > 0 ? window().width(count) + 10 : 0)), ix, cy + 9, GraphPaint.TEXT);
            if (c.nodes() > 0) {
                GraphPaint.diamond(g, cx + LIST_W - window().width(count) - 12, cy + 13, 3, c.needsHub() ? GraphPaint.ORANGE : GraphPaint.ACCENT);
                g.text(count, cx + LIST_W - window().width(count) - 6, cy + 9, GraphPaint.DIM);
            }
            if (hot)
                tip = describe(c);
        }
        g.unclip();
    }

    private static String describe(Card c) {
        StringBuilder sb = new StringBuilder();
        for (NetworkPattern.Stack s : c.inputs())
            sb.append(sb.isEmpty() ? "" : " + ").append(s.key().displayName()).append(' ').append(GraphText.amount(s));
        sb.append(" → ");
        for (int i = 0; i < c.outputs().size(); i++)
            sb.append(i == 0 ? "" : " + ").append(c.outputs().get(i).key().displayName()).append(' ').append(GraphText.amount(c.outputs().get(i)));
        return sb.toString();
    }

    private void pressList(double mx, double my) {
        int x = 12, top = HEAD + 34, columns = listColumns();
        if (list == null || my < top)
            return;
        for (int i = 0; i < list.cards().size(); i++)
            if (GraphPopup.in(mx, my, x + i % columns * (LIST_W + 6), top + i / columns * (LIST_H + 6) - listScroll, LIST_W, LIST_H)) {
                open(list.cards().get(i));
                return;
            }
    }

    // the graph

    private void drawGraph(Brush g, int mx, int my) {
        g.clip(SIDE, HEAD, width, height);
        int step = Math.max(16, Math.round(16 * zoom));
        for (int x = SIDE + Math.floorMod((int) panX, step); x < width; x += step)
            for (int y = HEAD + Math.floorMod((int) panY, step); y < height; y += step)
                GraphPaint.box(g, x, y, x + 1, y + 1, GraphPaint.DOT);
        g.to(SIDE + panX, HEAD + panY, zoom);
        boolean on = mx >= SIDE && my >= HEAD;
        double gx = on ? graphX(mx) : -1e6, gy = on ? graphY(my) : -1e6;
        for (CardBox b : cards)
            drawCard(g, b, gx, gy);
        for (Wire w : wires)
            GraphPaint.wire(g, w.color, w.dashed, w.points);
        Insertion slot = on && drag != null && drag.moved ? insertion(drag, gx, gy) : null;
        for (NodeBox b : nodes)
            drawNode(g, b, gx, gy, slot != null && b == slot.group);
        if (slot != null)
            GraphPaint.box(g, slot.group.x + 5, slot.y, slot.group.x + slot.group.w - 5, slot.y + 2, GraphPaint.ACCENT);
        g.back();
        g.unclip();
        if (view != null && roots.isEmpty())
            g.text(window().cut(GraphText.of("empty"), width - SIDE - 20), SIDE + 10, height - 14, GraphPaint.DIM);
    }

    private void drawCard(Brush g, CardBox b, double gx, double gy) {
        Card c = b.card;
        boolean hot = gx >= b.x && gx < b.x + b.w && gy >= b.y && gy < b.y + b.h;
        boolean hub = b.middle ? roots.stream().anyMatch(GraphNode::needsHub) : c.needsHub();
        GraphPaint.framed(g, b.x, b.y, b.w, b.h, 5, b.middle ? GraphPaint.CARD_MIDDLE : hot ? GraphPaint.CARD_HOT : GraphPaint.CARD,
                b.middle ? GraphPaint.ACCENT : hub ? GraphPaint.ORANGE : GraphPaint.LINE);
        g.text(window().cut(name(c), b.w - 24), b.x + 7, b.y + 6, GraphPaint.TEXT);
        if (hub)
            GraphPaint.diamond(g, b.x + b.w - 8, b.y + 9, 4, GraphPaint.ORANGE);
        side(g, c.inputs(), b.x + 5, b.y + 18, gx, gy);
        side(g, c.outputs(), b.x + b.w - 45, b.y + 18, gx, gy);
        int ay = b.y + 18 + rows(c) * ROW / 2;
        GraphPaint.wire(g, GraphPaint.DIM, false, b.x + b.w / 2 - 5, ay, b.x + b.w / 2 + 5, ay);
        if (!b.middle && c.nodes() > 0) {
            String n = GraphText.of("nodes", c.nodes());
            int w = window().width(n) + 8;
            GraphPaint.round(g, b.x + 6, b.y + b.h - 4, w, 12, 5, GraphPaint.ACCENT);
            g.text(n, b.x + 10, b.y + b.h - 2, GraphPaint.ON_ACCENT);
        }
        if (hot && !b.middle && tip == null)
            tip = describe(c) + "\n" + GraphText.of("press_to_open");
    }

    private void side(Brush g, List<NetworkPattern.Stack> stacks, int x, int y, double gx, double gy) {
        for (int i = 0; i < Math.min(MOST_ROWS, stacks.size()); i++) {
            int row = y + i * ROW;
            if (i == MOST_ROWS - 1 && stacks.size() > MOST_ROWS) {
                g.text("+" + (stacks.size() - i), x + 2, row + 5, GraphPaint.DIM);
                return;
            }
            g.key(stacks.get(i).key(), x, row + 2, 14);
            g.text(window().cut(GraphText.amount(stacks.get(i)), 25), x + 16, row + 5, GraphPaint.DIM);
            if (gx >= x && gx < x + 40 && gy >= row && gy < row + ROW)
                tip = stacks.get(i).key().displayName() + " " + GraphText.amount(stacks.get(i));
        }
    }

    private void drawNode(Brush g, NodeBox b, double gx, double gy, boolean target) {
        boolean chosen = (drag == null || !drag.moved) && b.path.equals(selected);
        boolean group = b.node.kind().isGroup();
        GraphPaint.framed(g, b.x, b.y, b.w, b.h, 4, group ? GraphPaint.GROUP : GraphPaint.CARD,
                chosen || target ? GraphPaint.ACCENT : group ? GraphPaint.GROUP_LINE : GraphPaint.LINE);
        GraphPaint.box(g, b.x, b.y + 5, b.x + 2, b.y + BAR - 5, GraphPaint.color(b.node.kind().category));
        for (Chip c : b.chips) {
            boolean hot = !c.plain && gx >= c.x && gx < c.x + c.w && gy >= c.y && gy < c.y + CHIP;
            if (!c.plain)
                GraphPaint.framed(g, c.x, c.y, c.w, CHIP, 3, GraphPaint.FIELD, hot ? GraphPaint.ACCENT : c.color == GraphPaint.TEXT || c.color == GraphPaint.DIM ? GraphPaint.FIELD : c.color);
            int tx = c.x + (c.plain ? 0 : 4);
            if (c.icon != null) {
                g.key(c.icon, c.x + 3, c.y + 1, 12);
                tx = c.x + 17;
            }
            g.text(c.text, tx, c.y + 3, c.color);
        }
        if (group && b.node.kids().isEmpty())
            g.text(GraphText.of("empty_group"), b.x + 8, b.y + BAR + 4, GraphPaint.DIM);
        // steps are numbered; what is said of the machine is none
        if (!b.path.isRoot() && at(b.path.parent()).kind() == NodeKind.FLOW && b.node.kind().category == NodeKind.Category.ACTION) {
            int n = 1;
            for (GraphNode k : at(b.path.parent()).kids().subList(0, b.path.last()))
                if (k.kind().category == NodeKind.Category.ACTION)
                    n++;
            g.text("" + n, b.x - 5 - window().width("" + n), b.y + 6, GraphPaint.ORANGE);
        }
        if (chosen) {
            int cx = b.x + b.w - 4, cy = b.y - 6;
            GraphPaint.round(g, cx, cy, 11, 11, 5, gx >= cx && gx < cx + 11 && gy >= cy && gy < cy + 11 ? 0xFF646A78 : 0xFF4A4F5A);
            g.text("×", cx + 3, cy + 2, GraphPaint.TEXT);
        }
        if (gx >= b.x && gx < b.x + b.w && gy >= b.y && gy < b.y + BAR && drag == null && !group)
            tip = GraphText.tip(b.node.kind());
    }

    private void pressGraph(double mx, double my) {
        double gx = graphX(mx), gy = graphY(my);
        if (selected != null)
            for (NodeBox b : nodes)
                if (b.path.equals(selected) && gx >= b.x + b.w - 4 && gx < b.x + b.w + 7 && gy >= b.y - 6 && gy < b.y + 5) {
                    remove(selected);
                    return;
                }
        for (int i = nodes.size() - 1; i >= 0; i--) {
            NodeBox b = nodes.get(i);
            if (gx < b.x || gx >= b.x + b.w || gy < b.y || gy >= b.y + b.h)
                continue;
            selected = b.path;
            if (waiting > 0)
                return;
            for (Chip c : b.chips)
                if (!c.plain && gx >= c.x && gx < c.x + c.w && gy >= c.y && gy < c.y + CHIP) {
                    c.press.run();
                    return;
                }
            drag = new Drag(b.node, b.path, mx, my);
            return;
        }
        selected = null;
        for (CardBox b : cards)
            if (!b.middle && gx >= b.x && gx < b.x + b.w && gy >= b.y && gy < b.y + b.h) {
                open(b.card);
                return;
            }
        panning = true;
    }

    // ───────────────────────────── input ─────────────────────────────

    @Override
    public void pressed(double mx, double my, int button) {
        if (button != LEFT)
            return;
        if (popup != null) {
            GraphPopup p = popup;
            if (!p.has(mx, my)) {
                // typing something and pressing elsewhere means it
                if (p.box != null && !(p instanceof GraphPopup.Keys))
                    p.accept();
                if (popup == p)
                    closePopup();
                return;
            }
            p.click(mx, my);
            if (p.box != null && p.box.isFocused() && !p.closed)
                p.box.pressedAt(mx - p.boxX);
            if (p.closed && popup == p)
                closePopup();
            return;
        }
        focus(null);
        if (choosing ? GraphPopup.in(mx, my, searchX - 5, HEAD + 10, SEARCH_W, 16) : GraphPopup.in(mx, my, 6, HEAD + 6, SIDE - 13, 16)) {
            Field field = choosing ? search : nodeSearch;
            focus(field);
            field.pressedAt(mx - (choosing ? searchX : 11));
            return;
        }
        if (pressHead(mx, my))
            return;
        if (choosing)
            pressList(mx, my);
        else if (mx < SIDE)
            pressSide(mx, my);
        else
            pressGraph(mx, my);
    }

    private void closePopup() {
        popup = null;
        focus(null);
    }

    @Override
    public void dragged(double mx, double my, double dx, double dy) {
        if (panning) {
            panX += dx;
            panY += dy;
        }
        if (drag != null && Math.abs(mx - drag.startX) + Math.abs(my - drag.startY) > 4)
            drag.moved = true;
    }

    @Override
    public void released(double mx, double my) {
        panning = false;
        Drag d = drag;
        drag = null;
        if (d == null)
            return;
        if (!d.moved) {
            if (d.from == null)
                attach(d.node);
        } else if (mx >= SIDE && mx < window.width() && my >= HEAD && my < window.height()) {
            drop(d, graphX(mx), graphY(my));
        }
    }

    @Override
    public void wheel(double mx, double my, double up) {
        if (popup != null) {
            popup.scroll(up);
        } else if (choosing) {
            listScroll -= (int) (up * LIST_H);
        } else if (mx < SIDE) {
            sideScroll -= (int) (up * SIDE_ROW * 2);
        } else {
            double gx = graphX(mx), gy = graphY(my);
            setPixels(pixels() + (up > 0 ? 1 : -1));
            panX = mx - SIDE - gx * zoom;
            panY = my - HEAD - gy * zoom;
        }
    }

    @Override
    public boolean escaped() {
        if (drag != null || panning) {
            drag = null;
            panning = false;
        } else if (popup != null) {
            closePopup();
        } else if (typedInto != null && !choosing) {
            focus(null);
        } else if (choosing && view != null) {
            choosing = false;
            focus(null);
        } else if (selected != null && !choosing) {
            selected = null;
        } else {
            back();
        }
        return true;
    }

    /** To where the page was opened from. */
    private void back() {
        tell(GraphData.back());
    }

    @Override
    public void pressed(Press key) {
        if (drag != null || panning)
            return;
        if (popup != null) {
            GraphPopup p = popup;
            if (key == Press.ENTER) {
                p.accept();
                if (p.closed && popup == p)
                    closePopup();
            } else if (p.box != null) {
                p.box.pressed(key);
            }
            return;
        }
        if (typedInto != null) {
            typedInto.pressed(key);
            return;
        }
        switch (key) {
            case UNDO -> undo();
            case DELETE, BACKSPACE -> {
                if (selected != null && !choosing)
                    remove(selected);
            }
            case UP -> moveSelected(-1);
            case DOWN -> moveSelected(1);
            default -> {
            }
        }
    }

    @Override
    public void typed(String text) {
        if (typedInto != null)
            typedInto.typed(text);
    }
}
