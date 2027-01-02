package com.lumina.twinstar.client.order;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.twinstar.order.PlanGraph;
import com.lumina.twinstar.order.PlanView;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The crafting graph of the shown plan. Follows the menu: a new plan (after "plan again" or a mark)
 * is laid out anew with its loops folded.
 */
final class PlanGraphView extends GraphView {
    private final PlanPanel menu;
    private @Nullable PlanView shown;
    /** the graph shown: its own field, as the layout asks for texts while it is being built */
    private PlanGraph graph = PlanGraph.EMPTY;
    /** the whole plan, and whether only what leads from a missing item is shown of it */
    private PlanGraph whole = PlanGraph.EMPTY;
    private boolean onlyMissing;
    /** the items whose recipes are shown: the target's always, the rest when opened (the way to a shortage is opened at first) */
    private final java.util.Set<Key> opened = new java.util.HashSet<>();

    PlanGraphView(Kit kit, PlanPanel menu, Runnable back) {
        super(kit, back);
        this.menu = menu;
        tick();
    }

    /** Follows the menu's plan. */
    public void tick() {
        PlanView view = menu.view();
        if (view == shown && layout != null)
            return;
        shown = view;
        whole = view == null ? PlanGraph.EMPTY : view.graph();
        onlyMissing &= whole.hasMissing();
        opened.clear();
        opened.addAll(whole.missingPath());
        show(false);
    }

    private void show(boolean sameGraph) {
        graph = onlyMissing ? whole.missingOnly() : whole.folded(opened);
        setGraph(shown == null ? null : graph, sameGraph);
    }

    @Override
    protected @Nullable String barSwitch() {
        if (!whole.hasMissing())
            return null;
        return kit.say(onlyMissing ? "graph.show_all" : "graph.only_missing");
    }

    @Override
    protected void barSwitched() {
        onlyMissing = !onlyMissing;
        show(false);
    }

    @Override
    protected boolean labelsAllowed() {
        return !onlyMissing;    // the way a missing material goes is what this view is for
    }

    private PlanGraph graph() {
        return graph;
    }

    @Override
    protected String title() {
        String title = kit.say("graph.title");
        if (shown != null)
            title += "  " + shown.target().displayName() + " ×" + Kit.brief(shown.amount(), shown.target());
        return title;
    }

    @Override
    protected String emptyText() {
        return kit.say(menu.isPlanning() ? "plan.planning" : "graph.none");
    }

    @Override
    protected String itemText(int item) {
        PlanGraph.Item it = graph().items().get(item);
        if (!it.used().isEmpty())
            return "×" + Kit.brief(it.used(), it.key());
        return it.leftover().isEmpty() ? "" : "+" + Kit.brief(it.leftover(), it.key());
    }

    @Override
    protected int itemTextColor(int item) {
        return graph().items().get(item).used().isEmpty() ? Kit.DIM : Kit.TEXT;
    }

    @Override
    protected int itemFrame(int item) {
        PlanGraph.Item it = graph().items().get(item);
        if (!it.made().isEmpty())
            return MADE;
        if (!it.stock().isEmpty() || it.infinite())
            return FROM_STOCK;
        return Kit.DIM;
    }

    @Override
    protected List<Tab> itemTabs(int item) {
        PlanGraph.Item it = graph().items().get(item);
        List<Tab> tabs = new ArrayList<>(2);
        if (!it.missing().isEmpty())
            tabs.add(Tab.MISSING);
        if (it.infinite())
            tabs.add(Tab.INFINITE);
        // the target shows its recipes always; the others fold, and open with their tab (not in the view of what is missing)
        if (!onlyMissing && item != 0 && wholeIndex(it.key()) >= 0 && whole.isMade(wholeIndex(it.key())))
            tabs.add(opened.contains(it.key()) ? Tab.CLOSE : Tab.OPEN);
        return tabs;
    }

    private int wholeIndex(Key key) {
        for (int i = 0; i < whole.items().size(); i++)
            if (whole.items().get(i).key().equals(key))
                return i;
        return -1;
    }

