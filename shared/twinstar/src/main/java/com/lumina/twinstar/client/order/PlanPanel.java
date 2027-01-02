package com.lumina.twinstar.client.order;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Field;
import com.lumina.bridge.screen.Page;
import com.lumina.corelib.util.AmountParser;
import com.lumina.twinstar.network.OrderDesk;
import com.lumina.twinstar.order.ItemMark;
import com.lumina.twinstar.order.PlanDeps;
import com.lumina.twinstar.order.PlanView;

import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The plan, top to bottom: the target, what is missing, a filter line, every material once in a grid that never moves, what the selected one is made from,
 * and the buttons. Only what is visible is drawn; lists and dependency walks are worked out when the plan, the filter or the selection changes.
 */
final class PlanPanel {
    /** The picture's size; the panel is as wide as three cards of the grid need. */
    private static final int MAX_W = 460, MAX_H = 270, WIDTH = 232;
    private static final int HEAD_H = 30, FOOT_H = 36, TOOL_H = 14, CARD_H = 22, CARD_MIN_W = 68, CHIP_H = 17, LINE_H = 11, TRACE_LINES = 6, MARK_W = 11, DEEPEST = 12;
    private static final int OK = 0xFF56B4E9, MISSING = 0xFFFF7474, AFFECTED = 0xFFF0A040, SHARED = 0xFFC890FF, SELECTED = 0xFFC4A8FF, RELATED = 0xFF7864B4, CARD = 0xFF12101C,
            CARD_EDGE = 0xFF262238, MISSING_BG = 0xFF2A1018, MISSING_EDGE = 0xFF783040;
    /** A shortage that a loop of patterns causes: a shape, not only a colour. */
    private static final String MINED_SIGN = "⇄";
    private static final int MINED_WRAP = 220;
    private static final String[] FILTERS = {"all", "missing", "related"}, BUTTONS = {"start", "force", "replan", "back"};

    private final Kit kit;
    private final OrderPage page;
    private final PlanClock clock = new PlanClock();
    private final Kit.Scroller gridScroll = new Kit.Scroller(), missingScroll = new Kit.Scroller(), traceScroll = new Kit.Scroller();
    private final Field search, keepBox;
    private final List<Kit.Button> buttons = new ArrayList<>();

    private @Nullable PlanView shown;
    private boolean planning;
    private String error = "", said = "";
    private final Map<Key, ItemMark> marks = new HashMap<>();
    /** as typed; a kept thing without one is kept whole */
    private final Map<Key, String> keep = new HashMap<>();

    // once for a plan
    private final List<Integer> cards = new ArrayList<>();
    private final Map<Key, PlanView.Row> rows = new HashMap<>();
    private final Map<Key, Integer> graphIndex = new HashMap<>();
    private @Nullable PlanDeps deps;
    private BitSet affected = new BitSet();
    // and when the filter or the selection changes
    private final List<Integer> visible = new ArrayList<>();
    private List<PlanDeps.Line> trace = Collections.emptyList();
    private BitSet related = new BitSet();
    private final Set<Integer> folded = new HashSet<>();
    private @Nullable Key selected;
    private int filter;
    private boolean traceOpen;

    private int left, top, w, h;

    PlanPanel(Kit kit, OrderPage page) {
        this.kit = kit;
        this.page = page;
        search = new Field(kit.window, 100, "", t -> true);
        keepBox = new Field(kit.window, 60, "", t -> true);
    }

    // ── what the desk says ──

    void pressed() {
        clock.pressed();
        marks.clear();
        keep.clear();
        selected = null;
        traceOpen = false;
        filter = 0;
        search.text("");
    }

    void planning() {
        planning = true;
        error = "";
        said = "";
        show(null);
    }

    void view(@Nullable PlanView view) {
        planning = false;
        clock.arrived();
        show(view);
    }

    void error(String code) {
        planning = false;
        error = code;
    }

    boolean isPlanning() {
        return planning;
    }

    @Nullable PlanView view() {
        return shown;
    }

    private void show(@Nullable PlanView view) {
        shown = view;
        cards.clear();
        rows.clear();
        graphIndex.clear();
        deps = null;
        affected = new BitSet();
        folded.clear();
        if (view != null) {
            for (int i = 0; i < view.rows().size(); i++)
                if (rows.putIfAbsent(view.rows().get(i).key(), view.rows().get(i)) == null)
                    cards.add(i);
            deps = PlanDeps.of(view.graph());
            Set<Integer> missing = new HashSet<>();
            for (int i = 0; i < view.graph().items().size(); i++) {
                graphIndex.put(view.graph().items().get(i).key(), i);
                if (!view.graph().items().get(i).missing().isEmpty())
                    missing.add(i);
            }
            affected = deps.affected(missing);
        }
        showSelection();        // it stays when the plan is made again
    }

