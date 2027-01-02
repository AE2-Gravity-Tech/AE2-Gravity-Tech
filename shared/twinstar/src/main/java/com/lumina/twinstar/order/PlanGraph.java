package com.lumina.twinstar.order;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;

/**
 * The plan as a graph for the plan screen's crafting graph: each item once, each pattern the plan
 * runs once, and the cycles of the plan (items made, in the end, from themselves) as loops the
 * screen shows folded. Item 0 is the target. Amounts are display text, as in {@link PlanView}.
 *
 * @param truncated more items or recipes than {@link PlanGraphBuilder#MAX_NODES}: the rest is left out
 */
public record PlanGraph(List<Item> items, List<Recipe> recipes, List<Loop> loops, boolean truncated) {

    public static final PlanGraph EMPTY = new PlanGraph(List.of(), List.of(), List.of(), false);

    /**
     * How much the plan uses of an item and where it comes from (empty text = none); {@code loop}:
     * the index of its loop, −1 if none.
     */
    public record Item(Key key, String used, String made, String stock, boolean infinite, String missing,
                       String leftover, int loop) {
    }

    /**
     * A pattern of the plan, run {@code runs} times. Flows are totals over all runs; an input's
     * {@code kind} is its {@link com.lumina.twinstar.algorithm.model.InputKind} ordinal, an
     * output's is 0 (main) or 1 (byproduct).
     *
     * @param machine        the hub machine it runs in, null for an ordinary provider pattern
     * @param machineMissing that machine has no interface on the grid
     */
    public record Recipe(String runs, @Nullable Key machine, boolean machineMissing, int loop, List<Flow> inputs,
                         List<Flow> outputs) {
    }

    public record Flow(int item, String amount, int kind) {
    }

    /** A cycle of the plan; its items and recipes name it by index. {@code seeds}: what it starts from. */
    public record Loop(List<Flow> seeds) {
    }

    public boolean hasMissing() {
        return items.stream().anyMatch(i -> !i.missing().isEmpty());
    }

    /**
     * Only why something is missing: the missing items, what is made from them, and so on up to the
     * target, with the lines between those. Everything the plan has enough of is left out. The target
     * stays item 0. Empty when nothing is missing.
     */
    public PlanGraph missingOnly() {
        boolean[] keep = new boolean[items.size()];
        Deque<Integer> todo = new ArrayDeque<>();
        for (int i = 0; i < keep.length; i++)
            if (!items.get(i).missing().isEmpty()) {
                keep[i] = true;
                todo.add(i);
            }
        if (todo.isEmpty())
            return EMPTY;
        List<List<Recipe>> usedBy = new ArrayList<>();
        for (int i = 0; i < keep.length; i++)
            usedBy.add(new ArrayList<>());
        for (Recipe r : recipes)
            for (Flow f : r.inputs())
                usedBy.get(f.item()).add(r);
        while (!todo.isEmpty())
            for (Recipe r : usedBy.get(todo.pop()))
                for (Flow f : r.outputs())
                    if (f.kind() == 0 && !keep[f.item()]) {
                        keep[f.item()] = true;
                        todo.add(f.item());
                    }
        keep[0] = true;

        int[] item = new int[keep.length], loop = new int[loops.size()];
        Arrays.fill(item, -1);
        Arrays.fill(loop, -1);
        int next = 0, nextLoop = 0;
        for (int i = 0; i < keep.length; i++)
            if (keep[i]) {
                item[i] = next++;
                int l = items.get(i).loop();
                if (l >= 0 && loop[l] < 0)
                    loop[l] = nextLoop++;
            }
        List<Item> keptItems = new ArrayList<>(next);
        for (int i = 0; i < keep.length; i++)
            if (keep[i]) {
                Item it = items.get(i);
                keptItems.add(new Item(it.key(), it.used(), it.made(), it.stock(), it.infinite(), it.missing(),
                        it.leftover(), it.loop() < 0 ? -1 : loop[it.loop()]));
            }
        List<Recipe> keptRecipes = new ArrayList<>();
        for (Recipe r : recipes) {
            List<Flow> in = kept(r.inputs(), item), out = kept(r.outputs(), item);
            // a step on the way: it takes something missing (or on the way) and makes something that is
            if (!in.isEmpty() && out.stream().anyMatch(f -> f.kind() == 0))
                keptRecipes.add(new Recipe(r.runs(), r.machine(), r.machineMissing(), r.loop() < 0 ? -1 : loop[r.loop()], in, out));
        }
        Loop[] keptLoops = new Loop[nextLoop];
        for (int l = 0; l < loop.length; l++)
            if (loop[l] >= 0)
                keptLoops[loop[l]] = new Loop(kept(loops.get(l).seeds(), item));
        return new PlanGraph(keptItems, keptRecipes, List.of(keptLoops), truncated);
    }

