package com.lumina.twinstar.algorithm.planning;

import com.lumina.twinstar.algorithm.cache.Scc;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.Rational;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Integer run counts for a policy cycle. LoopSearch checks the order separately.
 */
public final class CycleSolver {
    private CycleSolver() {
    }

    /**
     * Runs of each pattern so the loop adds at least {@code demand[i]} of member i.
     */
    public static Amount @Nullable [] runs(Scc s, Amount[] demand) {
        return runs(s, demand, Deadline.NONE);
    }

    /** Recipe recounts after which a loop counts as not converging. */
    private static final int MAX_UPDATES = 5_000_000;

    /**
     * As above, within {@code dl}. Round after round every pattern whose neighbours changed is given exactly the runs its
     * own members still need, given what all the others make and eat: more, or fewer where another pattern's second
     * product now covers some of it. A round that no longer raises the total is two patterns pushing each other to and
     * fro: from then on runs only grow, which always ends. At last whatever can be taken back with everything still
     * covered is taken back. Run counts are whole numbers throughout.
     */
    public static Amount @Nullable [] runs(Scc s, Amount[] demand, Deadline dl) {
        dl.checkHard();
        Amount[] direct = directRuns(s, demand, dl);
        if (direct != null)
            return direct;
        LoopCount c = new LoopCount(s, demand, dl);
        return c.raise() && c.trim() ? c.runs() : null;
    }

    /**
     * Each row with one producer and at most one consumer gives a bound
     * made * r >= demand + taken * next. Compose these affine bounds
     * around the dependency graph without rounding, then substitute the
     * least possible first count backwards with integer rounding.
     *
     * Every count obtained this way is a lower bound. If the closing row
     * holds, the vector is therefore minimal. Otherwise, or for branching
     * dependencies, use the general integer solver. When taken divides
     * made the normalized bounds have unit numerator, so substitution
     * through ceilings is exact and the closing check always succeeds.
     */
    private static Amount @Nullable [] directRuns(Scc s, Amount[] demand, Deadline dl) {
        int n = s.patternCount();
        if (n == 0 || s.memberCount() != n)
            return null;
        int[] order = new int[n];
        Amount[] made = new Amount[n], taken = new Amount[n], want = new Amount[n];
        Amount offset = Amount.ZERO, product = Amount.ONE, scale = Amount.ONE;
        int row = 0;
        for (int i = 0; i < n; i++) {
            dl.checkHard();
            int owner = row, consumer = (row + 1) % n;
            if (!s.hasTransferRows()) {
                owner = consumer = -1;
                for (int j = 0; j < n; j++) {
                    if (s.policy(row) == s.pattern(j))
                        owner = j;
                    else if (!s.net(row, j).isZero()) {
                        if (consumer >= 0 || s.net(row, j).signum() > 0)
                            return null;
                        consumer = j;
                    }
                }
                if (owner < 0 || (consumer < 0 && n > 1))
                    return null;
            }
            if (made[owner] != null)
                return null;
            order[i] = owner;
            Rational a = s.net(row, owner);
            Rational b = consumer < 0 ? Rational.ZERO : s.net(row, consumer).negate();
            if (a.signum() <= 0)
                return null;
            // Clear denominators, then round demand up to the row's lattice.
            BigInteger m = a.num.multiply(b.den), t = b.num.multiply(a.den);
            BigInteger gcd = m.gcd(t);
            made[owner] = Amount.of(m.divide(gcd));
            taken[owner] = Amount.of(t.divide(gcd));
            want[owner] = demand[row].mul(Amount.of(a.den.multiply(b.den))).ceilDiv(Amount.of(gcd));
            offset = offset.mul(made[owner]).add(scale.mul(want[owner]));
            product = product.mul(made[owner]);
            scale = scale.mul(taken[owner]);
            if (consumer >= 0) {
                row = consumer;
                if (!s.hasTransferRows()) {
                    row = 0;
                    while (row < n && s.policy(row) != s.pattern(consumer))
                        row++;
                    if (row == n)
                        return null;
                }
            }
        }
        if (row != 0 || product.compareTo(scale) <= 0)
            return null;
        Amount[] runs = new Amount[n];
        Amount first = offset.ceilDiv(product.sub(scale));
        Amount next = first;
        for (int i = n - 1; i >= 0; i--) {
            int j = order[i];
            runs[j] = next = want[j].add(taken[j].mul(next)).ceilDiv(made[j]);
        }
        return next.equals(first) ? runs : null;
    }

    /** The state of one count: the runs so far and what they add of each member. */
    private static final class LoopCount {
        private final Deadline dl;
        private final int n;
        private final int[][] members;          // per pattern: the members it changes
        private final Rational[][] nets;        // and by how much per run
        private final int[][] touching;         // per member: the patterns that change it
        private final int[][] owned;            // per pattern: places in members[j] of those it is the policy of
        private final Rational[] want;
        private final Rational[] have;          // per member: net of all runs so far
        private final BigInteger[] runs;
        private final boolean[] dirty;
        private final int bits;
        private BigInteger total = BigInteger.ZERO;
        private int updates;