    private void select(Key key) {
        selected = key;
        traceOpen = true;
        folded.clear();
        traceScroll.reset();
        showSelection();
    }

    private void showSelection() {
        Integer item = selected == null ? null : graphIndex.get(selected);
        trace = item == null || deps == null ? Collections.emptyList() : deps.trace(item, folded);
        related = item == null || deps == null ? new BitSet() : deps.related(item);
        if (selected != null)
            keepBox.text(keep.getOrDefault(selected, kit.say("plan.keep.all")));
        showCards();
    }

    private void showCards() {
        visible.clear();
        if (shown == null)
            return;
        String query = search.text().trim().toLowerCase(Locale.ROOT);
        for (int index : cards) {
            PlanView.Row row = shown.rows().get(index);
            boolean show = filter == 1 ? lacks(row) : filter != 2 || isRelated(row.key());
            if (show && !query.isEmpty())
                show = row.key().displayName().toLowerCase(Locale.ROOT).contains(query);
            if (show || row.key().equals(selected))     // what is selected stays in sight
                visible.add(index);
        }
    }

    private static boolean lacks(PlanView.Row row) {
        return !row.missing().isEmpty() || row.missingMachine() != null;
    }

    private boolean isRelated(Key key) {
        Integer item = graphIndex.get(key);
        return item != null && related.get(item);
    }

    private boolean isAffected(Key key) {
        Integer item = graphIndex.get(key);
        return item != null && affected.get(item);
    }

    private ItemMark markOf(Key key) {
        return marks.getOrDefault(key, ItemMark.AUTO);
    }

    private boolean keeping() {
        return selected != null && markOf(selected) == ItemMark.KEEP;
    }

    // ── places ──

    private void place() {
        int all = 24;
        for (String key : BUTTONS)
            all += kit.width(kit.say("plan." + key)) + 8;
        w = Math.min(kit.window.width() - 8, Math.max(WIDTH, all));
        h = Math.min(kit.window.height() - 8, MAX_H);
        left = (kit.window.width() - w) / 2;
        top = (kit.window.height() - h) / 2;
    }

    private int missingColumns() {
        return Math.max(1, (w - 18) / 100);
    }

    private int missingContent() {
        return shown == null ? 0 : (shown.missing().size() + missingColumns() - 1) / missingColumns() * CHIP_H;
    }

    /** Its title and at most two lines of what is missing; one line when nothing is. */
    private int missingH() {
        return missingContent() == 0 ? 14 : 16 + Math.min(2 * CHIP_H, missingContent());
    }

    private int toolY() {
        return top + HEAD_H + missingH() + 1;
    }

    private int gridY() {
        return toolY() + TOOL_H + 1;
    }

    private int traceH() {
        if (!traceOpen || trace.isEmpty())
            return 13;
        int room = top + h - FOOT_H - gridY() - 2 * CARD_H - 17;       // two lines of the grid stay
        return 15 + Math.max(LINE_H, Math.min(Math.min(TRACE_LINES, trace.size()) * LINE_H, room));
    }

    private int traceY() {
        return top + h - FOOT_H - traceH() - 1;
    }

    private int gridH() {
        return traceY() - gridY() - 2;
    }

    private int columns() {
        return Math.max(1, (w - 20) / CARD_MIN_W);
    }

    private int cardW() {
        return (w - 20) / columns();
    }

    private int gridContent() {
        return (visible.size() + columns() - 1) / columns() * CARD_H;
    }

    private int cardX(int card) {
        return left + 7 + card % columns() * cardW();
    }

    private int cardY(int card) {
        return gridY() + card / columns() * CARD_H - gridScroll.offset;
    }

    private int cardAt(double mx, double my) {
        if (shown == null || !Kit.in(mx, my, left + 7, gridY(), columns() * cardW(), gridH()))
            return -1;
        int i = ((int) my - gridY() + gridScroll.offset) / CARD_H * columns() + ((int) mx - left - 7) / cardW();
        return i < visible.size() ? i : -1;
    }

    private boolean onMark(double mx, double my, int card) {
        return Kit.in(mx, my, cardX(card) + cardW() - MARK_W - 4, cardY(card) + 5, MARK_W, 11);
    }