    /** Does an item have a recipe that makes it in the plan (as a main product)? */
    public boolean isMade(int item) {
        for (Recipe r : recipes)
            for (Flow f : r.outputs())
                if (f.item() == item && f.kind() == 0)
                    return true;
        return false;
    }

    /**
     * The items on the way from something missing up to the target (and the missing items themselves): opened at first, so a plan
     * with a shortage shows where it comes from without being unfolded by hand.
     */
    public java.util.Set<Key> missingPath() {
        java.util.Set<Key> path = new java.util.HashSet<>();
        boolean[] seen = new boolean[items.size()];
        Deque<Integer> todo = new ArrayDeque<>();
        for (int i = 0; i < seen.length; i++)
            if (!items.get(i).missing().isEmpty()) {
                seen[i] = true;
                todo.add(i);
            }
        while (!todo.isEmpty()) {
            int x = todo.pop();
            path.add(items.get(x).key());
            for (Recipe r : recipes) {
                boolean uses = false;
                for (Flow f : r.inputs())
                    uses |= f.item() == x;
                if (!uses)
                    continue;
                for (Flow f : r.outputs())
                    if (f.kind() == 0 && !seen[f.item()]) {
                        seen[f.item()] = true;
                        todo.add(f.item());
                    }
            }
        }
        return path;
    }

    /**
     * The plan folded: the target (item 0) with the recipes that make it, and below it only what is opened. An item shows its
     * recipes (and what they take) when it is in {@code opened}; the items they take or make are shown folded.
     */
    public PlanGraph folded(java.util.Set<Key> opened) {
        int n = items.size(), m = recipes.size();
        if (n == 0)
            return this;
        List<List<Integer>> madeBy = new ArrayList<>();
        for (int i = 0; i < n; i++)
            madeBy.add(new ArrayList<>());
        for (int r = 0; r < m; r++)
            for (Flow f : recipes.get(r).outputs())
                if (f.kind() == 0)
                    madeBy.get(f.item()).add(r);
        boolean[] keepItem = new boolean[n], keepRecipe = new boolean[m];
        Deque<Integer> todo = new ArrayDeque<>();
        keepItem[0] = true;
        todo.add(0);
        while (!todo.isEmpty()) {
            int x = todo.pop();
            if (x != 0 && !opened.contains(items.get(x).key()))
                continue;
            for (int r : madeBy.get(x)) {
                if (keepRecipe[r])
                    continue;
                keepRecipe[r] = true;
                for (List<Flow> side : List.of(recipes.get(r).inputs(), recipes.get(r).outputs()))
                    for (Flow f : side)
                        if (!keepItem[f.item()]) {
                            keepItem[f.item()] = true;
                            todo.add(f.item());
                        }
            }
        }
        int[] item = new int[n], loop = new int[loops.size()];
        Arrays.fill(item, -1);
        Arrays.fill(loop, -1);
        int next = 0, nextLoop = 0;
        for (int i = 0; i < n; i++)
            if (keepItem[i]) {
                item[i] = next++;
                int l = items.get(i).loop();
                if (l >= 0 && loop[l] < 0)
                    loop[l] = nextLoop++;
            }
        List<Item> keptItems = new ArrayList<>(next);
        for (int i = 0; i < n; i++)
            if (keepItem[i]) {
                Item it = items.get(i);
                keptItems.add(new Item(it.key(), it.used(), it.made(), it.stock(), it.infinite(), it.missing(),
                        it.leftover(), it.loop() < 0 ? -1 : loop[it.loop()]));
            }
        List<Recipe> keptRecipes = new ArrayList<>();
        for (int r = 0; r < m; r++)
            if (keepRecipe[r]) {
                Recipe rc = recipes.get(r);
                keptRecipes.add(new Recipe(rc.runs(), rc.machine(), rc.machineMissing(), rc.loop() < 0 ? -1 : loop[rc.loop()],
                        kept(rc.inputs(), item), kept(rc.outputs(), item)));
            }
        Loop[] keptLoops = new Loop[nextLoop];
        for (int l = 0; l < loop.length; l++)
            if (loop[l] >= 0)
                keptLoops[loop[l]] = new Loop(kept(loops.get(l).seeds(), item));
        return new PlanGraph(keptItems, keptRecipes, List.of(keptLoops), truncated);
    }

