package com.lumina.bridge.legacy;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkOrder;
import com.lumina.bridge.port.Contents;

import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
//? if <1.8 {
/*import appeng.api.config.Actionable;
import appeng.crafting.MECraftingInventory;
*///?}

/**
 * An order of the engine in the shape AE2's confirm screen understands.
 *
 * @param anyway the player wants it started although something is missing (1.7.10 has a button for that)
 */
//? if >=1.8 {
record OrderJob(NetworkOrder order, Contents storage, boolean anyway) implements ICraftingJob {
//?} else {
/*@SuppressWarnings("rawtypes")
record OrderJob(NetworkOrder order, Contents storage, boolean anyway) implements ICraftingJob {
*///?}
    @Override
    public boolean isSimulation() {
        return !order.isComplete() && !anyway;
    }

    @Override
    public long getByteTotal() {
        return order.size();
    }

    static IAEStack<?> stack(Key key, long amount) {
        IAEItemStack item = Ae2Stacks.item(key, amount);
        return item != null ? item : Ae2Stacks.fluid(key, amount);
    }

    //? if >=1.8 {
    /** The size of a stack is what is taken out of the network, there or not; what is asked for of it is what is made. */
    @Override
    public void populatePlan(IItemList<IAEItemStack> plan) {
        order.used((key, n) -> add(plan, key, n, 0));
        order.missing((key, n) -> add(plan, key, n, 0));
        order.made((key, n) -> add(plan, key, 0, n));
    }

    private static void add(IItemList<IAEItemStack> plan, Key key, long taken, long made) {
        IAEItemStack stack = Ae2Stacks.item(key, taken);
        if (stack == null)
            return;     // this screen shows only items
        stack.setCountRequestable(made);
        plan.add(stack);
    }

    @Override
    public IAEItemStack getOutput() {
        return Ae2Stacks.item(order.what(), order.amount());
    }
    //?} else {
    /*// the size of a stack is what is taken out of the network, there or not; what is asked for of it is what is made
    @Override
    public void populatePlan(IItemList plan) {
        order.used((key, n) -> add(plan, key, n, 0));
        order.missing((key, n) -> add(plan, key, n, 0));
        order.made((key, n) -> add(plan, key, 0, n));
    }

    @SuppressWarnings("unchecked")
    private static void add(IItemList plan, Key key, long taken, long made) {
        IAEStack<?> stack = stack(key, taken);
        stack.setCountRequestable(made);
        plan.add(stack);
    }

    @Override
    public IAEStack getOutput() {
        return stack(order.what(), order.amount());
    }

    @Override
    public boolean simulateFor(int milliseconds) {
        return false;
    }

    @Override
    public Future schedule() {
        return null;
    }

    // what is missing is told by what is not in here
    @Override
    public MECraftingInventory getStorageAtBeginning() {
        MECraftingInventory there = new MECraftingInventory();
        java.util.Set<Key> lacking = new java.util.HashSet<>();
        order.missing((key, n) -> lacking.add(key));
        order.used((key, n) -> there.injectItems(stack(key, lacking.contains(key) ? n : Math.max(n, storage.extract(key, Long.MAX_VALUE, true))), Actionable.MODULATE));
        return there;
    }
    *///?}

    /** The engine's order, once it is there, as the job AE2 waits for. */
    record Later(Future<? extends NetworkOrder> order, Contents storage, boolean anyway) implements Future<ICraftingJob> {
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
        public ICraftingJob get() throws InterruptedException, ExecutionException {
            return new OrderJob(order.get(), storage, anyway);
        }

        @Override
        public ICraftingJob get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
            return new OrderJob(order.get(timeout, unit), storage, anyway);
        }
    }
}