    private int chipW() {
        return (w - 18) / missingColumns();
    }

    private int chipAt(double mx, double my) {
        int y = top + HEAD_H + 14;
        if (missingContent() == 0 || !Kit.in(mx, my, left + 8, y, missingColumns() * chipW(), missingH() - 16))
            return -1;
        int i = ((int) my - y + missingScroll.offset) / CHIP_H * missingColumns() + ((int) mx - left - 8) / chipW();
        return i < shown.missing().size() ? i : -1;
    }

    private int traceAt(double mx, double my) {
        if (!traceOpen || trace.isEmpty() || !Kit.in(mx, my, left + 7, traceY() + 13, w - 20, traceH() - 15))
            return -1;
        int i = ((int) my - traceY() - 13 + traceScroll.offset) / LINE_H;
        return i < trace.size() ? i : -1;
    }

    private int filterX(int i) {
        int x = left + 7;
        for (int f = 0; f < i; f++)
            x += filterW(f) + 3;
        return x;
    }

    private int filterW(int i) {
        return kit.smallWidth(kit.say("plan.filter." + FILTERS[i])) + 12;
    }

    private int searchW() {
        return Math.min(96, left + w - 9 - filterX(FILTERS.length));
    }

    private int targetX() {
        return left + 38 + kit.width("\u00a7l" + kit.say("plan.title")) + 10;
    }

    // ── drawing ──

    void draw(Brush g, int mx, int my) {
        place();
        buttons.clear();
        // a quarter from each corner of the picture: its edges stay whole at any size
        int lw = w / 2, th = h / 2, rw = w - lw, bh = h - th;
        g.picture(Kit.PLAN_PANEL, left, top, lw, th, 0, 0, lw, th, MAX_W, MAX_H);
        g.picture(Kit.PLAN_PANEL, left + lw, top, rw, th, MAX_W - rw, 0, rw, th, MAX_W, MAX_H);
        g.picture(Kit.PLAN_PANEL, left, top + th, lw, bh, 0, MAX_H - bh, lw, bh, MAX_W, MAX_H);
        g.picture(Kit.PLAN_PANEL, left + lw, top + th, rw, bh, MAX_W - rw, MAX_H - bh, rw, bh, MAX_W, MAX_H);
        Kit.star(g, left + 3, top);
        page.title(g, kit.say("plan.title"), left + 38, top + 12);
        int right = left + w - 6;
        buttons.add(kit.icon(g, Icons.BACK, right - 16, top + 8, 3, 4, mx, my, () -> page.ask(OrderDesk.BACK)));
        if (shown != null) {
            Kit.Button graph = kit.icon(g, Icons.TREE, right - 35, top + 8, 3, 3, mx, my, page::graph);
            graph.tip = List.of(kit.say("graph.open"));
            buttons.add(graph);
            int tx = targetX();
            g.key(shown.target(), tx, top + 8, 16);
            kit.small(g, "×" + Kit.brief(shown.amount(), shown.target()), tx + 18, top + 13, Kit.TEXT, left + w - 45 - tx - 18);
        }
        footer(g, right, mx, my);
        missing(g, mx, my);
        if (shown == null)
            return;
        tools(g, mx, my);
        grid(g, mx, my);
        trace(g, mx, my);
        stats(g);
        clock.drawn(shown);
        List<String> tip = tip(mx, my);
        if (!tip.isEmpty())
            g.tip(tip, mx, my);
    }

    private void footer(Brush g, int right, int mx, int my) {
        int y = top + h - FOOT_H + 14, x = right;
        boolean fits = shown != null && shown.fits();
        for (String key : BUTTONS) {
            String caption = kit.say("plan." + key);
            int wide = kit.width(caption) + 8;
            x -= wide;
            boolean force = key.equals("force");
            if (!force || fits && !shown.complete() && shown.patterns() > 0) {
                Kit.Button made = kit.button(g, caption, x, y, wide, 18, switch (key) {
                    case "start" -> fits && shown.complete();
                    case "replan" -> !planning;
                    default -> true;
                }, mx, my, switch (key) {
                    case "start" -> () -> page.ask(OrderDesk.START);
                    case "force" -> () -> page.ask(OrderDesk.FORCE);
                    case "replan" -> this::replan;
                    default -> page::edit;
                });
                if (force)
                    made.tip = List.of(Kit.tint(Kit.DIM, kit.say("plan.force.tooltip")), Kit.tint(AFFECTED, kit.say("plan.force.risk")));
                buttons.add(made);
            }
            x -= 3;
        }
    }

