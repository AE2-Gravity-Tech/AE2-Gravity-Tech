package com.lumina.twinstar.graph;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.twinstar.algorithm.model.Flow;
import com.lumina.twinstar.api.PatternMachines;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * How a pattern is run, besides what it takes and makes: what is on its item, with what its nodes say over it.
 *
 * @param machine    what a pattern in the hub is for; null: the hub makes it itself
 * @param flow       what is done at its machine step by step, or null
 * @param maxBatch   most runs sent to one machine at a time; 0 = no limit
 * @param oneBatch   a machine gets no more until all it was sent is back
 * @param noWait     its products are not waited for
 * @param catalysts  materials that stay in the machine and come back
 * @param anyData    materials that do as well with other data on them
 * @param anyProduct its product counts whatever data is on it
 */
public record NodeSettings(@Nullable Key machine, @Nullable Flow flow, int maxBatch, boolean oneBatch, boolean noWait, Set<Key> catalysts, Set<Key> anyData,
                           boolean anyProduct) {
    /** How far from the machine a place can be, each way. */
    public static final int MAX_REACH = 8;
    private static final int TICKS_PER_SECOND = 20;
    private static final int MAX_SECONDS = 600;

    /** The provider's priority, or the one a node gives the pattern. */
    public static int priority(List<GraphNode> attached, int ofProvider) {
        for (GraphNode n : leaves(attached))
            if (n.kind() == NodeKind.PRIORITY)
                return (int) Math.max(Integer.MIN_VALUE + 1, Math.min(Integer.MAX_VALUE, n.values().getLong("n")));
        return ofProvider;
    }

    private static List<GraphNode> leaves(List<GraphNode> attached) {
        List<GraphNode> out = new ArrayList<>();
        for (GraphNode root : attached)
            root.leaves(out);
        return out;
    }

    /** @param read as {@link com.lumina.bridge.network.Network#readKey} */
    public static NodeSettings of(NetworkPattern pattern, List<GraphNode> attached, Function<Data, @Nullable Key> read) {
        List<NetworkPattern.Stack> slots = pattern.slots();
        Key item = pattern.item(), machine = item == null ? null : PatternMachines.of(item);
        Set<Key> catalysts = new HashSet<>(), anyData = new HashSet<>();
        boolean oneBatch = false, noWait = false, anyProduct = false;
        int maxBatch = 0;
        for (GraphNode n : leaves(attached)) {
            int slot = n.number("slot");
            Key named = slot >= 0 && slot < slots.size() ? slots.get(slot).key() : null;
            switch (n.kind()) {
                case MACHINE -> {
                    Key set = n.key("item", read);
                    if (set != null && set.kind() == Key.Kind.ITEM)
                        machine = set;
                }
                case CATALYST -> {
                    if (named != null)
                        catalysts.add(named);
                }
                case MAX_BATCH -> maxBatch = (int) Math.min(Integer.MAX_VALUE, Math.max(1, n.amount("n")));
                case ONE_BATCH -> oneBatch = true;
                case NO_WAIT -> noWait = true;
                case IGNORE_NBT -> {
                    anyProduct |= slot == NodeKind.PRODUCT;
                    if (named != null)
                        anyData.add(named);
                }
                default -> {
                }
            }
        }
        return new NodeSettings(machine, flow(attached, read), maxBatch, oneBatch, noWait, catalysts, anyData, anyProduct);
    }

    /** What a run needs and gets back: the tools its flow clicks with, one of a kind. */
    public List<Key> tools() {
        List<Key> out = new ArrayList<>();
        if (flow != null)
            for (Flow.Step step : flow.steps()) {
                Key tool = step.op() == Flow.Op.CLICK ? step.thing().key() : null;
                if (tool != null && out.stream().noneMatch(tool::sameVariety))
                    out.add(tool);
            }
        return out;
    }

    private static @Nullable Flow flow(List<GraphNode> attached, Function<Data, @Nullable Key> read) {
        for (GraphNode root : attached) {
            if (root.kind() != NodeKind.FLOW)
                continue;
            List<Flow.Step> steps = new ArrayList<>();
            for (GraphNode n : root.kids()) {
                Flow.Step step = step(n, read);
                if (step != null)
                    steps.add(step);
            }
            return steps.isEmpty() ? null : new Flow(steps);
        }
        return null;
    }

    private static <E extends Enum<E>> E at(E[] values, int i) {
        return values[Math.max(0, Math.min(values.length - 1, i))];
    }

    private static Flow.@Nullable Step step(GraphNode n, Function<Data, @Nullable Key> read) {
        Flow.Where where = where(n.values().getData("place"));
        return switch (n.kind()) {
            case PUT -> Flow.Step.put(thing(n, read), n.amount("n"), where, at(Flow.How.values(), n.number("how")));
            case TAKE -> Flow.Step.take(thing(n, read), n.amount("n"), where, at(Flow.How.values(), n.number("how")));
            case WAIT -> Flow.Step.await(at(Flow.WaitFor.values(), n.number("for")), thing(n, read), where,
                    at(Flow.Compare.values(), n.number("compare")), n.amount("n"));
            case CLICK -> {
                Key tool = n.key("item", read);
                yield Flow.Step.click(at(Flow.Click.values(), n.number("how")), tool != null && tool.kind() == Key.Kind.ITEM ? Flow.Thing.of(tool) : Flow.Thing.NONE,
                        where, n.amount("n"));
            }
            case SIGNAL -> Flow.Step.signal(where, (int) Math.min(15, n.amount("n")),
                    (int) Math.max(1, Math.min(MAX_SECONDS, n.amount("seconds"))) * TICKS_PER_SECOND);
            default -> null;
        };
    }

    private static Flow.Thing thing(GraphNode n, Function<Data, @Nullable Key> read) {
        Data t = n.values().getData("thing");
        return switch (t.getString("what")) {
            case "products" -> Flow.Thing.of(Flow.What.PRODUCTS);
            case "byproducts" -> Flow.Thing.of(Flow.What.BYPRODUCTS);
            case "slot" -> Flow.Thing.slot(Math.max(0, t.getInt("slot")));
            case "tag" -> new Flow.Thing(Flow.What.TAG, 0, null, t.getString("tag"));
            case "item" -> {
                Key key = read.apply(t.getData("item"));
                yield key == null ? Flow.Thing.NONE : Flow.Thing.of(key);
            }
            default -> Flow.Thing.of(Flow.What.INPUTS);
        };
    }

    private static Flow.Where where(Data t) {
        List<Integer> cells = new ArrayList<>();
        for (int c : t.getIntArray("cells"))
            cells.add(Math.max(-MAX_REACH, Math.min(MAX_REACH, c)));
        if (cells.size() < 3)
            cells = List.of(0, 0, 0);
        return new Flow.Where(t.getString("near"), cells, t.getInt("faces"), Math.max(0, t.getInt("gui")));
    }
}
