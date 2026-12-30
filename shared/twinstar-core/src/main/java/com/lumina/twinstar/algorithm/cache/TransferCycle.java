package com.lumina.twinstar.algorithm.cache;

import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.InputKind;
import com.lumina.twinstar.algorithm.model.LogMath;
import com.lumina.twinstar.algorithm.model.Pattern;
import org.jetbrains.annotations.Nullable;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Sparse elimination for a policy with one internal dependency per row.
 * Measure each item in batches consumed by its successor. Every row then
 * has the form factor[i] * runs[i] - runs[i+1], with integral factors.
 * External feeds and local growth may occur at any number of vertices.
 */
final class TransferCycle {
    private final int[] members, patterns;
    private final Amount[] units, factors;
    private final Amount product;

    private TransferCycle(int[] members, int[] patterns, Amount[] units, Amount[] factors, Amount product) {
        this.members = members;
        this.patterns = patterns;
        this.units = units;
        this.factors = factors;
        this.product = product;
    }

    /** When classifying growth, all inputs outside the ring must already be obtainable. */
    static @Nullable TransferCycle find(TheoryLayer layer, int[] group, @Nullable BitSet obtainable) {
        if (group.length < 2)
            return null;
        Map<Integer, Integer> next = new HashMap<>();
        for (int m : group)
            next.put(m, -1);
        Map<Integer, Amount> consumed = new HashMap<>();
        for (int m : group) {
            if (layer.mined.get(m) || layer.producers[m].length != 1)
                return null;
            Pattern p = layer.patterns.get(layer.producers[m][0]);
            if (p.outputCount() != 1 || p.outputItem(0) != m || p.isByproduct(0) || !p.outputAmount(0).isPositive())
                return null;
            int from = -1;
            for (int slot = 0; slot < p.inputCount(); slot++) {
                if (p.inputKind(slot) != InputKind.CONSUME || p.alternativeCount(slot) != 0)
                    return null;
                int item = p.inputItem(slot);
                if (next.containsKey(item)) {
                    if (from >= 0 || !p.inputAmount(slot).isPositive())
                        return null;
                    from = item;
                    consumed.put(item, p.inputAmount(slot));
                } else if (obtainable != null && !obtainable.get(item))
                    return null;
            }
            if (from < 0 || next.put(from, m) != -1)
                return null;
        }
        int n = group.length;
        int[] members = new int[n], patterns = new int[n];
        Amount[] units = new Amount[n], factors = new Amount[n];
        Amount product = Amount.ONE;
        int at = group[0];
        for (int i = 0; i < n; i++) {
            if (i > 0 && at == group[0])
                return null;
            members[i] = at;
            patterns[i] = layer.producers[at][0];
            Amount made = layer.patterns.get(patterns[i]).outputAmount(0);
            units[i] = consumed.get(at);
            factors[i] = made.div(units[i]);
            if (!factors[i].mul(units[i]).equals(made))
                return null;
            product = product.mul(factors[i]);
            at = next.get(at);
        }
        return product.compareTo(1) > 0 ? new TransferCycle(members, patterns, units, factors, product) : null;
    }

    /** Batch costs satisfy f[i] C[i] = C[i-1] + feed[i]. Eliminate once
     * around the component, then substitute forward. The same algebra
     * applies independently to each raw material in the bill. */
    void publish(TheoryLayer layer) {
        int n = members.length;
        double cost = LogMath.ZERO;
        Map<Integer, Double> bom = new TreeMap<>();
        int level = 1;
        boolean seeded = false;
        double weight = -product.sub(Amount.ONE).log10();
        for (int i = 0; i < n; i++) {
            int m = members[i];
            seeded |= layer.infinite.get(m) || !layer.noStock.get(m);
            Pattern p = layer.patterns.get(patterns[i]);
            for (int t = 0; t < p.inputCount(); t++) {
                int input = p.inputItem(t);
                if (input != members[(i + n - 1) % n])
                    level = Math.max(level, layer.level[input] + 1);
            }
            cost = addFeed(layer, i, weight, cost, bom);
            weight += factors[i].log10();
        }
        int[] keys = bom.keySet().stream().mapToInt(Integer::intValue).toArray();
        for (int i = 0; i < n; i++) {
            int m = members[i];
            cost = addFeed(layer, i, 0, cost, bom);
            double logFactor = factors[i].log10();
            cost -= logFactor;
            double unit = units[i].log10();
            double[] values = new double[keys.length];
            for (int j = 0; j < keys.length; j++) {
                double batch = bom.get(keys[j]) - logFactor;
                bom.put(keys[j], batch);
                values[j] = batch - unit;
            }
            layer.level[m] = level;
            layer.best[m] = patterns[i];
            layer.logCost[m] = seeded ? cost - unit : Math.max(cost - unit, TheoryLayer.LOG_HIGH);
            layer.bomItems[m] = keys;
            layer.bomLog[m] = values;
        }
        for (int p : patterns) {
            layer.computeRunCost(p);
            layer.computePatBom(p);
        }
        layer.building.add(Scc.transfers(members, patterns, units, factors));
    }

    private double addFeed(TheoryLayer layer, int i, double weight, double cost, Map<Integer, Double> bom) {
        Pattern pattern = layer.patterns.get(patterns[i]);
        int previous = members[(i + members.length - 1) % members.length];
        for (int t = 0; t < pattern.inputCount(); t++) {
            int input = pattern.inputItem(t);
            if (input == previous)
                continue;
            double scale = pattern.inputAmount(t).log10() + weight;
            cost = LogMath.add(cost, LogMath.mul(scale, layer.logCost[input]));
            for (int j = 0; j < layer.bomItems[input].length; j++)
                bom.merge(layer.bomItems[input][j], layer.bomLog[input][j] + scale, LogMath::add);
        }
        return cost;
    }
}