    private void replan() {
        clock.pressed();
        page.ask(OrderDesk.AGAIN);
    }

    /** What is missing, above everything and whatever the filter; or one line saying how the plan stands. */
    private void missing(Brush g, int mx, int my) {
        int x = left + 6, y = top + HEAD_H, wide = w - 12, color = MISSING;
        String text, shape = "▲";
        if (!error.isEmpty())
            text = kit.error(error);
        else if (shown == null) {
            shape = "…";
            color = SHARED;
            text = kit.say("plan.planning");
        } else if (!shown.fits())
            text = kit.error("cpu_too_small");
        else if (!shown.missing().isEmpty()) {
            long machines = shown.missing().stream().filter(PlanView.Missing::machine).count(), materials = shown.missing().size() - machines;
            text = machines == 0 ? kit.say("plan.missing_title", materials) : materials == 0 ? kit.say("plan.missing_machines_title", machines)
                    : kit.say("plan.missing_both_title", materials, machines);
        } else {
            shape = "✔";
            color = OK;
            text = kit.say(shown.complete() ? "plan.complete" : "plan.less");
        }
        boolean list = missingContent() > 0;
        int end = x + wide;
        if (list) {
            Kit.tile(g, Kit.INSET_MISSING, x, y, wide, missingH(), 5);
            String caption = kit.say("plan.bookmark");
            int bw = kit.smallWidth(caption) + 8;
            end = left + w - 6 - bw;
            Kit.Button made = kit.button(g, "", end, y + 1, bw, 11, true, mx, my, this::bookmark);
            made.tip = List.of(kit.say("plan.bookmark.button"));
            buttons.add(made);
            kit.small(g, caption, end + 4, y + 3, Kit.TEXT, bw);
            end -= 4;
        }
        kit.small(g, shape + " " + (said.isEmpty() ? text : said), x + 5, y + 3, color, end - x - 8);
        if (!list)
            return;
        int cy = y + 14, viewH = missingH() - 16, content = missingContent();
        missingScroll.clamp(content, viewH);
        g.clip(x, cy, x + wide, cy + viewH);
        int hovered = chipAt(mx, my);
        for (int i = missingScroll.offset / CHIP_H * missingColumns(); i < shown.missing().size(); i++) {
            int px = x + 2 + i % missingColumns() * chipW(), py = cy + i / missingColumns() * CHIP_H - missingScroll.offset;
            if (py > cy + viewH)
                break;
            PlanView.Missing m = shown.missing().get(i);
            Kit.box(g, px + 1, py, chipW() - 3, CHIP_H - 1, MISSING_BG, i == hovered ? SELECTED : MISSING_EDGE);
            g.key(m.key(), px + 2, py, 16);
            String amount = m.machine() ? kit.say("plan.machine") : (m.loop().isEmpty() ? "" : MINED_SIGN + " ") + kit.say("plan.missing", Kit.brief(m.amount(), m.key()));
            int ax = px + chipW() - 5 - kit.smallWidth(amount);
            kit.small(g, m.key().displayName(), px + 20, py + 5, Kit.TEXT, ax - px - 23);
            kit.small(g, amount, ax, py + 5, MISSING, kit.smallWidth(amount) + 1);
        }
        g.unclip();
        if (content > viewH)
            missingScroll.draw(g, x + wide - 4, cy, 3, viewH, content, viewH);
    }

    private void tools(Brush g, int mx, int my) {
        int y = toolY();
        for (int i = 0; i < FILTERS.length; i++) {
            boolean hot = Kit.in(mx, my, filterX(i), y, filterW(i), TOOL_H - 2);
            Kit.box(g, filterX(i), y, filterW(i), TOOL_H - 2, i == filter ? 0xFF2C2642 : CARD, i == filter ? SELECTED : hot ? Kit.HOVER_EDGE : CARD_EDGE);
            kit.small(g, kit.say("plan.filter." + FILTERS[i]), filterX(i) + 6, y + 3, i == filter ? Kit.TEXT : Kit.DIM, filterW(i) - 8);
        }
        int sx = left + w - 6 - searchW();
        Kit.box(g, sx, y, searchW(), TOOL_H - 2, Kit.FIELD, search.isFocused() ? Kit.HOVER_EDGE : Kit.EDGE);
        if (search.text().isEmpty() && !search.isFocused())
            kit.small(g, kit.say("plan.search"), sx + 4, y + 3, Kit.DIM, searchW() - 8);
        else
            search.draw(g, sx + 3, y + 2, searchW() - 6);
    }

