package com.lumina.twinstar.algorithm.planning;

import com.lumina.twinstar.algorithm.model.Amount;

/** Run the prefix once, [begin, end) rounds times, then the tail once. Old orders have no repeat. */
public record CycleContract(int scc, int[] patterns, Amount[] batches, int begin, int end, Amount rounds) {
    public CycleContract(int scc, int[] patterns, Amount[] batches) {
        this(scc, patterns, batches, 0, 0, Amount.ONE);
    }

    public CycleContract {
        if (patterns.length != batches.length || begin < 0 || end < begin || end > patterns.length
                || !rounds.isPositive() || (rounds.compareTo(1) > 0 && begin == end))
            throw new IllegalArgumentException("invalid cycle order");
    }
}
