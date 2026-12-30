package com.lumina.twinstar.algorithm.planning;

import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Forward scheduling for arbitrary production graphs. Park a recipe on
 * its first unavailable input, and wake it only when that input changes.
 * Failure of this greedy schedule leaves the exact search to choose among
 * competing consumers. Inputs with no producers were checked in total.
 */
final class ForwardOrder {
    private final LoopSearch s;
    private final Amount[] left, stock;
    private final int[] waiting, next, last;
    private final boolean[] produced;
    private final ArrayDeque<Integer> ready = new ArrayDeque<>();
    private final List<LoopSearch.Step> steps = new ArrayList<>();
    private boolean compressed;

    ForwardOrder(LoopSearch s, Amount[] runs, Amount[] start) {
        this.s = s;
        left = runs.clone();
        stock = start.clone();
        waiting = new int[s.size];
        next = new int[s.n];
        last = new int[s.n];
        Arrays.fill(waiting, -1);
        Arrays.fill(last, -1);
        produced = new boolean[s.size];
        for (int j = 0; j < s.n; j++) {
            if (left[j].isZero())
                continue;
            ready.add(j);
            for (int t = 0; t < s.item[j].length; t++)
                if (s.gives[j][t].isPositive())
                    produced[s.item[j][t]] = true;
        }
    }

    @Nullable List<LoopSearch.Step> order(Deadline dl) {
        check:
        while (!ready.isEmpty()) {
            dl.checkHard();
            int j = ready.remove();
            if (left[j].isZero())
                continue;
            Amount batch = left[j];
            for (int t = 0; t < s.item[j].length; t++) {
                int i = s.item[j][t];
                if (s.holds[j][t].isPositive() || (produced[i] && s.lasts[j][t] > 0))
                    return null;
                Amount in = s.eats[j][t];
                if (!produced[i] || in.isZero())
                    continue;
                if (stock[i].compareTo(in) < 0) {
                    next[j] = waiting[i];
                    waiting[i] = j;
                    continue check;
                }
                Amount loss = in.sub(s.gives[j][t]);
                if (loss.isPositive())
                    batch = batch.min(stock[i].sub(in).div(loss).add(1));
            }
            int begin = last[j];
            if (!compressed && begin >= 0 && steps.size() - begin > 1
                    && steps.get(begin).batch().equals(batch) && repeat(begin)) {
                // A jump changes several inputs. Rebuild the frontier once.
                compressed = true;
                Arrays.fill(waiting, -1);
                ready.clear();
                for (int k = 0; k < s.n; k++)
                    if (left[k].isPositive())
                        ready.add(k);
                continue;
            }
            last[j] = steps.size();
            steps.add(new LoopSearch.Step(j, batch));
            left[j] = left[j].sub(batch);
            for (int t = 0; t < s.item[j].length; t++) {
                int i = s.item[j][t];
                if (!produced[i])
                    continue;
                Amount delta = s.gives[j][t].sub(s.eats[j][t]).mul(batch);
                stock[i] = stock[i].add(delta);
                if (delta.isPositive())
                    while (waiting[i] >= 0) {
                        int k = waiting[i];
                        waiting[i] = next[k];
                        ready.add(k);
                    }
            }
            if (left[j].isPositive())
                ready.add(j);
        }
        for (Amount a : left)
            if (a.isPositive())
                return null;
        return steps;
    }

    /** A witnessed segment that restores every intermediate can be replayed
     * by induction. Its length and topology are immaterial. Only one span
     * can be encoded in a contract. */
    private boolean repeat(int begin) {
        int end = steps.size();
        Amount[] delta = LoopSearch.zeros(s.size);
        Amount rounds = left[steps.get(begin).j()];
        for (int k = begin; k < end; k++) {
            LoopSearch.Step step = steps.get(k);
            int j = step.j();
            if (last[j] != k)
                return false;
            rounds = rounds.min(left[j].div(step.batch()));
            if (rounds.compareTo(1) <= 0)
                return false;
            for (int t = 0; t < s.item[j].length; t++) {
                int i = s.item[j][t];
                if (produced[i])
                    delta[i] = delta[i].add(s.gives[j][t].sub(s.eats[j][t]).mul(step.batch()));
            }
        }
        for (Amount d : delta)
            if (d.signum() < 0)
                return false;
        for (int i = 0; i < s.size; i++)
            stock[i] = stock[i].add(delta[i].mul(rounds));
        for (int k = begin; k < end; k++) {
            LoopSearch.Step step = steps.get(k);
            int j = step.j();
            left[j] = left[j].sub(step.batch().mul(rounds));
            steps.add(k == begin ? new LoopSearch.Step(j, step.batch(), end - begin, rounds) : step);
        }
        return true;
    }
}
