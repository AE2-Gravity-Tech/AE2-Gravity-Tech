package com.lumina.twinstar.graph;

import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.InputKind;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.model.StockSnapshot;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * What the nodes of the network's patterns say about one order: which patterns it may use, how often, and which one alone. Judged
 * once, before the order is planned, on the stock it is planned with; the plan does not change afterwards.
 *
 * @param rules   the patterns with nodes, by the engine's numbers
 * @param records the network's records as they were then
 * @param item    a node's setting of that name as the engine's item number; -1 = not set
 */
public record OrderRules(List<Rule> rules, Map<String, Long> records, BiFunction<GraphNode, String, Integer> item) {
    public record Rule(int[] patterns, List<GraphNode> attached) {
    }

    /** What they are judged on. {@code othersFail}: the order cannot be made without the patterns that wait for that. */
    public record Order(Snapshot snapshot, StockSnapshot stock, int target, Amount amount, boolean othersFail) {
    }

    /** Some pattern is only for when the others cannot: the order is then planned without it first. */
    public boolean hasLastResort() {
        return rules.stream().anyMatch(r -> r.attached().stream().anyMatch(n -> n.any(k -> k.kind() == NodeKind.LAST_RESORT)));
    }

    /** Adds what the nodes say to the order's own limits. */
    public void apply(Order order, Overlay to) {
        for (Rule rule : rules)
            for (int p : rule.patterns()) {
                Pattern pattern = order.snapshot().pattern(p);
                if (pattern != null)
                    apply(rule, p, pattern, order, to);
            }
    }

    private void apply(Rule rule, int p, Pattern pattern, Order order, Overlay to) {
        for (GraphNode root : rule.attached()) {
            Boolean holds = holds(root, pattern, order);
            if (holds != null && holds == root.values().getBoolean("skip")) {
                to.disabled.set(p);
                return;
            }
        }
        for (GraphNode root : rule.attached())
            root.any(n -> {
                limit(n, p, pattern, order, to);
                return false;
            });
    }

    private void limit(GraphNode n, int p, Pattern pattern, Order order, Overlay to) {
        switch (n.kind()) {
            case MAX_RUNS -> to.maxRuns.merge(p, Amount.of(n.amount("n")), Amount::min);
            case KEEP -> {
                int kept = item.apply(n, "item");
                Amount perRun = kept < 0 ? Amount.ZERO : pattern.consumedAmountOf(kept);
                if (perRun.signum() > 0 && !order.stock().isInfinite(kept))
                    to.maxRuns.merge(p, order.stock().stock(kept).sub(Amount.of(n.amount("n"))).clampNonNegative().div(perRun), Amount::min);
            }
            case ONLY_THIS -> {
                for (int o = 0; o < pattern.outputCount(); o++)
                    if (!pattern.isByproduct(o))
                        to.onlyPattern.putIfAbsent(pattern.outputItem(o), p);
            }
            default -> {
            }
        }
    }

    /** Whether a condition or a group of them holds; null for what is no condition. */
    private @Nullable Boolean holds(GraphNode n, Pattern pattern, Order order) {
        return switch (n.kind()) {
            case ALL, ANY -> {
                Boolean all = null;
                for (GraphNode kid : n.kids()) {
                    Boolean one = holds(kid, pattern, order);
                    if (one != null)
                        all = all == null ? one : n.kind() == NodeKind.ALL ? all && one : all || one;
                }
                yield all;
            }
            case COMPARE -> compares(n, order);
            case ORDERED -> item.apply(n, "item") == order.target();
            case CRAFTABLE -> {
                int wanted = item.apply(n, "item");
                yield wanted >= 0 && order.snapshot().producers(wanted).length > 0;
            }
            case IN_STOCK -> isInStock(pattern, order.stock());
            case LAST_RESORT -> order.othersFail();
            default -> null;
        };
    }

    private boolean compares(GraphNode n, Order order) {
        Amount value;
        switch (n.number("source")) {
            case 1 -> value = order.amount();
            case 2 -> value = Amount.of(records.getOrDefault(n.values().getString("name").trim(), 0L));
            default -> {
                int of = item.apply(n, "item");
                if (of >= 0 && order.stock().isInfinite(of))
                    return n.number("compare") == 0;        // more than any number
                value = of < 0 ? Amount.ZERO : order.stock().stock(of);
            }
        }
        int c = value.compareTo(Amount.of(n.amount("n")));
        return switch (n.number("compare")) {
            case 0 -> c >= 0;
            case 1 -> c < 0;
            default -> c == 0;
        };
    }

    /** The materials of one run are all there. */
    private static boolean isInStock(Pattern pattern, StockSnapshot stock) {
        for (int s = 0; s < pattern.inputCount(); s++) {
            boolean there = has(stock, pattern.inputItem(s), pattern, s);
            for (int a = 0; a < pattern.alternativeCount(s) && !there; a++)
                there = has(stock, pattern.alternative(s, a), pattern, s);
            if (!there)
                return false;
        }
        return true;
    }

    private static boolean has(StockSnapshot stock, int item, Pattern pattern, int slot) {
        // slots with the same material need it together
        Amount need = pattern.inputKind(slot) == InputKind.CONSUME && pattern.inputItem(slot) == item
                ? pattern.consumedAmountOf(item) : pattern.inputAmount(slot);
        return stock.isInfinite(item) || stock.stock(item).compareTo(need) >= 0;
    }
}
