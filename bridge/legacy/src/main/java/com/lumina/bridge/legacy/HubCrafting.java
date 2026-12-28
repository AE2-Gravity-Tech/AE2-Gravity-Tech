package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Future;

import org.jetbrains.annotations.Nullable;

import com.google.common.collect.ImmutableCollection;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkService;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingCallback;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingMedium;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.crafting.CraftingLink;
import appeng.me.cache.CraftingGridCache;
//? if >=1.8 {
import appeng.api.networking.security.IActionSource;
//?} else {
/*import appeng.api.config.CraftingMode;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.PlayerSource;
*///?}

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/**
 * AE2's own crafting, registered in its place: on a network with a hub, what players order is the engine's, planned and made. Everything
 * else (interfaces, buses and other machines that ask for crafting) stays with AE2 and its CPUs, and without a hub all of it does.
 */
public final class HubCrafting extends CraftingGridCache {
    private final IGrid network;
    private @Nullable HubCpu idle;
    private final Map<NetworkJob, HubCpu> working = new IdentityHashMap<>();

    public HubCrafting(IGrid grid) {
        super(grid);
        this.network = grid;
    }

    /** Null while the network is being made. */
    private @Nullable NetworkService engine() {
        Ae2Engine ours = network.getCache(Ae2Engine.class);
        return ours == null ? null : ours.engine();
    }

    private boolean hasHub() {
        NetworkService engine = engine();
        return engine != null && engine.hasHub();
    }

    private List<HubCpu> hubs() {
        NetworkService engine = engine();
        if (idle == null)
            idle = new HubCpu(engine, null);
        working.keySet().removeIf(NetworkJob::isFinished);
        List<HubCpu> out = new ArrayList<>();
        out.add(idle);
        for (NetworkJob job : engine.jobs())
            out.add(working.computeIfAbsent(job, j -> new HubCpu(engine, j)));
        return out;
    }

    @Override
    public void onUpdateTick() {
        super.onUpdateTick();
        for (HubCpu cpu : working.values())
            cpu.tick();
    }

    @Override
    public ImmutableSet<ICraftingCPU> getCpus() {
        ImmutableSet<ICraftingCPU> theirs = super.getCpus();
        return hasHub() ? ImmutableSet.<ICraftingCPU>builder().addAll(theirs).addAll(hubs()).build() : theirs;
    }

    @Override
    public boolean hasCpu(ICraftingCPU cpu) {
        return cpu instanceof HubCpu ours ? hasHub() && !ours.isDestroyed() : super.hasCpu(cpu);
    }

    private long ours(IAEStack<?> what) {
        NetworkService engine = engine();
        return engine == null ? 0 : engine.requested(Ae2Stacks.key(what));
    }

    /** Null: it is no order of the engine's, or could not be started. */
    private @Nullable ICraftingLink start(OrderJob ours, @Nullable UUID player) {
        NetworkJob job = engine().submit(ours.order(), player, ours.anyway()).job();
        if (job == null)
            return null;
        for (HubCpu cpu : hubs())
            if (cpu.job == job) {
                NBTTagCompound tag = new NBTTagCompound();
                tag.setString("CraftID", UUID.randomUUID().toString());
                tag.setBoolean("standalone", true);
                for (String no : new String[]{"canceled", "done", "req"})
                    tag.setBoolean(no, false);
                return new CraftingLink(tag, cpu);
            }
        return null;
    }

    /** What AE2 plans with: not the patterns only a hub holds, as AE2 can send nothing there and its CPU would wait for ever. */
    private ImmutableCollection<ICraftingPatternDetails> forAe2(ImmutableCollection<ICraftingPatternDetails> patterns) {
        if (patterns.isEmpty() || !hasHub())
            return patterns;
        ImmutableList.Builder<ICraftingPatternDetails> out = ImmutableList.builder();
        for (ICraftingPatternDetails details : patterns)
            for (ICraftingMedium medium : getMediums(details))
                if (!(medium instanceof Ae2Host)) {
                    out.add(details);
                    break;
                }
        return out.build();
    }

    //? if >=1.8 {
    @Override
    public Future<ICraftingJob> beginCraftingJob(World world, IGrid grid, IActionSource source, IAEItemStack what, @Nullable ICraftingCallback callback) {
        if (callback != null || !source.player().isPresent() || !hasHub())
            return super.beginCraftingJob(world, grid, source, what, callback);
        return new OrderJob.Later(engine().order(Ae2Stacks.key(what), what.getStackSize(), false), Ae2Stacks.storage(network, () -> null), false);
    }

    @Override
    public @Nullable ICraftingLink submitJob(ICraftingJob job, @Nullable ICraftingRequester requester, @Nullable ICraftingCPU cpu, boolean prioritizePower, IActionSource source) {
        if (job instanceof OrderJob ours)       // whichever CPU was picked: only the hub can run it
            return start(ours, source.player().map(p -> p.getUniqueID()).orElse(null));
        return cpu instanceof HubCpu ? null : super.submitJob(job, requester, cpu, prioritizePower, source);
    }

    @Override
    public ImmutableCollection<ICraftingPatternDetails> getCraftingFor(IAEItemStack what, @Nullable ICraftingPatternDetails details, int slot, World world) {
        return forAe2(super.getCraftingFor(what, details, slot, world));
    }

    @Override
    public boolean isRequesting(IAEItemStack what) {
        return super.isRequesting(what) || ours(what) > 0;
    }

    @Override
    public long requesting(IAEItemStack what) {
        return super.requesting(what) + ours(what);
    }
    //?} else {
    /*@Override
    public Future<ICraftingJob> beginCraftingJob(World world, IGrid grid, BaseActionSource source, IAEStack<?> what, CraftingMode mode, boolean lite, ICraftingCallback callback) {
        if (callback != null || !(source instanceof PlayerSource) || what == null || !hasHub())
            return super.beginCraftingJob(world, grid, source, what, mode, lite, callback);
        return new OrderJob.Later(engine().order(Ae2Stacks.key(what), what.getStackSize(), false), Ae2Stacks.storage(network, () -> null),
                mode == CraftingMode.IGNORE_MISSING);
    }

    @Override
    public ICraftingLink submitJob(ICraftingJob job, ICraftingRequester requester, ICraftingCPU cpu, boolean prioritizePower, BaseActionSource source, boolean follow) {
        if (job instanceof OrderJob ours)       // whichever CPU was picked: only the hub can run it
            return start(ours, source instanceof PlayerSource p ? p.player.getUniqueID() : null);
        return cpu instanceof HubCpu ? null : super.submitJob(job, requester, cpu, prioritizePower, source, follow);
    }

    @Override
    public ImmutableCollection<ICraftingPatternDetails> getCraftingFor(IAEStack<?> what, ICraftingPatternDetails details, int slot, World world) {
        return forAe2(super.getCraftingFor(what, details, slot, world));
    }

    @Override
    public boolean isRequesting(IAEStack<?> what) {
        return super.isRequesting(what) || ours(what) > 0;
    }
    *///?}
}
