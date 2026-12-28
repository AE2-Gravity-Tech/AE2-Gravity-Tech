package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkService;

import appeng.api.networking.crafting.CraftingItemList;
import appeng.api.storage.IMEMonitorHandlerReceiver;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.api.util.WorldCoord;
import appeng.me.cluster.implementations.CraftingCPUCluster;

/**
 * The hub in AE2's list of CPUs. AE2 has one job on each, so the hub is one that is always free and one for each job. It is one of AE2's
 * own kind, without blocks, because AE2's status screen shows and cancels only those; all it is asked is answered from the engine.
 */
final class HubCpu extends CraftingCPUCluster {
    private static final int TELL_EVERY = 5;

    private final NetworkService engine;
    final @Nullable NetworkJob job;
    private final Map<IMEMonitorHandlerReceiver<?>, Object> watching = new HashMap<>();
    /** what the job has of each thing: stored, active, pending; read once a tick at most */
    private Map<Key, long[]> lines = new LinkedHashMap<>();
    private int ticks;

    HubCpu(NetworkService engine, @Nullable NetworkJob job) {
        super(new WorldCoord(0, 0, 0), new WorldCoord(0, 0, 0));
        this.engine = engine;
        this.job = job;
        read();
    }

    private void read() {
        Map<Key, long[]> now = new LinkedHashMap<>();
        if (job != null)
            job.status((key, stored, active, pending) -> now.put(key, new long[]{stored, active, pending}));
        lines = now;
    }

    /** Tells the open screens what to look at again: all there is, and what there was. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    void tick() {
        if (job == null || watching.isEmpty() || ++ticks % TELL_EVERY != 0)
            return;
        Map<Key, long[]> before = lines;
        read();
        List<IAEStack<?>> changed = new ArrayList<>();
        for (Key key : lines.keySet())
            changed.add(OrderJob.stack(key, 1));
        for (Key key : before.keySet())
            if (!lines.containsKey(key))
                changed.add(OrderJob.stack(key, 1));
        for (IMEMonitorHandlerReceiver receiver : new ArrayList<>(watching.keySet()))
            receiver.postChange(this, changed, null);
    }

    private long amount(Key key, CraftingItemList which) {
        long[] line = lines.get(key);
        if (line == null)
            return 0;
        switch (which) {
            case STORAGE:
                return line[0];
            case ACTIVE:
                return line[1];
            case PENDING:
                return line[2];
            default:
                return line[0] + line[1] + line[2];
        }
    }

    // ── what the list shows ──

    @Override
    public boolean isBusy() {
        return job != null;
    }

    @Override
    public boolean isActive() {
        return !isDestroyed();
    }

    @Override
    public boolean isDestroyed() {
        return job != null && job.isFinished();
    }

    @Override
    public long getAvailableStorage() {
        return job == null ? engine.freeCapacity() : job.held();
    }

    @Override
    public int getCoProcessors() {
        return engine.parallelism();
    }

    /** Sent to the player as it is. */
    @Override
    public String getName() {
        return "Twin-Star Hub";
    }

    @Override
    public long getElapsedTime() {
        return job == null ? 0 : job.elapsedNanos();
    }

    @Override
    public long getRemainingItemCount() {
        return job == null ? 0 : job.left();
    }

    @Override
    public long getStartItemCount() {
        return job == null ? 0 : job.total();
    }

    @Override
    public void cancel() {
        if (job != null)
            job.cancel();
    }

    // ── what the screen of one job shows ──

    @Override
    public void getListOfItem(IItemList<IAEItemStack> list, CraftingItemList which) {
        read();
        for (Key key : lines.keySet()) {
            IAEItemStack item = Ae2Stacks.item(key, amount(key, which));
            if (item != null && item.getStackSize() > 0)
                list.add(item);
        }
    }

    //? if >=1.8 {
    @Override
    public @Nullable IAEItemStack getFinalOutput() {
        return job == null ? null : Ae2Stacks.item(job.target(), job.amount());
    }

    @Override
    public void addListener(IMEMonitorHandlerReceiver<IAEItemStack> receiver, @Nullable Object token) {
        watching.put(receiver, this);
    }

    @Override
    public void removeListener(IMEMonitorHandlerReceiver<IAEItemStack> receiver) {
        watching.remove(receiver);
    }

    @Override
    public IAEItemStack getItemStack(IAEItemStack what, CraftingItemList which) {
        IAEItemStack out = what.copy();
        out.setStackSize(amount(Ae2Stacks.key(what), which));
        return out;
    }
    //?} else {
    /*@Override
    public IAEStack<?> getFinalMultiOutput() {
        return job == null ? null : OrderJob.stack(job.target(), job.amount());
    }

    @Override
    public void addListener(IMEMonitorHandlerReceiver receiver, Object token) {
        watching.put(receiver, this);
    }

    @Override
    public void removeListener(IMEMonitorHandlerReceiver receiver) {
        watching.remove(receiver);
    }

    @Override
    public void getModernListOfItem(IItemList<IAEStack<?>> list, CraftingItemList which) {
        read();
        for (Key key : lines.keySet())
            if (amount(key, which) > 0)
                list.add(OrderJob.stack(key, amount(key, which)));
    }

    @Override
    public long getStackAmount(IAEStack what, CraftingItemList which) {
        return amount(Ae2Stacks.key(what), which);
    }

    @Override
    public long getUsedStorage() {
        return job == null ? 0 : job.held();
    }

    // AE2 would add an order for the same thing to this one
    @Override
    public boolean isCraftingLinkStandalone() {
        return false;
    }

    @Override
    public int getRemainingOperations() {
        return (int) Math.min(Integer.MAX_VALUE, getRemainingItemCount());
    }

    @Override
    public boolean isSuspended() {
        return job != null && job.isSuspended();
    }

    @Override
    public void setSuspended(boolean suspended) {
        if (job != null)
            job.setSuspended(suspended);
    }
    *///?}
}
