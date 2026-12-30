package com.lumina.twinstar.algorithm.execution;

import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.InputKind;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.planning.CycleContract;
import com.lumina.twinstar.algorithm.planning.LoopGroups;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * When a job may start a pattern's runs. Two rules, nothing else:
 * <ul>
 * <li>a loop's patterns run in the loop's order ({@link CycleContract}), step after step;</li>
 * <li>outside consumers wait for the order to finish unless their sole input
 * is never needed by a loop.</li>
 * </ul>
 * Everything else runs whenever its materials are there. Which loop is in which step is the job's to keep (and save);
 * here is what follows from the plan alone.
 */
final class OrderGates {
    /** no order of its own */
    static final int NONE = Integer.MIN_VALUE;

    // Per job, kept across partial dispatches and saved alongside the current step.
    final Map<Integer, Amount> roundsLeft = new HashMap<>();
    private final Map<Integer, Integer> orderOf = new HashMap<>();
    private final Map<Integer, int[]> waitsFor = new HashMap<>();

    OrderGates(Map<Integer, CycleContract> contracts, Snapshot snap, int[] patterns) {
        if (contracts.isEmpty())
            return;
        contracts.forEach((key, c) -> {
            for (int p : c.patterns())
                orderOf.put(p, key);
        });
        // If the entire job follows one order, there is no outside consumer to gate.
        if (contracts.size() == 1 && orderOf.size() == patterns.length && allOrdered(patterns))
            return;
        // A downstream step with just one ordinary input can stream a pure
        // output immediately. Never release a carrier, tool, catalyst or substitute.
        Set<Integer> needed = new HashSet<>();
        for (int p : orderOf.keySet()) {
            Pattern pat = snap.pattern(p);
            for (int slot = 0; slot < pat.inputCount(); slot++) {
                needed.add(pat.inputItem(slot));
                for (int a = 0; a < pat.alternativeCount(slot); a++)
                    needed.add(pat.alternative(slot, a));
            }
        }
        int[][] takers = LoopGroups.takers(snap, patterns);
        Map<Integer, List<Integer>> waits = new LinkedHashMap<>();
        for (int j = 0; j < patterns.length; j++) {
            int key = orderOf(patterns[j]);
            if (key == NONE)
                continue;
            for (int k : takers[j]) {
                if (orderOf(patterns[k]) == key)
                    continue;
                Pattern consumer = snap.pattern(patterns[k]);
                if (orderOf(patterns[k]) == NONE && consumer.inputCount() == 1
                        && consumer.inputKind(0) == InputKind.CONSUME && consumer.alternativeCount(0) == 0
                        && !needed.contains(consumer.inputItem(0)))
                    continue;
                List<Integer> l = waits.computeIfAbsent(patterns[k], x -> new ArrayList<>(1));
                if (!l.contains(key))
                    l.add(key);
            }
        }
        waits.forEach((p, l) -> waitsFor.put(p, l.stream().mapToInt(Integer::intValue).toArray()));
    }

    private boolean allOrdered(int[] patterns) {
        for (int p : patterns)
            if (!orderOf.containsKey(p))
                return false;
        return true;
    }

    /** The key of the order {@code pattern} is in, {@link #NONE} when it is in none. */
    int orderOf(int pattern) {
        return orderOf.isEmpty() ? NONE : orderOf.getOrDefault(pattern, NONE);
    }

    /**
     * How many of {@code n} runs of {@code pattern} may start now. {@code step} and {@code left}: for every order still
     * running its step and the runs left of it.
     */
    Amount cap(Map<Integer, CycleContract> contracts, Map<Integer, Integer> step, Map<Integer, Amount> left, int pattern, Amount n) {
        return cap(contracts, step, left, pattern, orderOf(pattern), n);
    }

    Amount cap(Map<Integer, CycleContract> contracts, Map<Integer, Integer> step, Map<Integer, Amount> left,
               int pattern, int order, Amount n) {
        int[] waits = waitsFor.isEmpty() ? null : waitsFor.get(pattern);
        if (waits != null)
            for (int key : waits)
                if (step.containsKey(key))
                    return Amount.ZERO;
        Integer at = order == NONE ? null : step.get(order);
        if (at == null)
            return n;
        return contracts.get(order).patterns()[at] == pattern ? n.min(left.get(order)) : Amount.ZERO;
    }

    /** What moved on after runs were started: nothing, the order's next step, or the end of the order. */
    enum Moved {
        NOTHING, NEXT_STEP, ORDER_DONE
    }

    Moved advance(Map<Integer, CycleContract> contracts, Map<Integer, Integer> step, Map<Integer, Amount> left, int pattern, Amount n) {
        return advanceOrder(contracts, step, left, orderOf(pattern), n);
    }

    Moved advanceOrder(Map<Integer, CycleContract> contracts, Map<Integer, Integer> step,
                       Map<Integer, Amount> left, int key, Amount n) {
        if (key == NONE || !step.containsKey(key))
            return Moved.NOTHING;
        Amount rest = left.get(key).sub(n);
        if (rest.signum() > 0) {
            left.put(key, rest);
            return Moved.NOTHING;
        }
        CycleContract c = contracts.get(key);
        int next = step.get(key) + 1;
        if (next == c.end() && c.rounds().compareTo(1) > 0) {
            Amount rounds = roundsLeft.getOrDefault(key, c.rounds()).sub(Amount.ONE);
            if (rounds.isPositive()) {
                roundsLeft.put(key, rounds);
                next = c.begin();
            } else
                roundsLeft.remove(key);
        }
        if (next >= c.patterns().length) {
            step.remove(key);
            left.remove(key);
            return Moved.ORDER_DONE;
        }
        step.put(key, next);
        left.put(key, c.batches()[next]);
        return Moved.NEXT_STEP;
    }
}
