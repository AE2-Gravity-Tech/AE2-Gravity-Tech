package com.lumina.twinstar.order;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * What the plan screen shows, built on the server from a twin-star plan and sent once per plan.
 * Amounts are display text (a number that fits a long as plain digits, the client groups them;
 * anything larger in unit form): exact BigIntegers for a few hundred rows of 1e10000 orders would
 * be megabytes.
 *
 * @param fits      the plan's usage fits the black hole's free capacity when it was made (the server
 *                  compares: the client only has text)
 * @param rows      the crafting tree, depth first; an item already listed appears again as {@code shared}
 * @param truncated more rows than {@link PlanTree#MAX_ROWS}
 * @param graph     the same plan as a graph, for the crafting graph screen
 */
public record PlanView(Key target, String amount, int patterns, long planNanos, String usage, String freeCapacity,
                       String parallel, boolean complete, boolean fits, List<Row> rows, boolean truncated,
                       List<Missing> missing, PlanGraph graph, long[] stages) {

    /** {@code freeCapacity} / {@code parallel} for "no limit". */
    public static final String UNLIMITED = "";

    /**
     * One item in the tree: how much of it the plan uses, and where that comes from (any of: crafted
     * in {@code runs} runs, taken from stock, an infinite source, missing). Empty text = none.
     * {@code mined}: it has patterns, yet what is missing is the item itself (see {@link Missing#loop}).
     */
    public record Row(int depth, Key key, String amount, String runs, String stock, boolean infinite, String missing,
                      boolean shared, @Nullable Key missingMachine, boolean mined) {
    }

    /**
     * {@code machine}: a machine with no interface on the grid ({@code key} is the machine, no amount).
     * {@code loop}: the item has patterns, but they only turn it round a loop (salt → chlorine → … → salt) that nothing
     * outside feeds, so the engine takes it from stock like a raw material and reports its shortage as itself. The loop
     * in order, starting at the item, is what the player has to break; empty otherwise.
     */
    public record Missing(Key key, String amount, boolean machine, List<Key> loop) {
        /** members of a loop sent at most */
        public static final int MAX_LOOP = 12;
    }

    // ── on its way to the page ──

    /** Every thing once: they are named by their number in the rest. */
    public Data write(Function<Key, Data> key) {
        Map<Key, Integer> numbers = new LinkedHashMap<>();
        ToIntFunction<Key> number = k -> numbers.computeIfAbsent(k, n -> numbers.size());
        DataList lines = new DataList(), lacks = new DataList(), things = new DataList();
        for (Row r : rows) {
            Data out = new Data().putInt("depth", r.depth()).putInt("key", number.applyAsInt(r.key())).putString("amount", r.amount()).putString("runs", r.runs()).putString("stock", r.stock())
                    .putBoolean("infinite", r.infinite()).putString("missing", r.missing()).putBoolean("shared", r.shared()).putBoolean("mined", r.mined());
            lines.add(r.missingMachine() == null ? out : out.putInt("machine", number.applyAsInt(r.missingMachine())));
        }
        for (Missing m : missing)
            lacks.add(new Data().putInt("key", number.applyAsInt(m.key())).putString("amount", m.amount()).putBoolean("machine", m.machine())
                    .putIntArray("loop", m.loop().stream().mapToInt(number).toArray()));
        Data out = new Data().putInt("target", number.applyAsInt(target)).putString("amount", amount).putInt("patterns", patterns).putLong("nanos", planNanos).putString("usage", usage)
                .putString("free", freeCapacity).putString("parallel", parallel).putBoolean("complete", complete).putBoolean("fits", fits).put("rows", lines).putBoolean("truncated", truncated)
                .put("missing", lacks).put("graph", graph.write(number));
        for (int i = 0; i < stages.length; i++)
            out.putLong("stage" + i, stages[i]);
        numbers.keySet().forEach(k -> things.add(key.apply(k)));
        return out.put("keys", things);
    }

    /** Null when a thing of it is not in this game. */
    public static @Nullable PlanView read(Data in, Function<Data, @Nullable Key> read) {
        List<Key> keys = new ArrayList<>();
        for (Data each : in.getList("keys")) {
            Key key = read.apply(each);
            if (key == null)
                return null;
            keys.add(key);
        }
        List<Row> rows = new ArrayList<>();
        for (Data r : in.getList("rows"))
            rows.add(new Row(r.getInt("depth"), keys.get(r.getInt("key")), r.getString("amount"), r.getString("runs"), r.getString("stock"), r.getBoolean("infinite"), r.getString("missing"),
                    r.getBoolean("shared"), r.contains("machine") ? keys.get(r.getInt("machine")) : null, r.getBoolean("mined")));
        List<Missing> missing = new ArrayList<>();
        for (Data m : in.getList("missing")) {
            List<Key> loop = new ArrayList<>();
            for (int i : m.getIntArray("loop"))
                loop.add(keys.get(i));
            missing.add(new Missing(keys.get(m.getInt("key")), m.getString("amount"), m.getBoolean("machine"), loop));
        }
        long[] stages = new long[PlanTree.STAGES];
        for (int i = 0; i < stages.length; i++)
            stages[i] = in.getLong("stage" + i);
        return new PlanView(keys.get(in.getInt("target")), in.getString("amount"), in.getInt("patterns"), in.getLong("nanos"), in.getString("usage"), in.getString("free"),
                in.getString("parallel"), in.getBoolean("complete"), in.getBoolean("fits"), rows, in.getBoolean("truncated"), missing, PlanGraph.read(in.getData("graph"), keys::get), stages);
    }
}
