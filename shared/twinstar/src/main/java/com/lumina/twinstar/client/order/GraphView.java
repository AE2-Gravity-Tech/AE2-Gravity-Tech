package com.lumina.twinstar.client.order;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.twinstar.order.PlanGraph;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A full-screen crafting graph (the plan's, the theory viewer's): drag to move, wheel to zoom
 * around the mouse, click a loop to unfold it and its frame's title to fold it again. Subclasses
 * give the graph, the texts, colours, marks and tooltips, and may draw panels over it.
 * <p>
 * A common material has no lines: hovering a label of it (or its box) shows them, a click keeps them.
 * <p>
 * States are never told by red vs green alone: something missing has a thick orange frame and a
 * "!" tab, an infinite source an ∞ tab, an item that can be opened a +/− tab.
 */
abstract class GraphView {
    protected static final int BAR_H = 22, BUTTON_W = 40;
    private static final int BACKGROUND = 0xFF07070C, GRID = 0xFF16152A, BAR = 0xF00E0D18, BAR_LINE = 0xFF2E2A48;
    protected static final int BOX = 0xFF14121F, RECIPE_BOX = 0xFF1A1830, PANEL = 0xF0100F1A, PANEL_LINE = 0xFF3A3458;
    private static final int LOOP_BOX = 0xFF201430, FRAME = 0x40281C40;
    private static final int LINE = 0xFF4A4670, LINE_HOT = 0xFFB4A6FF;
    protected static final int RECIPE_LINE = 0xFF5C64A8, BEST = 0xFFD6CCFF;
    private static final float MIN_ZOOM = 0.02f, MAX_ZOOM = 3f;
    /** below this zoom boxes are plain coloured blocks and lines straight (thousands of boxes stay smooth) */
    private static final float DETAIL_ZOOM = 0.7f, FAR_ZOOM = 0.12f;
    /** far away: icons kept this many at most, names only for the tops of the parts */
    private static final int LANDMARKS = 500, LANDMARK = 18;
    private static final int LINE_STRONG = 0xFFA89CF0, LINE_FAR = 0xFF3E3868;
    /** colours told apart without red/green: orange = a problem, blue = from the network, violet = made */
    protected static final int MISSING = 0xFFFF9A3C, MISSING_LINE = 0xFF9A6030, FROM_STOCK = 0xFF5AB4FF, MADE = 0xFFB48CFF;

    /** Marks hung on a box's top right corner; OPEN / CLOSE: the recipes that make the item. */
    protected enum Tab { MISSING, INFINITE, OPEN, CLOSE, LOADING }

    /** Buttons outside an item's box: over it what it goes into, under it how it is made, as its lines go. */
    protected enum Side { USES, RECIPES }

    protected final Kit kit;
    protected int width, height;

    protected @Nullable GraphLayout layout;
    private final Set<Integer> unfolded = new HashSet<>();
    private float panX, panY, zoom = 1;
    private boolean pressing, dragging;
    /** the common material whose lines stay shown (a clicked label), −1: none */
    private int pinned = -1;
    private double dragged;
    private final Runnable back;

    protected GraphView(Kit kit, Runnable back) {
        this.kit = kit;
        this.back = back;
    }

    /** this frame: the screen in the graph's units, and far away the line pieces already drawn */
    private double seenLeft, seenTop, seenRight, seenBottom;
    private final Set<Long> drawnPieces = new HashSet<>();

    // ── what subclasses give ──

    protected abstract String title();

    /** Shown when there is no graph. */
    protected abstract String emptyText();

    protected abstract String itemText(int item);

    protected abstract int itemTextColor(int item);

    protected abstract int itemFrame(int item);

    protected abstract List<Tab> itemTabs(int item);

    /** The +/- tab of an item was clicked (the view keeps its place). */
    protected void tabClicked(int item, Tab tab) {
    }

    /** How many recipes the button on that side of an item is for; 0: no button. */
    protected int sideCount(int item, Side side) {
        return 0;
    }

    /** Whether those are shown: the button puts them away then. */
    protected boolean sideOpen(int item, Side side) {
        return false;
    }

    protected void sideClicked(int item, Side side) {
    }

    protected List<String> sideTooltip(int item, Side side) {
        return List.of();
    }

    /** The picture in a recipe's box; null for none. */
    protected @Nullable Key recipeIcon(int recipe) {
        return layout == null ? null : layout.graph.recipes().get(recipe).machine();
    }

    /** What is in the layout's way to be very wide goes on in further rows. */
    protected boolean wraps() {
        return false;
    }

    /** The side of a recipe's picture; 0: it has none. */
    protected int recipeIconSize(PlanGraph graph, int recipe) {
        return graph.recipes().get(recipe).machine() == null ? 0 : 8;
    }

    /** A recipe's picture, at its place in its box. */
    protected void drawRecipeIcon(Brush g, int recipe, int x, int y, int size) {
        Key icon = recipeIcon(recipe);
        if (icon != null)
            g.key(icon, x, y, size);
    }

    protected abstract String recipeText(int recipe);

    protected abstract int recipeTextColor(int recipe);

    /** A recipe drawn with a bright double frame (the engine's choice). */
    protected boolean recipeBest(int recipe) {
        return false;
    }

    protected boolean recipeMissing(int recipe) {
        return false;
    }

    protected boolean itemMissing(int item) {
        return itemTabs(item).contains(Tab.MISSING);
    }

    protected abstract List<String> itemTooltip(int item);

    protected abstract List<String> recipeTooltip(int recipe);

    protected abstract List<String> loopTooltip(int loop, List<Integer> items, int recipes);

    /** Everything leads to item 0 (a plan, one part of the theory map); otherwise many tops, parts side by side. */
    protected boolean oneTarget() {
        return true;
    }

    /** A line drawn thick and bright (the engine's recommended route). */
    protected boolean edgeStrong(GraphLayout.Edge edge) {
        return false;
    }

    /** A switch of the subclass's own on the bar: its text, null for none. */
    protected @Nullable String barSwitch() {
        return null;
    }

    protected void barSwitched() {
    }

    /** False: common materials keep their lines even with labels chosen. */
    protected boolean labelsAllowed() {
        return true;
    }

    /** A click on an item box (not a drag). */
    protected void itemClicked(int item) {
    }

    /** Width kept free on the right (a side panel) when fitting the graph. */
    protected int rightPanelWidth() {
        return 0;
    }

    /** Drawn over the graph, under the bar and tooltips. */
    protected void drawOverlay(Brush g, int mx, int my) {
    }

    /** True when the overlay takes the point (no graph hover or drag there). */
    protected boolean overlayContains(double mx, double my) {
        return false;
    }

    protected boolean overlayClicked(double mx, double my, int button) {
        return false;
    }

