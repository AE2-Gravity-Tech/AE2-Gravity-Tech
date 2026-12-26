package com.lumina.ae2_gvt.factory;

import com.lumina.lmb.assembly.PatternAssemblyBlockEntity;
import com.lumina.twinstar.api.PushBatcher;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;

/** Lets the twin-star engine hand a pattern assembly all the runs of an order in one push. */
final class PatternAssemblyBatcher implements PushBatcher {
    /** Far more than a machine does in an hour, and amounts times this can still be counted. */
    private static final long MOST = 1L << 30;

    @Override
    public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        if (!(provider instanceof PatternAssemblyBlockEntity))
            return 1;
        for (var input : pattern.getInputs())
            if (input.getPossibleInputs().length != 1)
                return 1;       // the runs could each get another choice of materials
        return Math.min(wanted, MOST);
    }

    @Override
    public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        KeyCounter[] one = new KeyCounter[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            one[i] = new KeyCounter();
            for (var entry : inputs[i]) {
                if (entry.getLongValue() % runs != 0)
                    return false;
                one[i].add(entry.getKey(), entry.getLongValue() / runs);
            }
        }
        return ((PatternAssemblyBlockEntity) provider).pushCopies(pattern, one, runs);
    }
}
