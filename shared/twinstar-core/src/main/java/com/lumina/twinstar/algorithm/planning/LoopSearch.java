package com.lumina.twinstar.algorithm.planning;

import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.InputKind;
import com.lumina.twinstar.algorithm.model.Pattern;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.IntUnaryOperator;

/**
 * The order the patterns of a loop run in, for run counts already known. Try a forward schedule, then
 * resolve competing inputs with a depth-first search walked backwards from
 * the finished state (a run is taken back when its products are there), read the other way round an order that never
 * lacks anything. The same search for a loop of two items and of hundreds.
 * <p>
 * Pruned three ways, none of which loses an answer:
 * <ul>
 * <li>no choice: a run that takes nothing any other unfinished pattern needs (or gives back at least as much) is
 * taken at once;</li>
 * <li>give up early: even if nothing were used up, some pattern could never be reached;</li>
 * <li>a state already searched and failed is not searched again.</li>
 * </ul>
 * A search that wanders starts again with the choices shuffled (a fixed seed: the same order gives the same answer),
 * more branches allowed each time, the failed states kept.
 * <p>
 * Works on the items {@code index} gives a place to (the loop's members); the others are taken to be there.
 */
final class LoopSearch {
    /** {@code batch} runs of pattern {@code j} (its place in the list given), one after another. */
    record Step(int j, Amount batch, int span, Amount rounds) {
        Step(int j, Amount batch) {
            this(j, batch, 1, Amount.ONE);
        }
    }

    /** Branch points past which a search without a deadline gives up. */
    private static final long MAX_BRANCHES = 2_000_000;

    final int size;
    final int n;
    final int[][] item;             // per pattern: the places it touches
    final Amount[][] eats;          // used up per run (a tool: see lasts)
    final Amount[][] gives;         // made per run
    final Amount[][] holds;         // must be there, is not used up
    final int[][] lasts;            // tool durability, 0 = plain
    private final int[][] takenFrom;        // per place: patterns whose taking back needs it (they make or hold it)

    LoopSearch(Snapshot snap, int[] patterns, IntUnaryOperator index, int size) {
        this.size = size;
        n = patterns.length;
        item = new int[n][];
        eats = new Amount[n][];
        gives = new Amount[n][];
        holds = new Amount[n][];
        lasts = new int[n][];
        for (int j = 0; j < n; j++) {
            Pattern p = snap.pattern(patterns[j]);
            int[] at = new int[p.inputCount() + p.outputCount()];
            int m = 0;
            for (int slot = 0; slot < p.inputCount(); slot++)
                m = add(at, m, index.applyAsInt(p.inputItem(slot)));
            for (int o = 0; o < p.outputCount(); o++)
                m = add(at, m, index.applyAsInt(p.outputItem(o)));
            item[j] = m == at.length ? at : Arrays.copyOf(at, m);
            eats[j] = zeros(m);
            gives[j] = zeros(m);
            holds[j] = zeros(m);
            lasts[j] = new int[m];
            for (int slot = 0; slot < p.inputCount(); slot++) {
                int i = index.applyAsInt(p.inputItem(slot));
                if (i < 0)
                    continue;
                int t = position(at, m, i);
                InputKind kind = p.inputKind(slot);
                if (kind == InputKind.CONSUME || (kind == InputKind.TOOL && p.inputDurability(slot) <= 0)) {
                    eats[j][t] = eats[j][t].add(p.inputAmount(slot));
                } else if (kind == InputKind.TOOL) {
                    eats[j][t] = eats[j][t].add(Amount.ONE);
                    lasts[j][t] = p.inputDurability(slot);
                } else {
                    holds[j][t] = holds[j][t].max(p.inputAmount(slot));
                }
            }
            for (int o = 0; o < p.outputCount(); o++) {
                int i = index.applyAsInt(p.outputItem(o));
                if (i >= 0) {
                    int t = position(at, m, i);
                    gives[j][t] = gives[j][t].add(p.outputAmount(o));
                }
            }
        }
        int[] count = new int[size];
        for (int j = 0; j < n; j++)
            for (int t = 0; t < item[j].length; t++)
                if (gives[j][t].isPositive() || holds[j][t].isPositive())
                    count[item[j][t]]++;
        takenFrom = new int[size][];
        int[] empty = new int[0];
        for (int i = 0; i < size; i++)
            takenFrom[i] = count[i] == 0 ? empty : new int[count[i]];
        for (int j = n - 1; j >= 0; j--)
            for (int t = 0; t < item[j].length; t++)
                if (gives[j][t].isPositive() || holds[j][t].isPositive()) {
                    int i = item[j][t];
                    takenFrom[i][--count[i]] = j;
                }
    }

