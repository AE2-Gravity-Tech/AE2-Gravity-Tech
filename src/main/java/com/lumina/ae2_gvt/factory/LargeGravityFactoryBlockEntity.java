package com.lumina.ae2_gvt.factory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.lumina.ae2_gvt.config.ServerConfig;
import com.lumina.ae2_gvt.blockentities.BlockEntities;
import com.lumina.ae2_gvt.graviton.GravitonKey;
import com.lumina.ae2_gvt.recipes.GravityProcessingRecipe;
import com.lumina.ae2_gvt.recipes.PatternMatch;
import com.lumina.lmb.assembly.AssemblyBlockEntity;
import com.lumina.lmb.assembly.AssemblyOrder;
import com.lumina.lmb.assembly.PatternAssemblyBlockEntity;
import com.lumina.lmb.assembly.StockAssemblyBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.config.PowerUnits;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * The large gravity factory's controller. It keeps no orders: they are in the pattern assemblies built into the
 * machine ({@link PatternAssemblyBlockEntity}, {@link StockAssemblyBlockEntity}), and each tick it does what it finds there, on up to
 * {@link FactoryStatus#LINES} lines at once. So machines that share an assembly share its orders too.
 * A run takes one tick whatever the recipe. In a tick a line takes up to {@link FactoryParallel#runs} runs of one recipe, and no
 * two lines the same recipe (two recipes that make the same thing are fine).
 * <p>
 * Gravitons: each run costs what its recipe says. The parallel costs {@link FactoryParallel#cost} on top, for every tick
 * the machine runs and not by the run. With too few for the parallel set it runs at the highest it can pay.
 * <p>
 * Energy: FE from any side, and what the lines need next from the ME network.
 */
public class LargeGravityFactoryBlockEntity extends BlockEntity {
    /** The screen shows a finished order this long, and the machine looks at work: most orders take a tick or two. */
    private static final int SHOW_TICKS = 20;
    /** half of what can be counted, so that adding to it is always safe */
    private static final long MOST_ENERGY = Long.MAX_VALUE / 2;

    private int parallelSteps;
    private final Buffer energy = new Buffer();

    /** what each last did, so that a recipe stays on its line; never the same recipe twice; not saved */
    private final Work[] lines = new Work[FactoryStatus.LINES];
    /** the parallel, in this tick */
    private boolean paid;

    // for the screen only
    private final int[] shownTicks = new int[FactoryStatus.LINES];
    private final double[] energyUsed = new double[SHOW_TICKS], itemsMade = new double[SHOW_TICKS];
    private int workingTicks;

    public LargeGravityFactoryBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntities.LARGE_GRAVITY_FACTORY.get(), pos, state);
    }

    public boolean isFormed() {
        return level instanceof ServerLevel server && LargeGravityFactory.isFormed(server, worldPosition);
    }

    // ── parallel ──

    public int parallelSteps() {
        return parallelSteps;
    }

    /** The player's choice: more runs in the same tick, and each tick dearer. */
    public void setParallelSteps(int steps) {
        parallelSteps = Mth.clamp(steps, 0, FactoryParallel.lastPayableStep());
        setChanged();
    }

    /** The recipe's catalysts the network holds, laid out as slots; with no network all of them. */
    static appeng.util.ConfigInventory catalysts(GravityProcessingRecipe r, @Nullable MEStorage storage, @Nullable IActionSource by) {
        var slots = PatternMatch.slots(Math.max(1, r.catalysts().size()));
        for (int i = 0; i < r.catalysts().size(); i++) {
            for (var stack : r.catalysts().get(i).getItems()) {
                AEItemKey key = AEItemKey.of(stack);
                if (key != null && (storage == null || storage.extract(key, 1, Actionable.SIMULATE, by) > 0)) {
                    slots.setStack(i, new GenericStack(key, 1));
                    break;
                }
            }
        }
        return slots;
    }

    // ── processing ──

    static void serverTick(Level level, BlockPos pos, BlockState state, LargeGravityFactoryBlockEntity factory) {
        factory.tick((ServerLevel) level, state);
    }

    private void tick(ServerLevel level, BlockState state) {
        int now = (int) (level.getGameTime() % SHOW_TICKS);
        energyUsed[now] = itemsMade[now] = 0;
        for (int i = 0; i < lines.length; i++)
            if (shownTicks[i] > 0 && --shownTicks[i] == 0)
                lines[i] = null;
        if (isFormed())
            work(level, now);
        if (workingTicks > 0)
            workingTicks--;
        if (state.getValue(LargeGravityFactoryBlock.WORKING) != workingTicks > 0)
            level.setBlock(worldPosition, state.setValue(LargeGravityFactoryBlock.WORKING, workingTicks > 0), Block.UPDATE_ALL);
    }

    private void work(ServerLevel level, int now) {
        List<AssemblyBlockEntity> assemblies = assemblies(level);
        List<AssemblyOrder> orders = orders(assemblies);
        // the lines nothing is ordered for go to what the stock assemblies are marked with
        int free = lines.length - (int) orders.stream().filter(o -> !o.isStock()).map(o -> o.id).distinct().count();
        boolean drawn = false;
        for (AssemblyBlockEntity assembly : assemblies)
            if (free > 0 && assembly instanceof StockAssemblyBlockEntity stock) {
                stock.prepare(level, FactoryRecipes.INSTANCE, free, FactoryParallel.runs(parallelSteps));
                drawn = true;
            }
        if (drawn)
            orders = orders(assemblies);
        if (orders.isEmpty())
            return;
        AssemblyBlockEntity payer = assemblies.get(0);
        drawPower(level, payer.activeGrid(), orders);
        int steps = payableSteps(level, payer, orders);
        if (steps < 0)
            return;     // nothing here can be done now
        paid = false;
        Set<ResourceLocation> tried = new HashSet<>();
        boolean[] ran = new boolean[lines.length];
        for (boolean fromStock : new boolean[] {false, true}) {
            Set<ResourceLocation> ids = new LinkedHashSet<>();
            for (AssemblyOrder order : orders)
                if (order.isStock() == fromStock && !tried.contains(order.id))
                    ids.add(order.id);
            tried.addAll(ids);
            // a recipe goes on on the line it is on; the lines left take the other recipes in turn
            for (int i = 0; i < lines.length; i++)
                if (!ran[i] && lines[i] != null && ids.remove(lines[i].id))
                    ran[i] = fill(level, now, i, lines[i].id, orders, payer, steps);
            var others = ids.iterator();
            for (int i = 0; i < lines.length; i++)
                while (!ran[i] && others.hasNext())
                    ran[i] = fill(level, now, i, others.next(), orders, payer, steps);
        }
        if (paid) {
            workingTicks = SHOW_TICKS;
            setChanged();
        }
    }

    /** A line's work of a tick: runs of one recipe, from all the orders of it, up to the parallel. False if none can be done. */
    private boolean fill(ServerLevel level, int now, int line, ResourceLocation id, List<AssemblyOrder> orders,
                         AssemblyBlockEntity payer, int steps) {
        GravityProcessingRecipe r = null;
        long runs = 0;
        for (AssemblyOrder order : orders) {
            if (runs < FactoryParallel.runs(steps) && order.id.equals(id) && (r = FactoryRecipes.of(order, level)) != null)
                runs += run(level, now, order, r, payer, steps, FactoryParallel.runs(steps) - runs);
        }
        if (runs <= 0)
            return false;
        lines[line] = new Work(id, r, runs);
        shownTicks[line] = SHOW_TICKS;
        return true;
    }

    /** Does up to {@code most} runs of an order; how many it was. The first to run in a tick pays the parallel. */
    private long run(ServerLevel level, int now, AssemblyOrder order, GravityProcessingRecipe r, AssemblyBlockEntity payer, int steps, long most) {
        IGrid grid = order.home.activeGrid();
        long n = runsNow(order, r, most, paid || grid != payer.activeGrid() ? 0 : FactoryParallel.cost(steps));
        if (n <= 0)
            return 0;
        if (!paid)
            take(payer, order, FactoryParallel.cost(steps), FactoryParallel.cost(steps));
        paid = true;
        take(order.home, order, r.gravitons() * n, r.antigravitons() * n);
        energy.stored -= r.energy() * n;
        energyUsed[now] += (double) r.energy() * n;
        for (GenericStack out : r.outputs())
            if (out.what() instanceof AEItemKey)
                itemsMade[now] += (double) out.amount() * n;
        order.done(n, r.outputs());
        return n;
    }

    /**
     * The parallel set, or the highest that can be paid and still leaves enough for a run; -1 when no order can go on.
     */
    private int payableSteps(Level level, AssemblyBlockEntity payer, List<AssemblyOrder> orders) {
        MEStorage storage = payer.activeGrid().getStorageService().getInventory();
        IActionSource by = IActionSource.ofMachine(payer);
        long gravitons = storage.extract(GravitonKey.GRAVITON, Long.MAX_VALUE, Actionable.SIMULATE, by);
        long antigravitons = storage.extract(GravitonKey.ANTIGRAVITON, Long.MAX_VALUE, Actionable.SIMULATE, by);
        long best = -1;
        for (AssemblyOrder order : orders) {
            GravityProcessingRecipe r = FactoryRecipes.of(order, level);
            if (r == null || runsNow(order, r, 1, 0) <= 0)
                continue;
            boolean same = order.home.activeGrid() == payer.activeGrid();
            best = Math.max(best, Math.min(gravitons - (same ? r.gravitons() : 0), antigravitons - (same ? r.antigravitons() : 0)));
        }
        return best < 0 ? -1 : FactoryParallel.payable(parallelSteps, best);
    }

    /** The assemblies of this machine that are on a running network. */
    private List<AssemblyBlockEntity> assemblies(ServerLevel level) {
        List<AssemblyBlockEntity> found = new ArrayList<>();
        for (BlockPos pos : LargeGravityFactory.casings(getBlockState(), worldPosition))
            if (level.getBlockEntity(pos) instanceof AssemblyBlockEntity assembly && assembly.activeGrid() != null)
                found.add(assembly);
        return found;
    }

    public boolean isConnected() {
        return level instanceof ServerLevel server && !assemblies(server).isEmpty();
    }

    private static List<AssemblyOrder> orders(List<AssemblyBlockEntity> assemblies) {
        List<AssemblyOrder> all = new ArrayList<>();
        for (AssemblyBlockEntity assembly : assemblies)
            for (AssemblyOrder order : assembly.orders())
                if (FactoryRecipes.of(order, assembly.getLevel()) != null)      // not one for a fusion tower the assembly is part of too
                    all.add(order);
        return all;
    }

    /** The runs of an order that can be done now, at most {@code most}, with {@code reserved} gravitons of each kind kept back for the parallel. */
    private long runsNow(AssemblyOrder order, GravityProcessingRecipe r, long most, long reserved) {
        if (order.ready() <= 0)
            return 0;       // done, or no room for its products: it makes no more
        long n = Math.min(order.ready(), most);
        if (r.energy() > 0)
            n = Math.min(n, energy.stored / r.energy());
        MEStorage storage = order.home.activeGrid().getStorageService().getInventory();
        IActionSource by = IActionSource.ofMachine(order.home);
        if (n > 0 && r.gravitons() > 0)
            n = Math.min(n, (storage.extract(GravitonKey.GRAVITON, Long.MAX_VALUE, Actionable.SIMULATE, by) - reserved) / r.gravitons());
        if (n > 0 && r.antigravitons() > 0)
            n = Math.min(n, (storage.extract(GravitonKey.ANTIGRAVITON, Long.MAX_VALUE, Actionable.SIMULATE, by) - reserved) / r.antigravitons());
        return Math.max(0, n);
    }

    private static void take(AssemblyBlockEntity from, AssemblyOrder order, long gravitons, long antigravitons) {
        MEStorage storage = from.activeGrid().getStorageService().getInventory();
        IActionSource by = IActionSource.ofMachine(from);
        long got = gravitons <= 0 ? 0 : storage.extract(GravitonKey.GRAVITON, gravitons, Actionable.MODULATE, by);
        long gotAnti = antigravitons <= 0 ? 0 : storage.extract(GravitonKey.ANTIGRAVITON, antigravitons, Actionable.MODULATE, by);
        if (got < gravitons || gotAnti < antigravitons)
            com.mojang.logging.LogUtils.getLogger().warn("The network gave {} + {} gravitons of the {} + {} it had said for {}",
                    got, gotAnti, gravitons, antigravitons, order.id);
    }

    /**
     * Tops the buffer up to what the dearest recipes, one a line, can use next: whichever get to run, it is enough. Never
     * more than half of what the network has, or it would go dark.
     */
    private void drawPower(Level level, IGrid grid, List<AssemblyOrder> orders) {
        Map<ResourceLocation, Double> runs = new HashMap<>();
        Map<ResourceLocation, GravityProcessingRecipe> recipes = new HashMap<>();
        for (AssemblyOrder order : orders) {
            GravityProcessingRecipe r = FactoryRecipes.of(order, level);
            if (r != null) {
                runs.merge(order.id, (double) order.left(), Double::sum);
                recipes.put(order.id, r);
            }
        }
        List<Double> costs = new ArrayList<>();
        recipes.forEach((id, r) -> costs.add((double) r.energy() * Math.min(runs.get(id), FactoryParallel.runs(parallelSteps))));
        costs.sort(Comparator.reverseOrder());
        double use = 0;
        for (int i = 0; i < Math.min(lines.length, costs.size()); i++)
            use += costs.get(i);
        double need = Math.min(use, MOST_ENERGY) - energy.stored;
        if (need <= 0)
            return;
        var service = grid.getEnergyService();
        double want = Math.min(PowerUnits.FE.convertTo(PowerUnits.AE, need), service.getStoredPower() / 2);
        energy.stored += (long) PowerUnits.AE.convertTo(PowerUnits.FE, service.extractAEPower(want, Actionable.MODULATE, PowerMultiplier.ONE));
    }

    public IEnergyStorage getEnergy() {
        return energy;
    }

    // ── screen ──

    public FactoryStatus status() {
        List<FactoryStatus.Line> working = new ArrayList<>();
        for (Work line : lines)
            working.add(line == null ? null : line.shown());
        double used = 0, made = 0;
        for (int i = 0; i < SHOW_TICKS; i++) {
            used += energyUsed[i];
            made += itemsMade[i];
        }
        return new FactoryStatus(working, (long) (used / SHOW_TICKS), (long) (made * (60 * 20 / SHOW_TICKS)));
    }

    /** What a line did in the last tick it ran. */
    private record Work(ResourceLocation id, GravityProcessingRecipe recipe, long runs) {
        /** Runs of several orders together may make more than can be counted; the screen shows the most then. */
        private long times(long amount) {
            return (double) amount * runs >= Long.MAX_VALUE ? Long.MAX_VALUE : amount * runs;
        }

        FactoryStatus.Line shown() {
            GenericStack out = recipe.outputs().get(0);
            return new FactoryStatus.Line(new GenericStack(out.what(), times(out.amount())), times(recipe.energy()),
                    times(recipe.gravitons()), times(recipe.antigravitons()));
        }
    }

    // ── saving ──

    @Override
    protected void saveAdditional(CompoundTag output) {
        super.saveAdditional(output);
        output.putInt("parallel", parallelSteps);
        output.putLong("energy", energy.stored);
    }

    @Override
    public void load(CompoundTag input) {
        super.load(input);
        parallelSteps = Mth.clamp(input.getInt("parallel"), 0, FactoryParallel.lastPayableStep());
        energy.stored = Math.max(0, input.getLong("energy"));
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return com.lumina.ae2_gvt.client.renderer.LargeGravityFactoryRenderer.renderBox(this);
    }

    // 1.20.1: the block entity answers for its capabilities
    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(net.minecraftforge.common.capabilities.Capability<T> cap,
                                                                            @Nullable net.minecraft.core.Direction side) {
        if (cap == net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY)
            return net.minecraftforge.common.util.LazyOptional.of(this::getEnergy).cast();
        return super.getCapability(cap, side);
    }

    /** FE in from cables, none out. */
    private final class Buffer implements IEnergyStorage {
        long stored;

        private long capacity() {
            return (long) Math.min(MOST_ENERGY, (double) ServerConfig.of(ServerConfig.LARGE_FACTORY_ENERGY) * FactoryParallel.runs(parallelSteps));
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int got = (int) Math.min(toReceive, Math.max(0, capacity() - stored));
            if (got > 0 && !simulate) {
                stored += got;
                setChanged();
            }
            return got;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return (int) Math.min(stored, Integer.MAX_VALUE);
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(capacity(), Integer.MAX_VALUE);
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