    protected boolean overlayScrolled(double mx, double my, double amount) {
        return false;
    }

    /** The bar's text right of the title (status); null for the hint. */
    protected @Nullable String barStatus() {
        return null;
    }

    protected int barStatusColor() {
        return Kit.DIM;
    }

    /** Toggle buttons drawn in the bar right of the status text; empty when there are none. */
    protected List<String> barFilters() {
        return List.of();
    }

    protected boolean barFilterOn(int filter) {
        return false;
    }

    protected void barFilterClicked(int filter) {
    }

    /** Each filter button's left end and width, left to right. */
    private List<int[]> filterButtons(List<String> filters) {
        int end = (switchButton() != null ? switchButton()[0] : styleButton()[0]) - 8;
        List<int[]> at = new ArrayList<>(filters.size());
        for (int i = filters.size() - 1; i >= 0; i--) {
            int w = kit.width(filters.get(i)) + 10;
            end -= w;
            at.add(0, new int[]{end, w});
            end -= 3;
        }
        return at;
    }

    // ── graph ──

    /**
     * Shows a graph. {@code sameGraph}: the same things again (newer data), so open loops stay open
     * and the view stays where it is; otherwise loops fold and the view fits the new graph.
     */
    protected void setGraph(@Nullable PlanGraph graph, boolean sameGraph) {
        if (!sameGraph) {
            unfolded.clear();
            pinned = -1;
        }
        if (graph == null) {
            layout = null;
            return;
        }
        unfolded.removeIf(l -> l >= graph.loops().size());
        layout = lay(graph);
        if (!sameGraph)
            fit();
    }

    private GraphLayout lay(PlanGraph graph) {
        GraphLayout.Style style = GraphStyle.get();
        if (style == GraphLayout.Style.LABELS && !labelsAllowed())
            style = GraphLayout.Style.SQUARE;
        return new GraphLayout(graph, unfolded, oneTarget(), labels(graph), kit::width, style);
    }

    /** The subclass's switch, left of the line style: its left end and width; null when there is none. */
    private int @Nullable [] switchButton() {
        String text = barSwitch();
        if (text == null)
            return null;
        int w = kit.width(text) + 12;
        return new int[]{styleButton()[0] - 4 - w, w};
    }

    /** The bar's button for how lines go: its left end and width. */
    private int[] styleButton() {
        int w = kit.width(GraphStyle.name(kit)) + 12;
        return new int[]{width - BUTTON_W - 8 - w, w};
    }

    private void nextStyle() {
        GraphStyle.next();
        if (layout != null) {
            pinned = -1;
            layout = lay(layout.graph);
            fit();
        }
    }

    private GraphLayout.Labels labels(PlanGraph graph) {
        return new GraphLayout.Labels() {
            @Override
            public String itemText(int item) {
                return GraphView.this.itemText(item);
            }

            @Override
            public String recipeText(int recipe) {
                return GraphView.this.recipeText(recipe);
            }

            @Override
            public int recipeIcon(int recipe) {
                return recipeIconSize(graph, recipe);
            }

            @Override
            public boolean wraps() {
                return GraphView.this.wraps();
            }
        };
    }

    public void resize(int width, int height) {
        boolean first = this.width == 0;
        this.width = width;
        this.height = height;
        if (first)
            fit();
    }

    /** What lies over the graph at its upper and lower edge: fitting keeps clear of it. */
    protected int topRoom() {
        return 0;
    }

    protected int bottomRoom() {
        return 0;
    }