    private static List<Flow> kept(List<Flow> flows, int[] item) {
        List<Flow> out = new ArrayList<>(flows.size());
        for (Flow f : flows)
            if (item[f.item()] >= 0)
                out.add(new Flow(item[f.item()], f.amount(), f.kind()));
        return out;
    }

    // ── on its way to the page ──

    Data write(ToIntFunction<Key> number) {
        DataList all = new DataList(), made = new DataList(), rounds = new DataList();
        for (Item i : items)
            all.add(new Data().putInt("key", number.applyAsInt(i.key())).putString("used", i.used()).putString("made", i.made()).putString("stock", i.stock())
                    .putBoolean("infinite", i.infinite()).putString("missing", i.missing()).putString("leftover", i.leftover()).putInt("loop", i.loop()));
        for (Recipe r : recipes) {
            Data out = new Data().putString("runs", r.runs()).putBoolean("lacks", r.machineMissing()).putInt("loop", r.loop()).put("in", flows(r.inputs())).put("out", flows(r.outputs()));
            made.add(r.machine() == null ? out : out.putInt("machine", number.applyAsInt(r.machine())));
        }
        for (Loop l : loops)
            rounds.add(new Data().put("seeds", flows(l.seeds())));
        return new Data().put("items", all).put("recipes", made).put("loops", rounds).putBoolean("truncated", truncated);
    }

    static PlanGraph read(Data in, IntFunction<Key> key) {
        List<Item> items = new ArrayList<>();
        for (Data i : in.getList("items"))
            items.add(new Item(key.apply(i.getInt("key")), i.getString("used"), i.getString("made"), i.getString("stock"), i.getBoolean("infinite"), i.getString("missing"),
                    i.getString("leftover"), i.getInt("loop")));
        List<Recipe> recipes = new ArrayList<>();
        for (Data r : in.getList("recipes"))
            recipes.add(new Recipe(r.getString("runs"), r.contains("machine") ? key.apply(r.getInt("machine")) : null, r.getBoolean("lacks"), r.getInt("loop"),
                    flows(r.getList("in")), flows(r.getList("out"))));
        List<Loop> loops = new ArrayList<>();
        for (Data l : in.getList("loops"))
            loops.add(new Loop(flows(l.getList("seeds"))));
        return new PlanGraph(items, recipes, loops, in.getBoolean("truncated"));
    }

    private static DataList flows(List<Flow> flows) {
        DataList out = new DataList();
        for (Flow f : flows)
            out.add(new Data().putInt("item", f.item()).putString("amount", f.amount()).putInt("kind", f.kind()));
        return out;
    }

    private static List<Flow> flows(Iterable<Data> in) {
        List<Flow> out = new ArrayList<>();
        for (Data f : in)
            out.add(new Flow(f.getInt("item"), f.getString("amount"), f.getInt("kind")));
        return out;
    }
}