    private static int position(int[] at, int m, int i) {
        for (int t = 0; t < m; t++)
            if (at[t] == i)
                return t;
        return -1;
    }

    private static int add(int[] at, int m, int i) {
        if (i >= 0 && position(at, m, i) < 0)
            at[m++] = i;
        return m;
    }

    static Amount[] zeros(int m) {
        Amount[] a = new Amount[m];
        Arrays.fill(a, Amount.ZERO);
        return a;
    }

    Amount used(int j, int t, Amount runs) {
        return lasts[j][t] > 0 ? runs.ceilDiv(lasts[j][t]) : eats[j][t].mul(runs);
    }

    /**
     * An order that runs everything in {@code runs} from at most {@code start}, in forward order; null when there is
     * none, or none was found before {@code dl}.
     */
    @Nullable List<Step> find(Amount[] runs, Amount[] start, Deadline dl) {
        return find(runs, start, dl, MAX_BRANCHES);
    }

    /** As above, giving up after {@code maxBranches} branch points. */
    @Nullable List<Step> find(Amount[] runs, Amount[] start, Deadline dl, long maxBranches) {
        return find(runs, start, dl, maxBranches, false);
    }

    /** A runnable schedule may tie up otherwise useful stock. During seed
     * selection work back from the required outputs if there is a choice
     * of starter. A compressed witness already avoids expanding repeated
     * demand and must not be flattened by the reverse walk. */
    @Nullable List<Step> selectSeeds(Amount[] runs, Amount[] start, Deadline dl) {
        return find(runs, start, dl, MAX_BRANCHES, true);
    }

    private @Nullable List<Step> find(Amount[] runs, Amount[] start, Deadline dl,
                                      long maxBranches, boolean selecting) {
        dl.checkHard();
        if (!allCanStart(runs, start))
            return null;
        Amount[] end = start.clone();
        for (int j = 0; j < n; j++)
            for (int t = 0; t < item[j].length; t++)
                end[item[j][t]] = end[item[j][t]].add(gives[j][t].mul(runs[j])).sub(used(j, t, runs[j]));
        for (Amount a : end)
            if (a.signum() < 0)
                return null;
        List<Step> forward = new ForwardOrder(this, runs, start).order(dl);
        if (forward != null && !runsFrom(forward, start))
            forward = null;
        if (forward != null && (!selecting || forward.stream().anyMatch(step -> step.span() > 1)
                || Arrays.stream(start).filter(Amount::isPositive).limit(2).count() < 2))
            return forward;
        if (forward == null && !canOpen(runs, start, dl))
            return null;
        Set<Long> dead = new HashSet<>();
        long branchLimit = Math.max(100, 2L * n);
        long spent = 0;
        for (int seed = 0; ; seed++) {
            Walk w = new Walk(runs, end, dead, seed == 0 ? null : new Random(seed), branchLimit, dl);
            Boolean found = w.run();
            if (Boolean.TRUE.equals(found)) {
                List<Step> steps = new ArrayList<>(w.logged);
                for (int at = w.logged - 1; at >= 0; at--)
                    steps.add(new Step(w.logJ[at], w.logN[at]));
                // A failed forward replay is not evidence of missing inventory.
                if (!runsFrom(steps, start))
                    throw new IllegalStateException("Cycle order failed forward validation");
                return steps;
            }
            spent += w.branches;
            if (found != null)
                return forward;
            if (dl.softPassed() || spent > maxBranches) {
                if (forward != null)
                    return forward;
                // A bounded attempt at returning a loan may keep its last proven order.
                if (maxBranches == MAX_BRANCHES)
                    throw new Deadline.PlanTimeoutException();
                return null;
            }
            branchLimit += branchLimit * 3 / 10;
        }
    }

