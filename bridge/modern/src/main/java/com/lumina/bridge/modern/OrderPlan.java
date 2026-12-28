package com.lumina.bridge.modern;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkOrder;

import java.util.LinkedHashMap;
import java.util.Map;

/** An order of the engine in the shape AE2's confirm screen understands. */
public final class OrderPlan implements ICraftingPlan {
    final NetworkOrder order;
    private final KeyCounter used = new KeyCounter(), missing = new KeyCounter();
    private final Map<IPatternDetails, Long> patterns = new LinkedHashMap<>();

    OrderPlan(NetworkOrder order) {
        this.order = order;
        order.used((key, n) -> used.add(Keys.toAe(key), n));
        order.missing((key, n) -> missing.add(Keys.toAe(key), n));
        order.runs().forEach((source, n) -> {
            if (source instanceof IPatternDetails details)
                patterns.put(details, n);
        });
    }

    @Override
    public GenericStack finalOutput() {
        return new GenericStack(Keys.toAe(order.what()), order.amount());
    }

    @Override
    public long bytes() {
        return order.size();
    }

    @Override
    public boolean simulation() {
        return !order.isComplete();
    }

    @Override
    public boolean multiplePaths() {
        return false;
    }

    @Override
    public KeyCounter usedItems() {
        return used;
    }

    @Override
    public KeyCounter emittedItems() {
        return new KeyCounter();
    }

    @Override
    public KeyCounter missingItems() {
        return missing;
    }

    @Override
    public Map<IPatternDetails, Long> patternTimes() {
        return patterns;
    }
}