    private void grid(Brush g, int mx, int my) {
        int y = gridY(), high = gridH(), content = gridContent();
        gridScroll.clamp(content, high);
        g.clip(left + 6, y, left + w - 6, y + high);
        int hovered = cardAt(mx, my);
        for (int i = gridScroll.offset / CARD_H * columns(); i < visible.size() && cardY(i) < y + high; i++)
            card(g, i, i == hovered, mx, my);
        g.unclip();
        gridScroll.draw(g, left + w - 10, y, 4, high, content, high);
    }

    private void card(Brush g, int card, boolean hot, int mx, int my) {
        PlanView.Row row = shown.rows().get(visible.get(card));
        int x = cardX(card), y = cardY(card), wide = cardW() - 2;
        boolean isSelected = row.key().equals(selected), isRelated = isRelated(row.key());
        Kit.box(g, x, y, wide, CARD_H - 2, lacks(row) ? MISSING_BG : CARD,
                isSelected ? SELECTED : hot ? Kit.HOVER_EDGE : isRelated ? RELATED : lacks(row) ? MISSING_EDGE : CARD_EDGE);
        if (isSelected)     // bright corners: told by shape too
            for (int cx : new int[]{x, x + wide - 4}) {
                g.fill(cx, y, 4, 2, SELECTED);
                g.fill(cx, y + CARD_H - 4, 4, 2, SELECTED);
            }
        g.key(row.key(), x + 2, y + 2, 16);
        boolean markable = row.depth() > 0;
        int room = wide - 22 - (markable ? MARK_W + 4 : 2);
        // numbers and signs only: the name and the words are in the tooltip
        kit.small(g, Kit.brief(row.amount(), row.key()), x + 21, y + 3, Kit.TEXT, room);
        kit.small(g, sign(row), x + 21, y + 11, room);
        if (markable)
            mark(g, row.key(), x + wide - MARK_W - 2, y + 5, mx, my);
        if (selected != null && !isRelated && !isSelected && !lacks(row))      // the rest steps back
            g.fill(x + 1, y + 1, wide - 2, CARD_H - 4, 0x60060509);
    }

    /** ▲ for a plain shortage; ⇄ when it is short only because its patterns go round a loop. */
    private static String missingSign(PlanView.Row row) {
        return row.mined() ? MINED_SIGN : "▲";
    }

    /** A sign of its own for each, so that colour never is the only one; with words in the trace. */
    private List<Kit.Bit> sign(PlanView.Row row) {
        List<Kit.Bit> bits = new ArrayList<>();
        if (!row.missing().isEmpty())
            bits.add(new Kit.Bit(missingSign(row) + " " + Kit.brief(row.missing(), row.key()), MISSING));
        else if (row.missingMachine() != null)
            bits.add(new Kit.Bit("▲ ?", MISSING));
        else {
            if (isAffected(row.key()))
                bits.add(new Kit.Bit("◇ ", AFFECTED));
            bits.add(!row.runs().isEmpty() ? new Kit.Bit("↻ " + Kit.brief(row.runs(), null), Kit.CRAFT) : row.infinite() ? new Kit.Bit("∞", Kit.GOOD)
                    : new Kit.Bit("■ " + Kit.brief(row.stock(), row.key()), Kit.DIM));
        }
        return bits;
    }

    private List<Kit.Bit> state(PlanView.Row row) {
        List<Kit.Bit> bits = new ArrayList<>();
        if (!row.missing().isEmpty())
            bits.add(new Kit.Bit(missingSign(row) + kit.say("plan.missing", Kit.brief(row.missing(), row.key())), MISSING));
        else if (row.missingMachine() != null)
            bits.add(new Kit.Bit("▲" + kit.say("plan.machine"), MISSING));
        else {
            if (isAffected(row.key()))
                bits.add(new Kit.Bit("◇", AFFECTED));
            bits.add(!row.runs().isEmpty() ? new Kit.Bit(kit.say("plan.runs", Kit.brief(row.runs(), null)), Kit.CRAFT)
                    : row.infinite() ? new Kit.Bit("∞ " + kit.say("plan.infinite"), Kit.GOOD) : new Kit.Bit(kit.say("plan.stock", Kit.brief(row.stock(), row.key())), Kit.DIM));
        }
        return bits;
    }