    /** Find a self-covering prefix that increases a scarce input. A richer state
     * at equal or smaller depth can perform every continuation of a poorer
     * one. Bound speculative work, since the inventory space can be infinite. */
    @Nullable List<Integer> cover(Amount[] start, Amount[] goal, Deadline dl) {
        record Node(Amount[] stock, Node parent, int pattern) {}
        ArrayDeque<Node> queue = new ArrayDeque<>();
        List<Amount[]> seen = new ArrayList<>();
        queue.add(new Node(start, null, -1));
        seen.add(start);
        long work = 0;
        while (!queue.isEmpty()) {
            dl.checkHard();
            Node here = queue.remove();
            next:
            for (int j = 0; j < n; j++) {
                if ((work += item[j].length) > MAX_BRANCHES || dl.softPassed())
                    return null;
                for (int t = 0; t < item[j].length; t++)
                    if (here.stock[item[j][t]].compareTo(eats[j][t]) < 0)
                        continue next;
                Amount[] after = here.stock.clone();
                for (int t = 0; t < item[j].length; t++) {
                    int i = item[j][t];
                    after[i] = after[i].sub(eats[j][t]).add(gives[j][t]);
                }
                Node node = new Node(after, here, j);
                if (covers(after, start) && improves(after, start, goal)) {
                    List<Integer> path = new ArrayList<>();
                    for (; node.parent != null; node = node.parent)
                        path.add(node.pattern);
                    java.util.Collections.reverse(path);
                    return path;
                }
                for (Amount[] prior : seen) {
                    if ((work += size) > MAX_BRANCHES)
                        return null;
                    if (covers(prior, after))
                        continue next;
                }
                seen.add(after);
                queue.add(node);
            }
        }
        return null;
    }

    private boolean improves(Amount[] after, Amount[] start, Amount[] goal) {
        for (int i = 0; i < size; i++)
            if (goal[i].compareTo(start[i]) > 0 && after[i].compareTo(start[i]) > 0)
                return true;
        return false;
    }

    private boolean covers(Amount[] have, Amount[] want) {
        for (int i = 0; i < size; i++)
            if (have[i].compareTo(want[i]) < 0)
                return false;
        return true;
    }

    /** A relaxed closure can spend the same starter on competing recipes.
     * Charge one real first run, then relax the remainder. Each possible first
     * move must fail before the whole order can be ruled out. */
    private boolean canOpen(Amount[] runs, Amount[] start, Deadline dl) {
        Amount[] left = runs.clone();
        next:
        for (int j = 0; j < n; j++) {
            if (!runs[j].isPositive())
                continue;
            for (int t = 0; t < item[j].length; t++)
                if (start[item[j][t]].compareTo(eats[j][t].max(holds[j][t])) < 0)
                    continue next;
            dl.checkHard();
            Amount[] after = start.clone();
            for (int t = 0; t < item[j].length; t++) {
                int i = item[j][t];
                // Tool wear is shared across runs, so relax it here too.
                if (lasts[j][t] == 0)
                    after[i] = after[i].sub(eats[j][t]);
                after[i] = after[i].add(gives[j][t]);
            }
            left[j] = runs[j].sub(Amount.ONE);
            if (closure(left, after, false))
                return true;
            left[j] = runs[j];
        }
        return false;
    }

    /** Even if nothing were used up, can every pattern still to run ever start from {@code start}? */
    private boolean allCanStart(Amount[] runs, Amount[] start) {
        return closure(runs, start, false);
    }