        LoopCount(Scc s, Amount[] demand, Deadline dl) {
            this.dl = dl;
            int k = s.memberCount();
            n = s.patternCount();
            members = new int[n][];
            nets = new Rational[n][];
            owned = new int[n][];
            List<List<Integer>> by = new ArrayList<>(k);
            for (int i = 0; i < k; i++)
                by.add(new ArrayList<>(2));
            for (int j = 0; j < n; j++) {
                List<Integer> r = new ArrayList<>();
                for (int i = 0; i < k; i++)
                    if (s.net(i, j).signum() != 0 || s.policy(i) == s.pattern(j))
                        r.add(i);
                members[j] = r.stream().mapToInt(Integer::intValue).toArray();
                nets[j] = new Rational[members[j].length];
                List<Integer> own = new ArrayList<>();
                for (int t = 0; t < members[j].length; t++) {
                    int i = members[j][t];
                    nets[j][t] = s.net(i, j);
                    by.get(i).add(j);
                    if (s.policy(i) == s.pattern(j))
                        own.add(t);
                }
                owned[j] = own.stream().mapToInt(Integer::intValue).toArray();
            }
            touching = new int[k][];
            for (int i = 0; i < k; i++)
                touching[i] = by.get(i).stream().mapToInt(Integer::intValue).toArray();
            want = new Rational[k];
            have = new Rational[k];
            int longest = 0;
            for (int i = 0; i < k; i++) {
                want[i] = Rational.of(demand[i]);
                have[i] = Rational.ZERO;
                longest = Math.max(longest, demand[i].bigValue().bitLength());
            }
            bits = longest;
            runs = new BigInteger[n];
            Arrays.fill(runs, BigInteger.ZERO);
            dirty = new boolean[n];
            Arrays.fill(dirty, true);
        }

        /** Runs j needs so that the member at place t is covered, the others as they are; null: it cannot. */
        private @Nullable BigInteger needFor(int j, int t) {
            int i = members[j][t];
            Rational per = nets[j][t];
            Rational rest = want[i].sub(have[i]);
            if (runs[j].signum() > 0)
                rest = rest.add(per.mul(whole(runs[j])));
            if (rest.signum() <= 0)
                return BigInteger.ZERO;
            return per.signum() <= 0 ? null : rest.div(per).ceil();
        }

        private static Rational whole(BigInteger v) {
            return Rational.of(v, BigInteger.ONE);
        }

        private void set(int j, BigInteger to) {
            Rational change = whole(to.subtract(runs[j]));
            for (int t = 0; t < members[j].length; t++) {
                if (nets[j][t].signum() == 0)
                    continue;
                int i = members[j][t];
                have[i] = have[i].add(nets[j][t].mul(change));
                for (int other : touching[i])
                    if (other != j)
                        dirty[other] = true;
            }
            total = total.add(to).subtract(runs[j]);
            runs[j] = to;
        }

        boolean raise() {
            boolean mayLower = true;
            BigInteger before = null;
            while (true) {
                boolean moved = false;
                for (int j = 0; j < n; j++) {
                    if (!dirty[j])
                        continue;
                    dirty[j] = false;
                    if ((++updates & 255) == 0)
                        dl.checkHard();
                    if (updates > MAX_UPDATES)
                        throw new Deadline.PlanTimeoutException();
                    BigInteger need = BigInteger.ZERO;
                    for (int t : owned[j]) {
                        BigInteger r = needFor(j, t);
                        if (r == null)
                            return false;
                        need = need.max(r);
                    }
                    if (!mayLower)
                        need = need.max(runs[j]);
                    if (need.equals(runs[j]))
                        continue;
                    if (need.bitLength() > bits + 4096)
                        return false;       // far past the demand: the loop eats more than it makes
                    set(j, need);
                    moved = true;
                }
                if (!moved)
                    break;
                if (before != null && total.compareTo(before) <= 0 && mayLower) {
                    mayLower = false;       // pushing to and fro: from here only up
                    Arrays.fill(dirty, true);
                }
                before = total;
            }
            // with lowering off, a member another pattern's run fell short of is still its own pattern's to cover
            for (int i = 0; i < have.length; i++)
                if (have[i].sub(want[i]).signum() < 0)
                    return false;
            return true;
        }

        /** Takes runs back wherever every member stays covered; runs only go down, so this ends. */
        boolean trim() {
            boolean moved = true;
            while (moved) {
                moved = false;
                dl.checkHard();
                for (int j = 0; j < n; j++) {
                    if (runs[j].signum() == 0)
                        continue;
                    BigInteger least = BigInteger.ZERO;
                    for (int t = 0; t < members[j].length && least.compareTo(runs[j]) < 0; t++) {
                        if (nets[j][t].signum() <= 0)
                            continue;       // fewer runs only leave more of it
                        least = least.max(needFor(j, t));
                    }
                    if (least.compareTo(runs[j]) < 0) {
                        set(j, least);
                        moved = true;
                    }
                }
            }
            return true;
        }

        Amount[] runs() {
            Amount[] out = new Amount[n];
            for (int j = 0; j < n; j++)
                out[j] = Amount.of(runs[j]);
            return out;
        }
    }
}