    /** Shows the whole graph, at most a little larger than 1:1. */
    protected void fit() {
        if (layout == null || width == 0)
            return;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (GraphLayout.Node n : layout.nodes) {
            minX = Math.min(minX, n.x);
            minY = Math.min(minY, n.y);
            maxX = Math.max(maxX, n.x + n.w);
            maxY = Math.max(maxY, n.y + n.h);
        }
        if (minX > maxX)
            return;
        float availW = width - rightPanelWidth(), availH = height - BAR_H - topRoom() - bottomRoom();
        zoom = clamp(Math.min((availW - 40f) / Math.max(1, maxX - minX), (availH - (topRoom() > 0 ? 24f : 40f)) / Math.max(1, maxY - minY)), MIN_ZOOM, 1.5f);
        panX = availW / 2f - (minX + maxX) / 2f * zoom;
        panY = BAR_H + topRoom() + availH / 2f - (minY + maxY) / 2f * zoom;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private double worldX(double sx) {
        return (sx - panX) / zoom;
    }

    private double worldY(double sy) {
        return (sy - panY) / zoom;
    }

    // ── input ──

    public boolean mouseClicked(double mx, double my, int button) {
        if (my < BAR_H) {
            if (button != 0)
                return true;
            if (mx < BAR_H)
                back.run();
            else if (mx >= width - BUTTON_W - 4 && mx < width - 4)
                fit();
            else if (mx >= styleButton()[0] && mx < styleButton()[0] + styleButton()[1])
                nextStyle();
            else if (switchButton() != null && mx >= switchButton()[0] && mx < switchButton()[0] + switchButton()[1])
                barSwitched();
            else {
                List<int[]> filters = filterButtons(barFilters());
                for (int i = 0; i < filters.size(); i++)
                    if (mx >= filters.get(i)[0] && mx < filters.get(i)[0] + filters.get(i)[1]) {
                        barFilterClicked(i);
                        break;
                    }
            }
            return true;
        }
        if (overlayContains(mx, my))
            return overlayClicked(mx, my, button);
        if (button != 0)
            return false;
        pressing = true;
        dragging = false;
        dragged = 0;
        return true;
    }

    /** An overlay that is being dragged (a movable panel) takes the drag. */
    protected boolean overlayDragged(double dx, double dy) {
        return false;
    }

    /** The button came up: an overlay that took the press ends it. */
    protected boolean overlayReleased(double mx, double my, int button) {
        return false;
    }

    public boolean mouseDragged(int button, double dx, double dy) {
        if (button == 0 && overlayDragged(dx, dy))
            return true;
        if (!pressing || button != 0)
            return false;
        dragged += Math.abs(dx) + Math.abs(dy);
        if (dragged > 3)
            dragging = true;
        if (dragging) {
            panX += (float) dx;
            panY += (float) dy;
        }
        return true;
    }

    public boolean mouseReleased(double mx, double my, int button) {
        if (overlayReleased(mx, my, button))
            return true;
        if (!pressing || button != 0)
            return false;
        pressing = false;
        if (!dragging) {
            GraphLayout.Node mark = landmarkAt(mx, my);
            if (mark != null)
                click(mark.cx(), mark.cy());    // its icon stands for its tiny box
            else
                click(worldX(mx), worldY(my));
        }
        dragging = false;
        return true;
    }

    public boolean mouseScrolled(double mx, double my, double amount) {
        if (overlayContains(mx, my))
            return overlayScrolled(mx, my, amount);
        if (amount == 0 || my < BAR_H)
            return false;
        float next = clamp(zoom * (float) Math.pow(1.15, amount), MIN_ZOOM, MAX_ZOOM);
        panX = (float) (mx - (mx - panX) * next / zoom);
        panY = (float) (my - (my - panY) * next / zoom);
        zoom = next;
        return true;
    }

    /** A folded loop unfolds; an unfolded loop's title folds it (the loop stays where it was); an item is the subclass's. */
    private void click(double wx, double wy) {
        if (layout == null)
            return;
        int tag = tagAt(wx, wy);
        if (tag >= 0) {
            pinned = pinned == tag ? -1 : tag;
            return;
        }
        SideAt side = sideAt(wx, wy);
        if (side != null) {
            keepInPlace(side.item(), () -> sideClicked(side.item(), side.side()));
            return;
        }
        if (layout.all().stream().noneMatch(n -> n.contains(wx, wy)))
            pinned = -1;
        for (GraphLayout.Node n : layout.nodes) {
            if (n.kind != GraphLayout.Kind.LOOP || !n.contains(wx, wy))
                continue;
            if (n.unfolded && wy >= n.y + GraphLayout.FRAME_TITLE_H)
                break;      // inside the frame: the loop's own boxes
            float keepX = n.x * zoom + panX, keepY = n.y * zoom + panY;
            if (n.unfolded)
                unfolded.remove(n.ref);
            else
                unfolded.add(n.ref);
            layout = lay(layout.graph);
            GraphLayout.Node again = layout.loopNode(n.ref);
            panX = keepX - again.x * zoom;
            panY = keepY - again.y * zoom;
            return;
        }
        for (GraphLayout.Node n : layout.all())
            if (n.kind == GraphLayout.Kind.ITEM) {
                Tab tab = tabAt(n, wx, wy);
                if (tab != null) {
                    tabClicked(n.ref, tab);
                    return;
                }
            }
        for (GraphLayout.Node n : layout.all())
            if (n.kind == GraphLayout.Kind.ITEM && n.contains(wx, wy)) {
                itemClicked(n.ref);
                return;
            }
    }

    /** The open/close tab of an item box at this world point, laid out as {@link #tabs} draws them. */
    private @Nullable Tab tabAt(GraphLayout.Node n, double wx, double wy) {
        int x = n.x + n.w - 3;
        for (Tab t : itemTabs(n.ref)) {
            int w = t == Tab.MISSING ? 7 : t == Tab.INFINITE ? 13 : 9;
            x -= w;
            if ((t == Tab.OPEN || t == Tab.CLOSE) && wx >= x && wx < x + w && wy >= n.y - 4 && wy < n.y + 5)
                return t;
            x -= 1;
        }
        return null;
    }

    /** One of the buttons outside an item's box. */
    private record SideAt(int item, Side side) {
    }

    private static final int SIDE_H = 10;

    private String sideText(int item, Side side) {
        int count = sideCount(item, side);
        return count > 99 ? "99+" : String.valueOf(count);
    }

    /** Left end, top and width of the button; null when there is none. */
    private int @Nullable [] sideButton(GraphLayout.Node n, Side side) {
        if (n.kind != GraphLayout.Kind.ITEM || sideCount(n.ref, side) == 0)
            return null;
        int w = 10 + (sideOpen(n.ref, side) ? 6 : kit.width(sideText(n.ref, side)) + 1);
        return new int[]{n.x + (n.w - w) / 2, side == Side.USES ? n.y - SIDE_H + 1 : n.y + n.h - 1, w};
    }

    /** The button at a point of the graph; they are only there when the boxes are drawn in full. */
    private @Nullable SideAt sideAt(double wx, double wy) {
        if (layout == null || zoom < DETAIL_ZOOM)
            return null;
        for (GraphLayout.Node n : layout.all())
            for (Side side : Side.values()) {
                int[] at = sideButton(n, side);
                if (at != null && wx >= at[0] && wx < at[0] + at[2] && wy >= at[1] && wy < at[1] + SIDE_H)
                    return new SideAt(n.ref, side);
            }
        return null;
    }

    /** An arrow the way the recipes appear, and how many there are; a minus once they are shown. */
    private void sides(Brush g, GraphLayout.Node n, @Nullable SideAt under) {
        for (Side side : Side.values()) {
            int[] at = sideButton(n, side);
            if (at == null)
                continue;
            boolean hot = under != null && under.item() == n.ref && under.side() == side;
            int color = hot ? 0xFFFFFFFF : side == Side.USES ? MADE : BEST;
            Kit.span(g, at[0], at[1], at[0] + at[2], at[1] + SIDE_H, color);
            Kit.span(g, at[0] + 1, at[1] + 1, at[0] + at[2] - 1, at[1] + SIDE_H - 1, hot ? 0xFF4E4474 : BOX);
            Icons.draw(g, side == Side.USES ? Icons.UP_ARROW : Icons.DOWN_ARROW, at[0] + 2, at[1] + 2, color);
            if (sideOpen(n.ref, side))
                Icons.draw(g, Icons.MINUS, at[0] + 9, at[1] + 2, color);
            else
                g.text(sideText(n.ref, side), at[0] + 9, at[1] + 1, color);
        }
    }

    /** How far under a box a line to it ends: a button there stays readable. */
    private float endGap(GraphLayout.Node to, float x) {
        int[] at = sideButton(to, Side.RECIPES);
        return at != null && x >= at[0] - 2 && x <= at[0] + at[2] + 2 ? SIDE_H - 1 : 0;
    }

    /** Centres the view on the item at a readable size. */
    protected void focusOn(int item) {
        if (layout == null)
            return;
        GraphLayout.Node n = find(layout, item);
        if (n == null)
            return;
        zoom = Math.max(zoom, 1.2f);
        panX = (width - rightPanelWidth()) / 2f - n.cx() * zoom;
        panY = BAR_H + (height - BAR_H) / 2f - n.cy() * zoom;
    }

    /** Keeps the item's box where it is on the screen across a new layout (after {@code change} runs). */
    protected void keepInPlace(int item, Runnable change) {
        GraphLayout.Node before = layout == null ? null : find(layout, item);
        float sx = before == null ? 0 : before.x * zoom + panX, sy = before == null ? 0 : before.y * zoom + panY;
        change.run();
        GraphLayout.Node after = layout == null ? null : find(layout, item);
        if (before != null && after != null) {
            panX = sx - after.x * zoom;
            panY = sy - after.y * zoom;
        }
    }

    private static @Nullable GraphLayout.Node find(GraphLayout layout, int item) {
        for (GraphLayout.Node n : layout.all())
            if (n.kind == GraphLayout.Kind.ITEM && n.ref == item)
                return n;
        return null;
    }

    // ── drawing ──

    public void render(Brush g, int mx, int my) {
        Kit.span(g, 0, 0, width, height, BACKGROUND);
        grid(g);
        Hovered under = hoverAt(mx, my);
        GraphLayout.Node hover = under == null ? null : under.node();
        boolean frameTitle = under != null && under.frameTitle();
        int tag = hover == null || my < BAR_H ? -1 : tagAt(worldX(mx), worldY(my));
        SideAt side = my < BAR_H || overlayContains(mx, my) ? null : sideAt(worldX(mx), worldY(my));
        // the common material whose lines are shown: the label or box under the mouse, else the kept one
        int lit = tag >= 0 ? tag : hover != null && hover.kind == GraphLayout.Kind.ITEM && layout.common.containsKey(hover.ref)
                ? hover.ref : pinned;

        if (layout != null) {
            // what is on the screen, in world units (with a margin for tabs and labels)
            double vx0 = worldX(-20), vy0 = worldY(BAR_H - 20), vx1 = worldX(width + 20), vy1 = worldY(height + 20);
            boolean detail = zoom >= DETAIL_ZOOM;
            // the graph stays between the bar and the side panel (tabs and icons draw high up)
            g.clip(0, BAR_H, width - rightPanelWidth(), height);
            g.to(panX, panY, zoom);
            for (GraphLayout.Node n : layout.nodes)
                if (n.kind == GraphLayout.Kind.LOOP && n.unfolded && visible(n, vx0, vy0, vx1, vy1))
                    frame(g, n);
            // very far out only the strong lines: a large pack has a hundred thousand of them
            boolean thin = zoom < FAR_ZOOM;
            seenLeft = vx0;
            seenTop = vy0;
            seenRight = vx1;
            seenBottom = vy1;
            drawnPieces.clear();
            // strong and hovered lines over the rest: routed lines run over each other
            for (int pass = 0; pass < 2; pass++)
                for (GraphLayout.Edge e : layout.edges) {
                    boolean on = hover != null && (e.from() == hover || e.to() == hover);
                    boolean strong = edgeStrong(e);
                    if (!detail && !on && layout.isLong(e))
                        continue;       // from afar they would cover everything; the mouse on a box shows its own
                    if ((on || strong) == (pass == 1) && (!thin || strong || on) && visible(e, vx0, vy0, vx1, vy1))
                        edge(g, e, hover, detail);
                }
            if (detail)
                for (GraphLayout.Dot d : layout.dots)
                    if (d.x() >= vx0 && d.x() <= vx1 && d.y() >= vy0 && d.y() <= vy1)
                        Kit.span(g, (int) d.x() - 2, (int) d.y() - 2, (int) d.x() + 2, (int) d.y() + 2,
                                d.from() == hover ? LINE_HOT : LINE_STRONG);
            for (GraphLayout.Node n : layout.all())
                if (!(n.kind == GraphLayout.Kind.LOOP && n.unfolded) && visible(n, vx0, vy0, vx1, vy1)) {
                    if (detail)
                        box(g, n);
                    else
                        block(g, n);
                }
            if (detail)     // over the lines and the boxes
                for (GraphLayout.Node n : layout.all())
                    if (visible(n, vx0, vy0, vx1, vy1))
                        sides(g, n, side);
            if (lit >= 0 && layout.common.containsKey(lit))
                commonLines(g, lit);
            if (zoom >= 0.75f)
                for (GraphLayout.Edge e : layout.edges)
                    if (visible(e, vx0, vy0, vx1, vy1))
                        edgeLabel(g, e);
            g.back();
            if (!detail)
                landmarks(g, vx0, vy0, vx1, vy1);
            g.unclip();
        } else {
            String msg = emptyText();
            g.text(msg, (width - rightPanelWidth() - kit.width(msg)) / 2, height / 2, Kit.TEXT);
        }
        g.raise();
        drawOverlay(g, mx, my);
        bar(g, mx, my);
        if (layout != null && layout.graph.truncated()) {
            String t = kit.say("graph.truncated");
            g.text(t, 6, height - 12, Kit.DIM);
        }
        if (side != null) {
            g.tip(sideTooltip(side.item(), side.side()), mx, my);
        } else if (hover != null) {
            List<String> lines = switch (hover.kind) {
                case ITEM -> itemTooltip(hover.ref);
                case RECIPE -> recipeTooltip(hover.ref);
                case LOOP -> frameTitle ? List.of(Kit.tint(Kit.DIM, kit.say("graph.loop.fold")))
                        : loopTooltip(hover.ref, hover.inner.stream().filter(n -> n.kind == GraphLayout.Kind.ITEM).map(n -> n.ref).toList(),
                        (int) hover.inner.stream().filter(n -> n.kind == GraphLayout.Kind.RECIPE).count());
            };
            if (tag >= 0) {
                lines = new java.util.ArrayList<>(itemTooltip(tag));
                commonNote(lines, tag);
            } else if (hover.kind == GraphLayout.Kind.ITEM && layout.common.containsKey(hover.ref)) {
                lines = new java.util.ArrayList<>(lines);
                commonNote(lines, hover.ref);
            }
            g.tip(lines, mx, my);
        }
    }

    private void commonNote(List<String> lines, int item) {
        lines.add(Kit.tint(FROM_STOCK, kit.say("graph.common", layout.common.getOrDefault(item, 0))));
        lines.add(Kit.tint(Kit.DIM, kit.say("graph.common.pin")));
    }

    /** The common material label under a point of the graph (its item), −1: none. */
    private int tagAt(double wx, double wy) {
        if (layout == null || zoom < DETAIL_ZOOM)
            return -1;
        for (GraphLayout.Node n : layout.all()) {
            if (n.tags.isEmpty() || !n.contains(wx, wy))
                continue;
            int i = (int) Math.floor((wx - n.x - 2) / GraphLayout.TAG);
            if (wx >= n.x + 2 && i < Math.min(n.tags.size(), GraphLayout.MAX_TAGS))
                return n.tags.get(i);
        }
        return -1;
    }

    /** The labels at a box's left end: the common materials it uses, as small icons. */
    private void labelsOf(Brush g, GraphLayout.Node n) {
        if (n.tags.isEmpty())
            return;
        int shown = Math.min(n.tags.size(), GraphLayout.MAX_TAGS);
        int y = n.y + (n.h - 10) / 2;
        for (int i = 0; i < shown; i++) {
            int item = n.tags.get(i), x = n.x + 2 + i * GraphLayout.TAG;
            Kit.span(g, x, y, x + 10, y + 10, itemMissing(item) ? MISSING : FROM_STOCK);
            Kit.span(g, x + 1, y + 1, x + 9, y + 9, item == pinned ? 0xFF2C5070 : BOX);
            g.key(layout.graph.items().get(item).key(), x + 1, y + 1, 8);
        }
        if (n.tags.size() > shown)
            g.text("+" + (n.tags.size() - shown), n.x + 2 + shown * GraphLayout.TAG, n.y + (n.h - 8) / 2, FROM_STOCK);
    }

    /** A common material's lines, over the boxes while asked for: up from it, along, into each box that uses it. */
    private void commonLines(Brush g, int item) {
        GraphLayout.Node from = layout.shownItem(item);
        float width = Math.max(1.4f, 1 / zoom);
        g.raise();
        for (GraphLayout.Node to : layout.all()) {
            int i = to.tags.indexOf(item);
            if (i < 0)
                continue;
            float x1 = from.cx(), y1 = from.y;
            float x2 = to.x + 7 + Math.min(i, GraphLayout.MAX_TAGS) * GraphLayout.TAG, y2 = to.y + to.h;
            float mid = y2 + 8;
            path(g, new float[]{x1, y1, x1, mid, x2, mid, x2, y2}, width, LINE_HOT);
            arrow(g, x2, y2 + 3, x2, y2, LINE_HOT);
        }
    }

    /**
     * A routed line, only its pieces on the screen. Many lines share their trunks: far away, where
     * thousands are on the screen at once, each shared piece is drawn once.
     */
    private void routed(Brush g, float[] p, float width, int color, boolean once) {
        float[] piece = new float[4];
        for (int i = 0; i + 3 < p.length; i += 2) {
            System.arraycopy(p, i, piece, 0, 4);
            if (Math.max(piece[0], piece[2]) < seenLeft || Math.min(piece[0], piece[2]) > seenRight
                    || Math.max(piece[1], piece[3]) < seenTop || Math.min(piece[1], piece[3]) > seenBottom)
                continue;
            if (once && !drawnPieces.add(31L * (31L * (31L * (31L * Math.round(piece[0]) + Math.round(piece[1]))
                    * 1_000_003L + Math.round(piece[2])) + Math.round(piece[3])) + color))
                continue;
            path(g, piece, width, color);
        }
    }

    /** Level and upright pieces, the corners filled. */
    private static void path(Brush g, float[] p, float width, int color) {
        float half = width / 2;
        for (int i = 0; i + 3 < p.length; i += 2) {
            float x1 = p[i], y1 = p[i + 1], x2 = p[i + 2], y2 = p[i + 3];
            if (x1 == x2 && y1 == y2)
                continue;
            if (y1 == y2)
                line(g, Math.min(x1, x2) - half, y1, Math.max(x1, x2) + half, y1, width, color);
            else
                line(g, x1, y1, x2, y2, width, color);
        }
    }

    private static boolean visible(GraphLayout.Node n, double x0, double y0, double x1, double y1) {
        return n.x + n.w >= x0 && n.x <= x1 && n.y + n.h >= y0 && n.y <= y1;
    }

    private boolean visible(GraphLayout.Edge e, double x0, double y0, double x1, double y1) {
        float[] p = layout.routes.get(e);
        if (p != null) {
            float l = p[0], r = p[0], t = p[1], b = p[1];
            for (int i = 2; i < p.length; i += 2) {
                l = Math.min(l, p[i]);
                r = Math.max(r, p[i]);
                t = Math.min(t, p[i + 1]);
                b = Math.max(b, p[i + 1]);
            }
            return r >= x0 && l <= x1 && b >= y0 && t <= y1;
        }
        GraphLayout.Node a = e.from(), b = e.to();
        return Math.max(a.x + a.w, b.x + b.w) >= x0 && Math.min(a.x, b.x) <= x1
                && Math.max(a.y + a.h, b.y + b.h) >= y0 && Math.min(a.y, b.y) <= y1;
    }

    /** What the mouse is on in the graph: the node and, for an unfolded loop, whether it is the frame's title. */
    private record Hovered(GraphLayout.Node node, boolean frameTitle) {
    }

    /** The graph node under the mouse (screen pixels); null over the bar, an overlay or empty space. */
    private @Nullable Hovered hoverAt(double mx, double my) {
        if (layout == null || my < BAR_H || overlayContains(mx, my))
            return null;
        GraphLayout.Node hover = null;
        double wx = worldX(mx), wy = worldY(my);
        for (GraphLayout.Node n : layout.all())
            if (n.contains(wx, wy) && (hover == null || hover.kind == GraphLayout.Kind.LOOP))
                hover = n;
        boolean frameTitle = hover != null && hover.kind == GraphLayout.Kind.LOOP && hover.unfolded
                && wy < hover.y + GraphLayout.FRAME_TITLE_H;
        if (hover != null && hover.kind == GraphLayout.Kind.LOOP && hover.unfolded && !frameTitle)
            hover = null;   // the empty inside of a frame
        GraphLayout.Node mark = landmarkAt(mx, my);
        if (mark != null) {
            hover = mark;
            frameTitle = false;
        }
        return hover == null ? null : new Hovered(hover, frameTitle);
    }

    private @Nullable GraphLayout landmarksFor;
    private List<GraphLayout.Node> landmarkOrder = List.of();
    /** the icons drawn last frame and their screen squares (the mouse finds them before the tiny boxes) */
    private final List<GraphLayout.Node> drawnLandmarks = new java.util.ArrayList<>();
    private final List<int[]> drawnLandmarkRects = new java.util.ArrayList<>();

    /**
     * Far away the boxes are too small to tell: the most telling items keep a full-size icon on the
     * screen (the tops of the parts first, then the most joined), as many as fit without covering
     * each other; the tops of the parts also get their name. Like the labels of a map.
     */
    private void landmarks(Brush g, double x0, double y0, double x1, double y1) {
        if (landmarksFor != layout) {
            landmarksFor = layout;
            landmarkOrder = layout.nodes.stream()
                    .filter(n -> n.kind == GraphLayout.Kind.ITEM || n.kind == GraphLayout.Kind.LOOP && !n.unfolded)
                    .sorted(java.util.Comparator.comparing((GraphLayout.Node n) -> !n.top).thenComparing(n -> -n.degree))
                    .toList();
        }
        // taken screen cells, a coarse grid: enough to keep icons and names apart
        int cell = wraps() ? 3 : 6, near = wraps() ? 0 : 2, cols = width / cell + 2, rows = height / cell + 2;
        boolean[] taken = new boolean[cols * rows];
        int shown = 0;
        drawnLandmarks.clear();
        drawnLandmarkRects.clear();
        for (GraphLayout.Node n : landmarkOrder) {
            if (shown >= LANDMARKS)
                break;
            if (!visible(n, x0, y0, x1, y1))
                continue;
            int sx = Math.round(n.cx() * zoom + panX), sy = Math.round(n.cy() * zoom + panY);
            Key key = n.kind == GraphLayout.Kind.ITEM ? layout.graph.items().get(n.ref).key() : loopIcon(n);
            if (key == null)
                continue;
            String name = n.top && !wraps() ? kit.window.cut(key.displayName(), 110) : "";
            int left = sx - LANDMARK / 2, top = sy - LANDMARK / 2;
            int right = left + LANDMARK + (name.isEmpty() ? 0 : kit.width(name) + 6);
            if (!free(taken, cols, rows, cell, left, top, right, top + LANDMARK)) {
                if (name.isEmpty() || !free(taken, cols, rows, cell, left, top, left + LANDMARK, top + LANDMARK))
                    continue;
                name = "";      // room for the icon only
                right = left + LANDMARK;
            }
            take(taken, cols, rows, cell, left - near, top - near, right + near, top + LANDMARK + near);
            drawnLandmarks.add(n);
            drawnLandmarkRects.add(new int[]{left, top, right, top + LANDMARK});
            int color = n.kind == GraphLayout.Kind.LOOP ? Kit.LOOP : itemMissing(n.ref) ? MISSING : itemFrame(n.ref);
            Kit.span(g, left, top, right, top + LANDMARK, 0xE0100F1A);
            outline(g, left, top, LANDMARK, LANDMARK, color);
            if (n.kind == GraphLayout.Kind.ITEM && itemMissing(n.ref))
                outline(g, left + 1, top + 1, LANDMARK - 2, LANDMARK - 2, MISSING);
            g.key(key, left + 1, top + 1, 16);
            if (!name.isEmpty())
                g.text(name, left + LANDMARK + 3, top + 5, Kit.TEXT);
            shown++;
        }
        if (!wraps())
            return;
        // so many things that the icons come first; names where they leave room
        for (int i = 0; i < drawnLandmarks.size(); i++) {
            GraphLayout.Node n = drawnLandmarks.get(i);
            int[] at = drawnLandmarkRects.get(i);
            if (!n.top || n.kind != GraphLayout.Kind.ITEM)
                continue;
            String name = kit.window.cut(layout.graph.items().get(n.ref).key().displayName(), 110);
            int left = at[2] + 3, right = left + kit.width(name) + 2;
            if (right > width - rightPanelWidth() || !free(taken, cols, rows, cell, left + cell, at[1], right, at[3]))
                continue;
            take(taken, cols, rows, cell, left, at[1], right, at[3]);
            Kit.span(g, left - 2, at[1] + 3, right, at[3] - 3, 0xE0100F1A);
            g.text(name, left, at[1] + 5, Kit.TEXT);
        }
    }

    private GraphLayout.@Nullable Node landmarkAt(double mx, double my) {
        if (zoom >= DETAIL_ZOOM || layout != landmarksFor)
            return null;
        for (int i = drawnLandmarks.size() - 1; i >= 0; i--) {
            int[] q = drawnLandmarkRects.get(i);
            if (mx >= q[0] && mx < q[2] && my >= q[1] && my < q[3])
                return drawnLandmarks.get(i);
        }
        return null;
    }

    private @Nullable Key loopIcon(GraphLayout.Node loop) {
        for (GraphLayout.Node in : loop.inner)
            if (in.kind == GraphLayout.Kind.ITEM)
                return layout.graph.items().get(in.ref).key();
        return null;
    }

    private static boolean free(boolean[] taken, int cols, int rows, int cell, int x0, int y0, int x1, int y1) {
        for (int cy = Math.max(0, y0 / cell); cy <= Math.min(rows - 1, y1 / cell); cy++)
            for (int cx = Math.max(0, x0 / cell); cx <= Math.min(cols - 1, x1 / cell); cx++)
                if (taken[cy * cols + cx])
                    return false;
        return true;
    }

    private static void take(boolean[] taken, int cols, int rows, int cell, int x0, int y0, int x1, int y1) {
        for (int cy = Math.max(0, y0 / cell); cy <= Math.min(rows - 1, y1 / cell); cy++)
            for (int cx = Math.max(0, x0 / cell); cx <= Math.min(cols - 1, x1 / cell); cx++)
                taken[cy * cols + cx] = true;
    }

    /** A box far away: its colour only (the marks as a corner dot, so missing still shows). */
    private void block(Brush g, GraphLayout.Node n) {
        int color = switch (n.kind) {
            case ITEM -> itemMissing(n.ref) ? MISSING : itemFrame(n.ref);
            case RECIPE -> recipeMissing(n.ref) ? MISSING : recipeBest(n.ref) ? BEST : RECIPE_LINE;
            case LOOP -> Kit.LOOP;
        };
        Kit.span(g, n.x, n.y, n.x + n.w, n.y + n.h, color & 0x00FFFFFF | 0x90000000);
        if (n.kind == GraphLayout.Kind.ITEM && itemMissing(n.ref))
            Kit.span(g, n.x + n.w - 8, n.y - 4, n.x + n.w, n.y + 4, MISSING);
    }

    private void grid(Brush g) {
        float step = 24 * zoom;
        if (step < 8)
            return;
        float x0 = panX % step, y0 = panY % step;
        for (float x = x0; x < width; x += step)
            for (float y = y0; y < height; y += step)
                Kit.span(g, (int) x, (int) y, (int) x + 1, (int) y + 1, GRID);
    }

    private void bar(Brush g, int mx, int my) {
        Kit.span(g, 0, 0, width, BAR_H, BAR);
        Kit.span(g, 0, BAR_H - 1, width, BAR_H, BAR_LINE);
        if (my < BAR_H && mx < BAR_H)
            Kit.span(g, 2, 2, BAR_H - 2, BAR_H - 2, 0xFF2C2642);
        Icons.draw(g, Icons.BACK, 6, 7, Kit.TEXT);
        String title = title();
        g.text(title, BAR_H + 4, 7, 0xFFD6CCFF);
        String status = barStatus();
        String hint = status != null ? status : kit.say("graph.hint");
        int bx = width - BUTTON_W - 4;
        int[] style = styleButton();
        int[] own = switchButton();
        List<String> filters = barFilters();
        List<int[]> at = filterButtons(filters);
        for (int i = 0; i < at.size(); i++) {
            int x = at.get(i)[0], w = at.get(i)[1];
            boolean on = barFilterOn(i), over = my < BAR_H && mx >= x && mx < x + w;
            Kit.span(g, x, 3, x + w, BAR_H - 3, on || over ? 0xFFA082F0 : 0xFF4E4474);
            Kit.span(g, x + 1, 4, x + w - 1, BAR_H - 4, on ? 0xFF4E4474 : over ? 0xFF2C2642 : 0xFF1E1C2C);
            g.text(filters.get(i), x + 5, 7, on ? 0xFFFFFFFF : barStatusColor());
        }
        int right = !at.isEmpty() ? at.get(0)[0] - 5 : (own != null ? own[0] : style[0]) - 8;
        int hx = right - kit.width(hint);
        if (hx > BAR_H + 8 + kit.width(title))
            g.text(hint, hx, 7, status != null ? barStatusColor() : Kit.DIM);
        boolean overFit = my < BAR_H && mx >= bx && mx < bx + BUTTON_W;
        Kit.span(g, bx, 3, bx + BUTTON_W, BAR_H - 3, overFit ? 0xFFA082F0 : 0xFF4E4474);
        Kit.span(g, bx + 1, 4, bx + BUTTON_W - 1, BAR_H - 4, overFit ? 0xFF2C2642 : 0xFF1E1C2C);
        String fit = kit.say("graph.fit");
        g.text(fit, bx + (BUTTON_W - kit.width(fit)) / 2, 7, Kit.TEXT);
        boolean overStyle = my < BAR_H && mx >= style[0] && mx < style[0] + style[1];
        Kit.span(g, style[0], 3, style[0] + style[1], BAR_H - 3, overStyle ? 0xFFA082F0 : 0xFF4E4474);
        Kit.span(g, style[0] + 1, 4, style[0] + style[1] - 1, BAR_H - 4, overStyle ? 0xFF2C2642 : 0xFF1E1C2C);
        g.text(GraphStyle.name(kit), style[0] + 6, 7, Kit.TEXT);
        if (own != null) {
            boolean over = my < BAR_H && mx >= own[0] && mx < own[0] + own[1];
            Kit.span(g, own[0], 3, own[0] + own[1], BAR_H - 3, over ? 0xFFA082F0 : MISSING);
            Kit.span(g, own[0] + 1, 4, own[0] + own[1] - 1, BAR_H - 4, over ? 0xFF2C2642 : 0xFF1E1C2C);
            g.text(barSwitch(), own[0] + 6, 7, Kit.TEXT);
        }
    }

    private void frame(Brush g, GraphLayout.Node n) {
        Kit.span(g, n.x, n.y, n.x + n.w, n.y + n.h, FRAME);
        outline(g, n.x, n.y, n.w, n.h, Kit.LOOP);
        Kit.span(g, n.x + 1, n.y + 1, n.x + n.w - 1, n.y + GraphLayout.FRAME_TITLE_H, 0xFF2A1C40);
        Icons.draw(g, Icons.LOOP, n.x + 3, n.y + 3, Kit.LOOP);
        g.text(kit.say("graph.loop.title"), n.x + 13, n.y + 3, Kit.LOOP);
    }

    private void box(Brush g, GraphLayout.Node n) {
        PlanGraph graph = layout.graph;
        switch (n.kind) {
            case ITEM -> {
                PlanGraph.Item it = graph.items().get(n.ref);
                boolean missing = itemMissing(n.ref);
                Kit.span(g, n.x, n.y, n.x + n.w, n.y + n.h, BOX);
                outline(g, n.x, n.y, n.w, n.h, missing ? MISSING : itemFrame(n.ref));
                if (missing)
                    outline(g, n.x + 1, n.y + 1, n.w - 2, n.h - 2, MISSING);
                if (n.ref == 0 && layout.target != null)
                    outline(g, n.x - 1, n.y - 1, n.w + 2, n.h + 2, BEST);
                g.key(it.key(), n.x + 3, n.y + 3, 16);
                String text = itemText(n.ref);
                if (!text.isEmpty())
                    g.text(text, n.x + 22, n.y + 7, missing ? MISSING : itemTextColor(n.ref));
                if (layout.common.containsKey(n.ref) && sideCount(n.ref, Side.USES) == 0) {
                    // no lines go up from it: a small hollow square says where they would start
                    int cx = n.x + n.w / 2;
                    outline(g, cx - 3, n.y - 6, 7, 7, FROM_STOCK);
                }
                tabs(g, n, itemTabs(n.ref));
            }
            case RECIPE -> {
                boolean missing = recipeMissing(n.ref), best = recipeBest(n.ref);
                Kit.span(g, n.x, n.y, n.x + n.w, n.y + n.h, RECIPE_BOX);
                outline(g, n.x, n.y, n.w, n.h, missing ? MISSING : best ? BEST : RECIPE_LINE);
                if (missing || best)
                    outline(g, n.x + 1, n.y + 1, n.w - 2, n.h - 2, missing ? MISSING : BEST);
                labelsOf(g, n);
                int icon = recipeIconSize(graph, n.ref), tx = n.x + n.tagW + (icon > 0 ? icon + 5 : 4);
                if (icon > 0)
                    drawRecipeIcon(g, n.ref, n.x + n.tagW + 3, n.y + (n.h - icon) / 2, icon);
                g.text(recipeText(n.ref), tx, n.y + (n.h - 8) / 2, recipeTextColor(n.ref));
                if (missing)
                    tabs(g, n, List.of(Tab.MISSING));
            }
            case LOOP -> {
                Kit.span(g, n.x, n.y, n.x + n.w, n.y + n.h, LOOP_BOX);
                outline(g, n.x, n.y, n.w, n.h, Kit.LOOP);
                labelsOf(g, n);
                Icons.draw(g, Icons.LOOP, n.x + n.tagW + 4, n.y + (n.h - 7) / 2, Kit.LOOP);
                int x = n.x + n.tagW + 14, shownIcons = 0, items = 0;
                for (GraphLayout.Node in : n.inner)
                    if (in.kind == GraphLayout.Kind.ITEM) {
                        items++;
                        if (shownIcons < 4) {
                            g.key(graph.items().get(in.ref).key(), x, n.y + 4, 16);
                            x += 17;
                            shownIcons++;
                        }
                    }
                if (items > shownIcons)
                    g.text("+" + (items - shownIcons), x + 1, n.y + 8, Kit.LOOP);
            }
        }
    }

    /** The marks on the top right corner, right to left, above the item icons. */
    private static void tabs(Brush g, GraphLayout.Node n, List<Tab> tabs) {
        if (tabs.isEmpty())
            return;
        int x = n.x + n.w - 3;
        for (Tab t : tabs) {
            switch (t) {
                case MISSING -> {
                    x -= 7;
                    Kit.span(g, x, n.y - 4, x + 7, n.y + 6, MISSING);
                    Icons.draw(g, Icons.EXCLAIM, x + 2, n.y - 3, 0xFF000000);
                }
                case INFINITE -> {
                    x -= 13;
                    Kit.span(g, x, n.y - 4, x + 13, n.y + 3, FROM_STOCK);
                    Kit.span(g, x + 1, n.y - 3, x + 12, n.y + 2, BOX);
                    Icons.draw(g, Icons.INFINITE, x + 2, n.y - 3, FROM_STOCK);
                }
                case OPEN, CLOSE, LOADING -> {
                    x -= 9;
                    Kit.span(g, x, n.y - 4, x + 9, n.y + 5, BEST);
                    Kit.span(g, x + 1, n.y - 3, x + 8, n.y + 4, BOX);
                    Icons.draw(g, t == Tab.OPEN ? Icons.PLUS : t == Tab.CLOSE ? Icons.MINUS : Icons.DOTS,
                            x + 2, n.y - 2, BEST);
                }
            }
            x -= 1;
        }
    }

    protected static void outline(Brush g, int x, int y, int w, int h, int color) {
        Kit.span(g, x, y, x + w, y + 1, color);
        Kit.span(g, x, y + h - 1, x + w, y + h, color);
        Kit.span(g, x, y + 1, x + 1, y + h - 1, color);
        Kit.span(g, x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** A line from a material up to what uses it (or a recipe up to what it makes), with an arrow head. */
    private void edge(Brush g, GraphLayout.Edge e, @Nullable GraphLayout.Node hover, boolean detail) {
        GraphLayout.Node a = e.from(), b = e.to();
        boolean hot = hover != null && (hover == a || hover == b);
        boolean missing = a.kind == GraphLayout.Kind.ITEM && itemMissing(a.ref) || b.kind == GraphLayout.Kind.ITEM && itemMissing(b.ref);
        boolean strong = edgeStrong(e);
        int color = hot ? LINE_HOT : missing ? MISSING_LINE : strong ? (detail || !wraps()) && !layout.isLong(e) ? LINE_STRONG : LINE_FAR : LINE;
        float width = (strong ? 2.2f : 1f) * (hot ? 1.4f : 1f);
        float[] route = layout.routes.get(e);
        if (route != null) {
            routed(g, route, detail ? width : Math.max(width, 1 / zoom), color, !detail && !hot);
            if (detail) {
                int n = route.length;
                float x = route[n - 2], y = route[n - 1];
                boolean up = route[n - 3] > y;
                if (up)
                    y += endGap(b, x);
                arrow(g, x, y + (up ? 3 : -3), x, y, color);
            }
            return;
        }
        if (!detail) {
            // far away: straight lines, no heads; at least a pixel wide on the screen
            float x1 = a.cx(), y1 = a.cy(), x2 = b.cx(), y2 = b.cy();
            line(g, x1, y1, x2, y2, Math.max(width, 1 / zoom), color);
            return;
        }
        if (e.inner()) {
            // inside a loop's ring: straight, centre to centre, cut at the boxes
            float[] p = clip(b, a.cx(), a.cy()), q = clip(a, b.cx(), b.cy());
            line(g, q[0], q[1], p[0], p[1], width, Kit.LOOP & 0x00FFFFFF | (hot ? 0xFF000000 : 0xC0000000));
            arrow(g, q[0], q[1], p[0], p[1], Kit.LOOP);
            return;
        }
        // between layers: from the material's top to the user's bottom, a soft S curve
        float x1 = a.cx(), y1 = a.y, x2 = b.cx(), y2 = b.y + b.h;
        if (y1 < y2) {      // a leftover beside or above what made it
            y1 = a.y + a.h;
            y2 = b.y;
        }
        float px = x1, py = y1;
        int steps = 14;
        for (int i = 1; i <= steps; i++) {
            float t = i / (float) steps;
            float u = 1 - t;
            float my = (y1 + y2) / 2;
            // cubic Bézier with vertical ends
            float x = u * u * u * x1 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * x2;
            float y = u * u * u * y1 + 3 * u * u * t * my + 3 * u * t * t * my + t * t * t * y2;
            line(g, px, py, x, y, width, color);
            px = x;
            py = y;
        }
        float end = y2 > y1 ? y2 : y2 + endGap(b, x2);
        arrow(g, x2, end + (y2 > y1 ? -3 : 3), x2, end, color);
    }

    private void edgeLabel(Brush g, GraphLayout.Edge e) {
        if (e.amount().isEmpty() || e.from().kind != GraphLayout.Kind.ITEM)
            return;     // inputs only: an output's amount is on the item already
        Key key = layout.graph.items().get(e.from().ref).key();
        String text = Kit.brief(e.amount(), key);
        float x, y;
        float[] route = layout.routes.get(e);
        if (route != null) {
            x = route[route.length - 2];
            // lines arriving side by side: their amounts at two heights
            y = route[route.length - 1] + 3 + (Math.floorMod((int) (x - e.to().x) / 7, 2)) * 6;
        } else if (e.inner()) {
            x = (e.from().cx() + e.to().cx()) / 2;
            y = (e.from().cy() + e.to().cy()) / 2;
        } else {
            x = e.to().cx();
            y = e.to().y + e.to().h + 4;
            x += (e.from().cx() - x) * 0.18f;   // a little towards the material: labels of one recipe part
        }
        g.to(x, y, 0.6);
        int w = kit.width(text);
        Kit.span(g, -w / 2 - 1, -1, w / 2 + 1, 8, 0xC007070C);
        g.text(text, -w / 2, 0, e.kind() == 0 ? 0xFFB8B4D0 : Kit.DIM);
        g.back();
    }

    /** Where the line from (px, py) to the node's centre meets the node's border. */
    private static float[] clip(GraphLayout.Node n, float px, float py) {
        float cx = n.cx(), cy = n.cy(), dx = px - cx, dy = py - cy;
        if (dx == 0 && dy == 0)
            return new float[]{cx, cy};
        float sx = dx == 0 ? Float.MAX_VALUE : (n.w / 2f + 2) / Math.abs(dx);
        float sy = dy == 0 ? Float.MAX_VALUE : (n.h / 2f + 2) / Math.abs(dy);
        float s = Math.min(1, Math.min(sx, sy));
        return new float[]{cx + dx * s, cy + dy * s};
    }

    private static void arrow(Brush g, float x1, float y1, float x2, float y2, int color) {
        float dx = x2 - x1, dy = y2 - y1, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len == 0)
            return;
        dx /= len;
        dy /= len;
        float bx = x2 - dx * 4, by = y2 - dy * 4;
        line(g, x2, y2, bx - dy * 2.5f, by + dx * 2.5f, 1, color);
        line(g, x2, y2, bx + dy * 2.5f, by - dx * 2.5f, 1, color);
    }

    private static void line(Brush g, float x1, float y1, float x2, float y2, float width, int color) {
        g.line(x1, y1, x2, y2, width, color);
    }

    // ── shared tooltip pieces ──

    protected static @Nullable String inputKind(int kind) {
        return switch (kind) {      // InputKind: CONSUME, CATALYST, TOOL, CONTAINER
            case 1 -> "catalyst";
            case 2 -> "tool";
            case 3 -> "container";
            default -> null;
        };
    }
}