    /**
     * Pretending nothing is used up, whether every pattern with runs left is reached. Forwards a run needs what it
     * eats or holds and adds what it gives; {@code backwards} it needs what it gives and holds and adds what it ate.
     */
    private boolean closure(Amount[] left, Amount[] inv, boolean backwards) {
        Amount[] could = inv.clone();
        // Inventory only grows here. Each unfinished pattern is either ready
        // to check or parked on its first unmet input, never on two lists.
        int[] waiting = new int[size], next = new int[n];
        Arrays.fill(waiting, -1);
        int ready = -1, open = 0;
        for (int j = n - 1; j >= 0; j--) {
            if (left[j].isPositive()) {
                next[j] = ready;
                ready = j;
                open++;
            }
        }
        check:
        while (ready >= 0) {
            int j = ready;
            ready = next[j];
            for (int t = 0; t < item[j].length; t++) {
                int id = item[j][t];
                Amount one = backwards ? gives[j][t].add(holds[j][t])
                        : (lasts[j][t] > 0 ? Amount.ONE : eats[j][t]).max(holds[j][t]);
                if (could[id].compareTo(one) < 0) {
                    next[j] = waiting[id];
                    waiting[id] = j;
                    continue check;
                }
            }
            open--;
            for (int t = 0; t < item[j].length; t++) {
                Amount more = backwards ? used(j, t, left[j]) : gives[j][t].mul(left[j]);
                if (more.isZero())
                    continue;
                int id = item[j][t];
                could[id] = could[id].add(more);
                while (waiting[id] >= 0) {
                    int w = waiting[id];
                    waiting[id] = next[w];
                    next[w] = ready;
                    ready = w;
                }
            }
        }
        return open == 0;
    }

    private boolean runsFrom(List<Step> steps, Amount[] start) {
        Amount[] need = needed(steps);
        for (int i = 0; i < size; i++)
            if (start[i].compareTo(need[i]) < 0)
                return false;
        return true;
    }

    /** Maximum prefix deficit. In a repeated segment only external inputs have
     * negative net change, so their worst prefix is on the last lap. */
    Amount[] needed(List<Step> steps) {
        Amount[] need = zeros(size), net = zeros(size), wear = zeros(size);
        for (int at = 0; at < steps.size(); ) {
            Step head = steps.get(at);
            Amount[] before = head.span() > 1 ? net.clone() : null;
            for (int k = 0; k < head.span(); k++) {
                Step step = steps.get(at++);
                int j = step.j();
                Amount n = step.batch();
                for (int t = 0; t < item[j].length; t++) {
                    int i = item[j][t];
                    Amount consumption, want;
                    if (lasts[j][t] > 0) {
                        // A tool is charged when first used, even across batch boundaries.
                        // ForwardOrder repeats only external tools, so charge all laps here.
                        Amount after = wear[i].add(n.mul(head.rounds()));
                        consumption = used(j, t, after).sub(used(j, t, wear[i]));
                        wear[i] = after;
                        want = consumption;
                        if (before != null)
                            before[i] = before[i].sub(consumption);
                    } else {
                        Amount in = eats[j][t];
                        consumption = in.mul(n);
                        Amount loss = in.sub(gives[j][t]).clampNonNegative();
                        want = in.add(loss.mul(n.sub(Amount.ONE)));
                    }
                    need[i] = need[i].max(want.max(holds[j][t]).sub(net[i]));
                    net[i] = net[i].add(gives[j][t].mul(n)).sub(consumption);
                }
            }
            if (before != null) {
                for (int i = 0; i < size; i++) {
                    Amount extra = net[i].sub(before[i]).mul(head.rounds().sub(Amount.ONE));
                    net[i] = net[i].add(extra);
                    need[i] = need[i].max(Amount.ZERO.sub(net[i]));
                }
            }
        }
        return need;
    }

    private static final class Frame {
        int depth;
        long hash;
        int[] j;
        Amount[] batch;
        int next, count;
    }

    /** One search, from the finished state back. */
    private final class Walk {
        private final Amount[] left, inv;
        private final int[] alive;          // per place: unfinished patterns whose taking back needs it
        private final Set<Long> dead;
        private final @Nullable Random shuffle;
        private final long branchLimit;
        private final Deadline dl;
        private final int[] ring = new int[n + 1];
        private final boolean[] queued = new boolean[n];
        private int head, waiting, todo;
        private long hash;
        int[] logJ = new int[64];
        Amount[] logN = new Amount[64];
        int logged;
        long branches;