    private void mark(Brush g, Key key, int x, int y, int mx, int my) {
        ItemMark mark = markOf(key);
        Kit.box(g, x, y, MARK_W, 11, 0xFF1E1C2C, Kit.in(mx, my, x, y, MARK_W, 11) ? Kit.HOVER_EDGE : Kit.EDGE);
        Icons.draw(g, Icons.pixelsOf(mark), x + 2, y + 2, switch (mark) {
            case AUTO -> Kit.DIM;
            case AVOID -> Kit.AVOID;
            case FREE -> Kit.GOOD;
            case KEEP -> Kit.KEEP;
        });
    }

    private void trace(Brush g, int mx, int my) {
        int x = left + 6, y = traceY(), wide = w - 12;
        Kit.tile(g, Kit.INSET, x, y, wide, traceH(), 5);
        boolean open = traceOpen && !trace.isEmpty();
        String head = (open ? "▼ " : "▶ ") + kit.say("plan.trace");
        kit.small(g, head, x + 5, y + 3, Kit.TITLE, 120);
        int from = x + 12 + kit.smallWidth(head);
        kit.small(g, selected == null ? kit.say("plan.trace.hint") : kit.say("plan.trace.selected", selected.displayName()), from, y + 3, Kit.DIM, x + wide - from - (keeping() ? 106 : 6));
        if (keeping()) {
            String label = kit.say("plan.keep");
            kit.small(g, label, x + wide - 68 - kit.smallWidth(label), y + 3, Kit.KEEP, 40);
            Kit.box(g, x + wide - 66, y + 1, 62, 11, Kit.FIELD, Kit.KEEP);
            keepBox.draw(g, x + wide - 64, y + 3, 58);
        }
        if (!open)
            return;
        int first = y + 13, high = traceH() - 15, content = trace.size() * LINE_H, stateX = x + wide - 72, amountX = stateX - 36;
        traceScroll.clamp(content, high);
        g.clip(x, first, x + wide, first + high);
        int hovered = traceAt(mx, my);
        for (int i = traceScroll.offset / LINE_H; i < trace.size(); i++) {
            int ly = first + i * LINE_H - traceScroll.offset;
            if (ly >= first + high)
                break;
            PlanDeps.Line line = trace.get(i);
            var item = shown.graph().items().get(line.item());
            if (i == hovered)
                g.fill(x + 2, ly, wide - 10, LINE_H, 0xFF1C1830);
            int depth = Math.min(line.depth(), DEEPEST), ix = x + 6 + depth * 9;
            if (depth > 0) {
                g.fill(ix - 6, ly, 1, line.last() ? 6 : LINE_H, RELATED);
                g.fill(ix - 6, ly + 5, 5, 1, RELATED);
            }
            if (line.parent())
                g.text(folded.contains(line.item()) ? "+" : "-", ix, ly + 2, SELECTED);
            g.key(item.key(), ix + 7, ly + 1, 9.6);
            kit.small(g, item.key().displayName(), ix + 20, ly + 2, Kit.TEXT, amountX - ix - 24);
            kit.small(g, "×" + Kit.brief(item.used(), item.key()), amountX, ly + 2, Kit.TEXT, 34);
            PlanView.Row row = rows.get(item.key());
            kit.small(g, line.shared() ? List.of(new Kit.Bit("↑ " + kit.say("plan.shared"), SHARED)) : row == null ? List.of() : state(row), stateX, ly + 2, 64);
        }
        g.unclip();
        traceScroll.draw(g, x + wide - 6, first, 3, high, content, high);
    }

    private void stats(Brush g) {
        int x = left + 8, y = top + h - FOOT_H + 4;
        String time = clock.line(kit, shown);
        int timeX = left + w - 8 - kit.smallWidth(time);
        kit.small(g, kit.say("plan.capacity", Kit.brief(shown.usage(), null), Kit.limit(shown.freeCapacity())), x, y, shown.fits() ? Kit.TEXT : MISSING, timeX - x - 4);
        kit.small(g, time, timeX, y, Kit.DIM, left + w - 8 - timeX + 1);
    }

    // ── tooltips ──

