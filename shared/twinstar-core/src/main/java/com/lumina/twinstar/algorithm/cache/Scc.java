package com.lumina.twinstar.algorithm.cache;

import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Mem;
import com.lumina.twinstar.algorithm.model.Rational;
import com.lumina.twinstar.algorithm.model.SccKind;

/**
 * A policy cycle: the best patterns of these items form a loop. B treats it as one macro pattern
 * (D): solve how many runs of each pattern cover the demand, plus a fixed set of startup seeds.
 * Immutable.
 */
public final class Scc {
    public final int index;
    private final int[] members;            // item ids, all on the same level
    private final int[] policy;             // parallel to members: the pattern each member uses
    private final int[] patterns;           // distinct patterns of the loop
    public final SccKind kind;
    private final int[] seedItems;          // members needed to run one round
    private final Amount[] seedAmounts;
    /** net[i][j] = how much of members[i] one run of patterns[j] adds (outputs − consumed inputs), exact. */
    private final Rational[][] net;
    // Sparse rows store their diagonal and successor coefficient only.
    private final Rational[][] transfers;
    /** item → index in {@link #members} */
    private final java.util.Map<Integer, Integer> memberAt;

    Scc(int index, int[] members, int[] policy, int[] patterns, SccKind kind,
        int[] seedItems, Amount[] seedAmounts, Rational[][] net) {
        this(index, members, policy, patterns, kind, seedItems, seedAmounts, net, null);
    }

    static Scc transfers(int[] members, int[] patterns, Amount[] units, Amount[] factors) {
        int n = members.length;
        Rational[][] rows = new Rational[2][n];
        for (int i = 0; i < n; i++) {
            rows[0][i] = Rational.of(units[i].mul(factors[i]));
            rows[1][i] = Rational.of(units[i]).negate();
        }
        return new Scc(-1, members, patterns, patterns, SccKind.GROWTH,
                new int[]{members[n - 1]}, new Amount[]{units[n - 1]}, null, rows);
    }

    private Scc(int index, int[] members, int[] policy, int[] patterns, SccKind kind,
                int[] seedItems, Amount[] seedAmounts, Rational[][] net, Rational[][] transfers) {
        this.transfers = transfers;
        this.index = index;
        this.members = members;
        this.policy = policy;
        this.patterns = patterns;
        this.kind = kind;
        this.seedItems = seedItems;
        this.seedAmounts = seedAmounts;
        this.net = net;
        memberAt = new java.util.HashMap<>();
        for (int i = 0; i < members.length; i++)
            memberAt.put(members[i], i);
    }

    /** Java memory of this cycle (see {@link com.lumina.twinstar.algorithm.model.Mem}). */
    long memoryBytes() {
        long b = Mem.obj(4 + 8 * 4) + Mem.hashMap(memberAt.size()) + Mem.ints(members)
                + (policy == patterns ? 0 : Mem.ints(policy)) + Mem.ints(patterns) + Mem.ints(seedItems) + Mem.refs(seedAmounts.length);
        for (Amount a : seedAmounts)
            b += a.memoryBytes();
        Rational[][] rows = transfers != null ? transfers : net;
        b += Mem.refs(rows.length);
        for (Rational[] row : rows) {
            b += Mem.refs(row.length);
            for (Rational r : row)
                b += r.memoryBytes();
        }
        return b;
    }

    /** The same cycle under another number (cycles are numbered in component order at publish). */
    Scc withIndex(int index) {
        return new Scc(index, members, policy, patterns, kind, seedItems, seedAmounts, net, transfers);
    }

    public int memberCount() {
        return members.length;
    }

    public int member(int i) {
        return members[i];
    }

    public int policy(int i) {
        return policy[i];
    }

    /** Index of {@code item} in the member list, or −1. */
    public int memberIndex(int item) {
        return memberAt.getOrDefault(item, -1);
    }

    public int patternCount() {
        return patterns.length;
    }

    public int pattern(int j) {
        return patterns[j];
    }

    public int seedCount() {
        return seedItems.length;
    }

    public int seedItem(int i) {
        return seedItems[i];
    }

    public Amount seedAmount(int i) {
        return seedAmounts[i];
    }

    public Rational net(int member, int pattern) {
        if (transfers == null)
            return net[member][pattern];
        if (member == pattern)
            return transfers[0][member];
        return (member + 1) % members.length == pattern ? transfers[1][member] : Rational.ZERO;
    }

    public boolean hasTransferRows() {
        return transfers != null;
    }
}