        Walk(Amount[] runs, Amount[] end, Set<Long> dead, @Nullable Random shuffle, long branchLimit, Deadline dl) {
            this.dead = dead;
            this.shuffle = shuffle;
            this.branchLimit = branchLimit;
            this.dl = dl;
            left = runs.clone();
            inv = end.clone();
            alive = new int[size];
            for (int j = 0; j < n; j++) {
                if (left[j].signum() <= 0)
                    continue;
                todo++;
                count(j, 1);
                hash ^= mix(j, left[j]);
            }
        }

        private void count(int j, int by) {
            for (int t = 0; t < item[j].length; t++)
                if (gives[j][t].signum() > 0 || holds[j][t].signum() > 0)
                    alive[item[j][t]] += by;
        }

        private long mix(int j, Amount a) {
            long v = (j + 1) * 0x9E3779B97F4A7C15L + a.hashCode() * 0xC2B2AE3D27D4EB4FL;
            v ^= v >>> 31;
            v *= 0xBF58476D1CE4E5B9L;
            return v ^ (v >>> 29);
        }

        private void push(int j) {
            if (!queued[j]) {
                queued[j] = true;
                ring[(head + waiting++) % ring.length] = j;
            }
        }

        /** How many runs of j can be taken back at once. */
        private Amount most(int j) {
            Amount batch = left[j];
            for (int t = 0; t < item[j].length; t++) {
                Amount made = gives[j][t];
                // taking a run back removes its products; what is left must still show what has to be there before it
                Amount spare = inv[item[j][t]].sub(holds[j][t]);
                if (spare.compareTo(made) < 0)
                    return Amount.ZERO;
                Amount back = lasts[j][t] > 0 ? Amount.ZERO : eats[j][t];
                if (made.compareTo(back) > 0)
                    batch = batch.min(spare.sub(made).div(made.sub(back)).add(Amount.ONE));
            }
            return batch;
        }

        private Amount recovered(int j, int t, Amount batch) {
            return lasts[j][t] == 0 ? used(j, t, batch)
                    : used(j, t, left[j]).sub(used(j, t, left[j].sub(batch)));
        }

        private void fire(int j, Amount batch) {
            if ((logged & 255) == 0)
                dl.checkHard();
            if (logged >= 1_000_000)
                throw new Deadline.PlanTimeoutException();
            if (logged == logJ.length) {
                logJ = Arrays.copyOf(logJ, logged * 2);
                logN = Arrays.copyOf(logN, logged * 2);
            }
            logJ[logged] = j;
            logN[logged++] = batch;
            for (int t = 0; t < item[j].length; t++) {
                int i = item[j][t];
                Amount before = inv[i];
                inv[i] = before.sub(gives[j][t].mul(batch)).add(recovered(j, t, batch));
                if (inv[i].compareTo(before) > 0)
                    for (int k : takenFrom[i])
                        push(k);            // what grew may let others be taken back
            }
            hash ^= mix(j, left[j]);
            left[j] = left[j].sub(batch);
            hash ^= mix(j, left[j]);
            if (left[j].signum() == 0) {
                todo--;
                count(j, -1);
                for (int t = 0; t < item[j].length; t++)
                    if (alive[item[j][t]] == 1)
                        for (int k : takenFrom[item[j][t]])
                            push(k);
            }
        }

        private void undo(int depth) {
            while (logged > depth) {
                int j = logJ[--logged];
                Amount batch = logN[logged];
                if (left[j].signum() == 0) {
                    todo++;
                    count(j, 1);
                }
                hash ^= mix(j, left[j]);
                left[j] = left[j].add(batch);
                hash ^= mix(j, left[j]);
                for (int t = 0; t < item[j].length; t++) {
                    int i = item[j][t];
                    inv[i] = inv[i].add(gives[j][t].mul(batch)).sub(recovered(j, t, batch));
                }
            }
            while (waiting > 0) {
                queued[ring[head]] = false;
                head = (head + 1) % ring.length;
                waiting--;
            }
        }