    private List<String> tip(int mx, int my) {
        List<String> lines = new ArrayList<>();
        int i = cardAt(mx, my);
        if (i >= 0) {
            PlanView.Row row = shown.rows().get(visible.get(i));
            if (row.depth() > 0 && onMark(mx, my, i)) {
                lines.add(kit.say("plan.mark." + markOf(row.key()).name().toLowerCase(Locale.ROOT) + ".tooltip"));
                lines.add(Kit.tint(Kit.DIM, kit.say("plan.mark.click")));
                return lines;
            }
            lines.addAll(kit.rowTip(row));
            lines.addAll(mined(row.key()));
            if (isAffected(row.key()))
                lines.add(Kit.tint(AFFECTED, "◇ " + kit.say("plan.affected")));
        } else if ((i = chipAt(mx, my)) >= 0) {
            PlanView.Missing m = shown.missing().get(i);
            lines.add(m.key().displayName());
            lines.add(Kit.tint(MISSING, m.machine() ? kit.say("plan.machine.tooltip") : kit.say("plan.missing", Kit.full(m.amount(), m.key()))));
            lines.addAll(mined(m.key()));
        } else if ((i = traceAt(mx, my)) >= 0) {
            PlanView.Row row = rows.get(shown.graph().items().get(trace.get(i).item()).key());
            if (row != null) {
                lines.addAll(kit.rowTip(row));
                lines.addAll(mined(row.key()));
            }
        } else if (Kit.in(mx, my, targetX(), top + 8, left + w - 45 - targetX(), 16) || Kit.in(mx, my, left + 8, top + h - FOOT_H, w - 16, 13)) {
            lines.add(shown.target().displayName());
            lines.add("×" + Kit.full(shown.amount(), shown.target()));
            lines.add(kit.say("plan.capacity.tooltip", Kit.full(shown.usage(), null), shown.freeCapacity().isEmpty() ? "∞" : Kit.full(shown.freeCapacity(), null)));
            lines.add(kit.say("plan.patterns", shown.patterns()));
            lines.add(kit.say("plan.parallel", Kit.limit(shown.parallel())));
            lines.addAll(clock.steps(kit, shown));
        }
        for (Kit.Button each : buttons)
            if (each.has(mx, my))
                lines.addAll(each.tip);
        return lines;
    }

    /** Why a thing with patterns is missing as itself: the loop they turn it round, in order and closed, so that the player sees which to change. */
    private List<String> mined(Key key) {
        List<Key> loop = Collections.emptyList();
        for (PlanView.Missing m : shown.missing())
            if (m.key().equals(key) && !m.machine())
                loop = m.loop();
        if (loop.isEmpty())
            return Collections.emptyList();
        List<String> lines = new ArrayList<>(), names = new ArrayList<>();
        lines.add(Kit.tint(Kit.LOOP, MINED_SIGN + " " + kit.say("plan.mined")));
        loop.forEach(k -> names.add(k.displayName()));
        if (loop.size() >= PlanView.Missing.MAX_LOOP)
            names.add("…");
        names.add(loop.get(0).displayName());
        String line = kit.say("plan.mined.loop");
        for (int i = 0; i < names.size(); i++) {
            String part = (i == 0 ? "" : " → ") + names.get(i);
            if (i > 0 && kit.width(line) + kit.width(part) > MINED_WRAP) {
                lines.add(Kit.tint(Kit.LOOP, line));
                line = "  ";
            }
            line += part;
        }
        lines.add(Kit.tint(Kit.LOOP, line));
        lines.add(Kit.tint(Kit.DIM, kit.say("plan.mined.hint")));
        return lines;
    }

    private void bookmark() {
        Set<Key> keys = new LinkedHashSet<>();
        shown.missing().forEach(m -> keys.add(m.key()));
        int added = kit.window.bookmark(keys);
        said = added < 0 ? kit.say("plan.bookmark.unavailable") : added == 0 ? kit.say("plan.bookmark.none") : kit.say("plan.bookmark.done", added, keys.size());
    }

    // ── the mouse and the keys ──

    private void reveal(Key key) {
        for (int i = 0; i < visible.size(); i++)
            if (shown.rows().get(visible.get(i)).key().equals(key)) {
                gridScroll.offset = i / columns() * CARD_H;
                gridScroll.clamp(gridContent(), gridH());
                return;
            }
    }

    private void focus(@Nullable Field on) {
        search.focus(on == search);
        keepBox.focus(on == keepBox);
        kit.window.typing(on != null);
    }

