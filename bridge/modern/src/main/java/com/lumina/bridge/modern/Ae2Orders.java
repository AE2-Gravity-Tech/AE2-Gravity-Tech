package com.lumina.bridge.modern;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.crafting.UnsuitableCpus;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.execution.CraftingSubmitResult;
import appeng.me.service.CraftingService;
import com.google.common.collect.ImmutableSet;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.network.Refusal;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;

/**
 * AE2's own crafting on a network with a hub: what players order is the engine's, planned and made; everything else (interfaces, buses
 * and other machines that ask for crafting) stays with AE2 and its CPUs. The mixins ask here and do nothing else.
 */
public final class Ae2Orders {
    private final NetworkService engine;
    private final HubCpu idle;
    private final Map<NetworkJob, HubCpu> working = new IdentityHashMap<>();
    /** the engine itself reads AE2's patterns: it sees the hub's too */
    private boolean reading;

    Ae2Orders(NetworkService engine) {
        this.engine = engine;
        this.idle = new HubCpu(engine, null);
    }

    public static Ae2Orders of(IGrid grid) {
        return ((Ae2Grid) grid.getService(Ae2Engine.class)).orders;
    }

    /** Null: AE2 plans it. */
    public @Nullable Future<ICraftingPlan> plan(@Nullable ICraftingSimulationRequester asks, AEKey what, long amount, CalculationStrategy strategy) {
        IActionSource source = asks == null ? null : asks.getActionSource();
        if (amount <= 0 || source == null || source.player().isEmpty() || !engine.hasHub())
            return null;
        return new PlannedLater(engine.order(Keys.of(what), amount, strategy == CalculationStrategy.CRAFT_LESS));
    }

    /** Null: AE2 starts it. */
    public @Nullable ICraftingSubmitResult submit(ICraftingPlan plan, @Nullable ICraftingCPU cpu, IActionSource source) {
        // the hub cannot run a plan of AE2's: like a CPU that takes no orders from this source
        if (!(plan instanceof OrderPlan ours))
            return cpu instanceof HubCpu ? CraftingSubmitResult.noSuitableCpu(new UnsuitableCpus(0, 0, 0, 1)) : null;
        // whichever CPU was picked: only the hub can run it
        NetworkService.Submitted made = engine.submit(ours.order, source.player().map(Player::getUUID).orElse(null), false);
        if (made.job() != null)
            return CraftingSubmitResult.successful(null);
        if (made.refusal() == Refusal.TOO_BIG)
            return CraftingSubmitResult.CPU_TOO_SMALL;
        if (made.refusal() == Refusal.BUSY)
            return CraftingSubmitResult.CPU_BUSY;
        if (made.refusal() == Refusal.NO_HUB)
            return CraftingSubmitResult.CPU_OFFLINE;
        for (var e : ours.missingItems())
            return CraftingSubmitResult.missingIngredient(new GenericStack(e.getKey(), e.getLongValue()));
        return CraftingSubmitResult.INCOMPLETE_PLAN;
    }

    private List<HubCpu> working() {
        List<? extends NetworkJob> jobs = engine.jobs();
        working.keySet().removeIf(NetworkJob::isFinished);
        List<HubCpu> out = new ArrayList<>();
        for (NetworkJob job : jobs)
            out.add(working.computeIfAbsent(job, j -> new HubCpu(engine, j)));
        return out;
    }

    public ImmutableSet<ICraftingCPU> withHub(ImmutableSet<ICraftingCPU> ae2s) {
        if (!engine.hasHub())
            return ae2s;
        return ImmutableSet.<ICraftingCPU>builder().addAll(ae2s).add(idle).addAll(working()).build();
    }

    public boolean has(HubCpu cpu) {
        return engine.hasHub() && (cpu == idle || cpu.job() != null && !cpu.job().isFinished());
    }

    public long requested(AEKey what) {
        return engine.requested(Keys.of(what));
    }

    public boolean isRequestingAny() {
        return !engine.jobs().isEmpty();
    }

    /** What AE2 plans with: not the patterns only a hub holds, as AE2 can send nothing there and its CPU would wait for ever. */
    public Collection<IPatternDetails> forAe2(CraftingService crafting, Collection<IPatternDetails> patterns) {
        if (reading || patterns.isEmpty() || !engine.hasHub())
            return patterns;
        List<IPatternDetails> out = new ArrayList<>(patterns.size());
        for (IPatternDetails details : patterns)
            for (ICraftingProvider provider : crafting.getProviders(details))
                if (!(provider instanceof Ae2Host.Patterns)) {
                    out.add(details);
                    break;
                }
        return out.size() == patterns.size() ? patterns : out;
    }

    /** All that make {@code made}, for the engine. */
    Collection<IPatternDetails> patternsFor(CraftingService crafting, AEKey made) {
        reading = true;
        try {
            return crafting.getCraftingFor(made);
        } finally {
            reading = false;
        }
    }
}