        /** Taking j back hurts nobody: nothing it removes is needed by another, or it comes back at least as much. */
        private boolean harmless(int j) {
            for (int t = 0; t < item[j].length; t++) {
                if (gives[j][t].signum() <= 0 || alive[item[j][t]] <= 1)
                    continue;
                if (lasts[j][t] > 0 || eats[j][t].compareTo(gives[j][t]) < 0)
                    return false;
            }
            return true;
        }

        /** Takes back everything that needs no choice, first come first served so batches grow. */
        private void settle() {
            while (waiting > 0) {
                int j = ring[head];
                head = (head + 1) % ring.length;
                waiting--;
                queued[j] = false;
                if (left[j].signum() > 0 && harmless(j)) {
                    Amount batch = most(j);
                    if (batch.signum() > 0)
                        fire(j, batch);
                }
            }
        }

        private Frame frame() {
            Frame f = new Frame();
            f.depth = logged;
            f.hash = hash;
            int found = 0;
            int[] ready = new int[n];
            Amount[] most = new Amount[n];
            long[] key = new long[n];
            for (int j = 0; j < n; j++) {
                if (left[j].signum() <= 0)
                    continue;
                Amount b = most(j);
                if (b.signum() <= 0)
                    continue;
                // first what takes least from what others need, then what feeds most of them
                int takes = 0, feeds = 0;
                for (int t = 0; t < item[j].length; t++) {
                    int i = item[j][t];
                    if (gives[j][t].signum() > 0 && alive[i] > 1 && eats[j][t].compareTo(gives[j][t]) < 0)
                        takes++;
                    if (alive[i] > 0 && eats[j][t].compareTo(gives[j][t]) > 0)
                        feeds++;
                }
                ready[found] = j;
                most[found] = b;
                key[found] = ((long) takes << 42) + ((long) ((1 << 20) - Math.min(feeds, 1 << 20)) << 21) + found;
                found++;
            }
            long[] sorted = Arrays.copyOf(key, found);
            Arrays.sort(sorted);
            int[] order = new int[found];
            for (int c = 0; c < found; c++)
                order[c] = (int) (sorted[c] & ((1 << 21) - 1));
            if (shuffle != null)
                for (int c = found - 1; c > 0; c--) {
                    int d = shuffle.nextInt(c + 1);
                    int x = order[c];
                    order[c] = order[d];
                    order[d] = x;
                }
            f.j = new int[found * 3];
            f.batch = new Amount[found * 3];
            for (int c : order) {
                f.j[f.count] = ready[c];
                f.batch[f.count++] = most[c];
            }
            // smaller bites, after every whole batch: half, then a single run
            for (int c : order) {
                Amount b = most[c];
                if (b.compareTo(Amount.ONE) <= 0)
                    continue;
                if (b.compareTo(Amount.of(3)) > 0) {
                    f.j[f.count] = ready[c];
                    f.batch[f.count++] = b.div(Amount.of(2));
                }
                f.j[f.count] = ready[c];
                f.batch[f.count++] = Amount.ONE;
            }
            return f;
        }

        /** TRUE found; FALSE there is none; null out of branches or time. */
        @Nullable Boolean run() {
            for (int j = 0; j < n; j++)
                if (left[j].signum() > 0)
                    push(j);
            settle();
            if (todo == 0)
                return true;
            if (!closure(left, inv, true))
                return false;
            List<Frame> stack = new ArrayList<>();
            stack.add(frame());
            branches = 1;
            while (!stack.isEmpty()) {
                Frame f = stack.get(stack.size() - 1);
                if (f.next == f.count) {
                    dead.add(f.hash);
                    stack.remove(stack.size() - 1);
                    if (!stack.isEmpty())
                        undo(stack.get(stack.size() - 1).depth);
                    continue;
                }
                if (branches > branchLimit || dl.softPassed())
                    return null;
                int j = f.j[f.next];
                Amount b = f.batch[f.next++];
                fire(j, b);
                settle();
                if (todo == 0)
                    return true;
                if (dead.contains(hash)) {
                    undo(f.depth);
                    continue;
                }
                if (!closure(left, inv, true)) {
                    dead.add(hash);
                    undo(f.depth);
                    continue;
                }
                branches++;
                stack.add(frame());
            }
            return false;
        }
    }
}
