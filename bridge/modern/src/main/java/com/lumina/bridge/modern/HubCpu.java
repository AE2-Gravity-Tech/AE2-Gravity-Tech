package com.lumina.bridge.modern;

import appeng.api.config.CpuSelectionMode;
import appeng.api.networking.crafting.CraftingJobStatus;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.GenericStack;
import appeng.menu.me.crafting.CraftingStatus;
import appeng.menu.me.crafting.CraftingStatusEntry;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkService;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;

/** The hub in AE2's list of CPUs. AE2 has one job on each, so the hub is one that is always free and one for each job. */
public final class HubCpu implements ICraftingCPU {
    /** AE2's status screen on the server. */
    public interface Shown {
        /** Null while it shows one of AE2's own. */
        @Nullable HubCpu lumina$cpu();
    }

    private final NetworkService engine;
    private final @Nullable NetworkJob job;

    HubCpu(NetworkService engine, @Nullable NetworkJob job) {
        this.engine = engine;
        this.job = job;
    }

    public @Nullable NetworkJob job() {
        return job;
    }

    @Override
    public boolean isBusy() {
        return job != null;
    }

    @Override
    public @Nullable CraftingJobStatus getJobStatus() {
        if (job == null)
            return null;
        GenericStack target = new GenericStack(Keys.toAe(job.target()), job.amount());
        //? if >=26.1 {
        /*return new CraftingJobStatus(target, job.total(), job.total() - job.left(), job.elapsedNanos(), job.isSuspended());
        *///?} else {
        return new CraftingJobStatus(target, job.total(), job.total() - job.left(), job.elapsedNanos());
        //?}
    }

    @Override
    public void cancelJob() {
        if (job != null)
            job.cancel();
    }

    @Override
    public long getAvailableStorage() {
        return job == null ? engine.freeCapacity() : job.held();
    }

    @Override
    public int getCoProcessors() {
        return engine.parallelism();
    }

    @Override
    public Component getName() {
        return Component.translatable("gui.twinstar.hub_name");
    }

    @Override
    public CpuSelectionMode getSelectionMode() {
        return CpuSelectionMode.ANY;
    }

    /** The whole of what AE2's status screen shows of the job. */
    public CraftingStatus status(ToLongFunction<Key> serial) {
        if (job == null)
            return CraftingStatus.EMPTY;
        List<CraftingStatusEntry> lines = new ArrayList<>();
        job.status((key, stored, active, pending) -> lines.add(new CraftingStatusEntry(serial.applyAsLong(key), Keys.toAe(key), stored, active, pending)));
        //? if >=1.21 {
        return new CraftingStatus(true, job.elapsedNanos(), job.left(), job.total(), lines, job.isSuspended());
        //?} else {
        /*return new CraftingStatus(true, job.elapsedNanos(), job.left(), job.total(), lines);
        *///?}
    }
}
