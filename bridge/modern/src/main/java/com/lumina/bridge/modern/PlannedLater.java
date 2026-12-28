package com.lumina.bridge.modern;

import appeng.api.networking.crafting.ICraftingPlan;
import com.lumina.bridge.network.NetworkOrder;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** The engine's order, once it is there, as the plan AE2 waits for. */
record PlannedLater(Future<? extends NetworkOrder> order) implements Future<ICraftingPlan> {
    @Override
    public boolean cancel(boolean interrupt) {
        // never interrupted: the engine's thread is every network's
        return order.cancel(false);
    }

    @Override
    public boolean isCancelled() {
        return order.isCancelled();
    }

    @Override
    public boolean isDone() {
        return order.isDone();
    }

    @Override
    public ICraftingPlan get() throws InterruptedException, ExecutionException {
        return new OrderPlan(order.get());
    }

    @Override
    public ICraftingPlan get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
        return new OrderPlan(order.get(timeout, unit));
    }
}