    void pressed(double mx, double my, int button) {
        if (button != 0)
            return;
        for (Kit.Button each : new ArrayList<>(buttons))
            if (each.active && each.has(mx, my)) {
                focus(null);
                each.does.run();
                return;
            }
        if (shown == null || gridScroll.press(mx, my) || missingScroll.press(mx, my) || traceScroll.press(mx, my))
            return;
        boolean onSearch = Kit.in(mx, my, left + w - 6 - searchW(), toolY(), searchW(), TOOL_H - 2), onKeep = keeping() && Kit.in(mx, my, left + w - 72, traceY() + 1, 62, 11);
        focus(onSearch ? search : onKeep ? keepBox : null);
        if (onSearch || onKeep) {
            if (onSearch)
                search.pressedAt(mx - (left + w - 3 - searchW()));
            else
                keepBox.text(keepBox.text());
            return;
        }
        for (int i = 0; i < FILTERS.length; i++)
            if (Kit.in(mx, my, filterX(i), toolY(), filterW(i), TOOL_H - 2)) {
                filter = i;
                gridScroll.reset();
                showCards();
                return;
            }
        int i = cardAt(mx, my);
        if (i >= 0) {
            PlanView.Row row = shown.rows().get(visible.get(i));
            if (row.depth() > 0 && onMark(mx, my, i))
                mark(visible.get(i), row.key(), markOf(row.key()).next(), "");
            else
                select(row.key());
            return;
        }
        i = chipAt(mx, my);
        if (i >= 0) {
            PlanView.Missing m = shown.missing().get(i);
            // a missing machine selects the first thing it should have made
            for (int index : cards) {
                PlanView.Row row = shown.rows().get(index);
                if (m.key().equals(m.machine() ? row.missingMachine() : row.key())) {
                    select(row.key());
                    reveal(row.key());
                    return;
                }
            }
            return;
        }
        if (!trace.isEmpty() && Kit.in(mx, my, left + 6, traceY(), 80, 13)) {
            traceOpen = !traceOpen;
            return;
        }
        i = traceAt(mx, my);
        if (i < 0)
            return;
        PlanDeps.Line line = trace.get(i);
        int ix = left + 12 + Math.min(line.depth(), DEEPEST) * 9;
        if (line.parent() && mx >= ix - 2 && mx < ix + 7) {
            if (!folded.remove(line.item()))
                folded.add(line.item());
            trace = deps.trace(graphIndex.get(selected), folded);
        } else
            reveal(shown.graph().items().get(line.item()).key());
    }

    private void mark(int row, Key key, ItemMark mark, String kept) {
        marks.put(key, mark);
        if (mark == ItemMark.KEEP && !kept.isEmpty())
            keep.put(key, kept);
        else
            keep.remove(key);
        clock.pressed();
        kit.window.tell(page.asked(OrderDesk.MARK).putInt(OrderDesk.ROW, row).putInt(OrderDesk.MARK, mark.ordinal()).putString(OrderDesk.KEEP, kept));
    }

    void dragged(double my) {
        if (!gridScroll.drag(my) && !missingScroll.drag(my))
            traceScroll.drag(my);
    }

    void released() {
        gridScroll.release();
        missingScroll.release();
        traceScroll.release();
    }

    void wheel(double mx, double my, double up) {
        if (shown == null)
            return;
        if (Kit.in(mx, my, left, gridY(), w, gridH()))
            gridScroll.wheel(up, gridContent(), gridH(), CARD_H);
        else if (Kit.in(mx, my, left, top + HEAD_H, w, missingH()))
            missingScroll.wheel(up, missingContent(), missingH() - 16, CHIP_H);
        else if (Kit.in(mx, my, left, traceY(), w, traceH()))
            traceScroll.wheel(up, trace.size() * LINE_H, traceH() - 15, LINE_H);
    }

    /** As it was typed; what is no number ("all", nothing) keeps it whole. */
    private void keep() {
        if (shown == null || selected == null)
            return;
        BigDecimal v = AmountParser.parse(keepBox.text());
        for (int index : cards)
            if (shown.rows().get(index).key().equals(selected)) {
                mark(index, selected, ItemMark.KEEP, v == null || v.signum() < 0 ? "" : keepBox.text());
                return;
            }
    }

    void pressed(Page.Press key) {
        if (key == Page.Press.ENTER) {
            if (keepBox.isFocused())
                keep();
            else if (!search.isFocused() && shown != null && shown.complete() && shown.fits())
                page.ask(OrderDesk.START);
        } else if (search.isFocused()) {
            search.pressed(key);
            searched();
        } else if (keepBox.isFocused())
            keepBox.pressed(key);
    }

    void typed(String text) {
        if (search.isFocused()) {
            search.typed(text);
            searched();
        } else if (keepBox.isFocused())
            keepBox.typed(text);
    }

    private void searched() {
        gridScroll.reset();
        showCards();
    }
}