    @Override
    protected void tabClicked(int item, Tab tab) {
        if (tab != Tab.OPEN && tab != Tab.CLOSE)
            return;
        Key key = graph().items().get(item).key();
        if (!opened.remove(key))
            opened.add(key);
        show(true);
    }

    @Override
    protected String recipeText(int recipe) {
        return "×" + Kit.brief(graph().recipes().get(recipe).runs(), null);
    }

    @Override
    protected int recipeTextColor(int recipe) {
        return Kit.CRAFT;
    }

    @Override
    protected boolean recipeMissing(int recipe) {
        return graph().recipes().get(recipe).machineMissing();
    }

    @Override
    protected List<String> itemTooltip(int item) {
        PlanGraph.Item it = graph().items().get(item);
        List<String> lines = new ArrayList<>();
        lines.add(it.key().displayName());
        if (!it.used().isEmpty())
            lines.add(kit.say("plan.uses", Kit.full(it.used(), it.key())));
        if (!it.made().isEmpty())
            lines.add(Kit.tint(MADE, kit.say("graph.made", Kit.full(it.made(), it.key()))));
        if (!it.stock().isEmpty())
            lines.add(Kit.tint(FROM_STOCK, kit.say("plan.stock", Kit.full(it.stock(), it.key()))));
        if (it.infinite())
            lines.add(Kit.tint(FROM_STOCK, kit.say("plan.infinite")));
        if (!it.missing().isEmpty())
            lines.add(Kit.tint(MISSING, kit.say("plan.missing", Kit.full(it.missing(), it.key()))));
        if (!it.leftover().isEmpty())
            lines.add(Kit.tint(Kit.DIM, kit.say("graph.leftover", Kit.full(it.leftover(), it.key()))));
        if (it.loop() >= 0)
            lines.add(Kit.tint(Kit.LOOP, kit.say("graph.in_loop")));
        return lines;
    }

    @Override
    protected List<String> recipeTooltip(int recipe) {
        PlanGraph.Recipe rc = graph().recipes().get(recipe);
        List<String> lines = new ArrayList<>();
        lines.add(Kit.tint(Kit.CRAFT, kit.say("graph.recipe", Kit.full(rc.runs(), null))));
        if (rc.machine() != null)
            lines.add(rc.machineMissing()
                    ? Kit.tint(MISSING, kit.say("plan.missing_machine", rc.machine().displayName()))
                    : Kit.tint(Kit.DIM, kit.say("graph.machine", rc.machine().displayName())));
        lines.add(Kit.tint(Kit.DIM, kit.say("graph.inputs")));
        for (PlanGraph.Flow f : rc.inputs())
            lines.add(flowLine(f, inputKind(f.kind())));
        lines.add(Kit.tint(Kit.DIM, kit.say("graph.outputs")));
        for (PlanGraph.Flow f : rc.outputs())
            lines.add(flowLine(f, f.kind() == 1 ? "byproduct" : null));
        return lines;
    }

    @Override
    protected List<String> loopTooltip(int loop, List<Integer> items, int recipes) {
        List<String> lines = new ArrayList<>();
        lines.add(Kit.tint(Kit.LOOP, kit.say("graph.loop", items.size(), recipes)));
        for (int i : items) {
            PlanGraph.Item it = graph().items().get(i);
            lines.add("  " + it.key().displayName() + (it.used().isEmpty() ? "" : " ×" + Kit.brief(it.used(), it.key())));
        }
        List<PlanGraph.Flow> seeds = graph().loops().get(loop).seeds();
        if (!seeds.isEmpty()) {
            lines.add(Kit.tint(Kit.DIM, kit.say("graph.seeds")));
            for (PlanGraph.Flow f : seeds)
                lines.add(flowLine(f, null));
        }
        lines.add(Kit.tint(Kit.DIM, kit.say("graph.loop.unfold")));
        return lines;
    }

    private String flowLine(PlanGraph.Flow f, @Nullable String note) {
        Key key = graph().items().get(f.item()).key();
        String line = "  " + key.displayName() + " ×" + Kit.full(f.amount(), key);
        if (note != null)
            line += " " + Kit.tint(Kit.DIM, kit.say("graph." + note));
        return line;
    }
}
