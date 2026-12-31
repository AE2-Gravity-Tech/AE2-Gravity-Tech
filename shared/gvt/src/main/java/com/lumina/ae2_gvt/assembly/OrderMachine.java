package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.factory.Factory;
import com.lumina.ae2_gvt.storage.Fe;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.Energy;
import com.lumina.bridge.port.Power;
import com.lumina.lmb.core.Instance;
import com.lumina.lmb.world.Multiblocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A ready controller for a machine that gets its work from the assemblies built into it: a run at a time on each of its lines, and never the same recipe on two.
 * A run takes its energy over its time, from cables or the assembly's network, and longer when there is less. The machine has no slots of its own.
 */
public abstract class OrderMachine implements Machine, Energy {
    /** It looks at work so long after a tick of it: it would flicker between two orders. */
    private static final int WORKING_TICKS = 20;

    /** What a run takes besides its materials, which are in the order. */
    public record Run(int time, long energy) {
    }

    public enum State {
        UNFORMED, UNCONNECTED, IDLE,
        /** what was made has no room in the network */
        FULL,
        /** it gets less energy than it could use */
        LOW_POWER,
        RUNNING
    }

    /** One recipe at a time. */
    private static final class Line {
        /** the run at work: its recipe, the energy it has got and the ticks it took */
        private String recipe = "";
        private long spent;
        private int ran;
        /** not saved, it is found again */
        private @Nullable Order work;
        /** what it makes; in the last tick */
        private List<Stack> making = List.of();
    }

    protected final Site site;
    private final String structure;
    private final AssemblyRecipes recipes;
    private final List<Line> lines = new ArrayList<>();
    private long energy;
    private int workingTicks;
    // for the screen
    private State state = State.UNFORMED;
    private int busy;
    private long used;

    /** @param structure as with {@link Assemblies#serve}, {@code recipes} too */
    protected OrderMachine(Site site, String structure, AssemblyRecipes recipes, int lines) {
        this.site = site;
        this.structure = structure;
        this.recipes = recipes;
        for (int i = 0; i < lines; i++)
            this.lines.add(new Line());
    }

    protected abstract Run run(AssemblyRecipe recipe);

    /** What a run that is done really made. */
    protected List<Stack> made(AssemblyRecipe recipe) {
        return recipe.outputs();
    }

    /** After each tick. */
    protected void looks(boolean working) {
        site.working(working);
    }

    @Override
    public int every() {
        return 1;
    }

    @Override
    public void tick() {
        work();
        looks(workingTicks > 0);
        if (workingTicks > 0)
            workingTicks--;
    }

    private void work() {
        busy = 0;
        used = 0;
        lines.forEach(line -> line.making = List.of());
        List<Assembly> assemblies = assemblies();
        if (assemblies == null || assemblies.isEmpty()) {
            lines.forEach(line -> line.work = null);
            state = assemblies == null ? State.UNFORMED : State.UNCONNECTED;
            return;
        }
        boolean low = false;
        for (Line line : lines) {
            if (line.work == null || line.work.ready() <= 0 || !assemblies.contains(line.work.home) || recipes.find(line.work.id) == null || !line.work.claim(line, now()))
                line.work = next(assemblies, line);
            if (line.work != null)
                low |= !step(line);
        }
        state = busy > 0 ? low ? State.LOW_POWER : State.RUNNING : isStuck(assemblies) ? State.FULL : State.IDLE;
    }

    private long now() {
        return site.world().getGameTime();
    }

    /** A tick of its run; false when it got less energy than it could use. */
    private boolean step(Line line) {
        Order order = line.work;
        AssemblyRecipe recipe = recipes.find(order.id);
        Run run = run(recipe);
        if (!line.recipe.equals(order.id)) {
            line.recipe = order.id;
            line.spent = 0;
            line.ran = 0;
        }
        long most = run.energy / run.time + (run.energy % run.time == 0 ? 0 : 1), want = Math.max(0, Math.min(most, run.energy - line.spent));
        long got = want == 0 ? 0 : draw(want, order.home.network());
        line.spent += got;
        if (got > 0 || want == 0) {
            line.ran = Math.min(run.time, line.ran + 1);
            workingTicks = WORKING_TICKS;
            site.changed();
        }
        busy++;
        used += got;
        line.making = recipe.outputs();
        if (line.spent >= run.energy && line.ran >= run.time) {
            line.spent = 0;
            line.ran = 0;
            order.done(1, made(recipe));
            // a line without work may just have had it rest, as it found nothing
            if (order.home instanceof StockAssembly stock)
                stock.lookAgain(recipes);
        }
        return got >= want;
    }

    /** Those of the complete machine that are on a running network; null when it is incomplete. */
    private @Nullable List<Assembly> assemblies() {
        Instance<Block> machine = Multiblocks.at(site.world(), site.pos());
        if (machine == null || !machine.isFormed() || !machine.definition().id().equals(structure))
            return null;
        List<Assembly> found = new ArrayList<>();
        for (String kind : List.of(Assemblies.PATTERN, Assemblies.STOCK))
            for (long at : machine.members(kind))
                if (site.world().machine(new Pos(at)) instanceof Assembly assembly && assembly.network() != null)
                    found.add(assembly);
        return found;
    }

    private @Nullable Order next(List<Assembly> assemblies, Line line) {
        // the recipes of the other lines, also of a run half done that has not found its order again
        Set<String> taken = new HashSet<>();
        for (Line other : lines)
            if (other != line && (other.work != null || other.ran > 0))
                taken.add(other.recipe);
        // the run half done goes on, if it can
        for (boolean same : new boolean[]{true, false})
            for (Assembly assembly : assemblies)
                for (Order order : assembly.orders())
                    if (!order.isStock() && order.ready() > 0 && (!same || order.id.equals(line.recipe)) && !taken.contains(order.id) && recipes.find(order.id) != null && order.claim(line, now()))
                        return order;
        for (Assembly assembly : assemblies)
            if (assembly instanceof StockAssembly stock) {
                Order order = stock.next(recipes, r -> !taken.contains(r.id()), 1, line);
                if (order != null)
                    return order;
            }
        return null;
    }

    private boolean isStuck(List<Assembly> assemblies) {
        for (Assembly assembly : assemblies)
            for (Order order : assembly.orders())
                if (order.isStuck() && recipes.find(order.id) != null)
                    return true;
        return false;
    }

    /** What cables brought first, then the FE that is stored, then power, of which the network keeps half of what it can hold. */
    private long draw(long want, @Nullable Network from) {
        long got = Math.min(want, energy);
        energy -= got;
        got += Fe.take(from, want - got);
        if (got < want && from != null) {
            Power power = from.power();
            double spare = (power.extract(Double.MAX_VALUE / 4, true) - power.room()) / 2, ask = Math.min((want - got) / Factory.FE_PER_AE, spare);
            if (ask > 0)
                got += (long) (power.extract(ask, false) * Factory.FE_PER_AE);
        }
        return Math.min(want, got);
    }

    // ── energy from cables ──

    @Override
    public Energy energy(@Nullable Face side) {
        return this;
    }

    @Override
    public long insert(long amount, boolean simulate) {
        long in = Math.max(0, Math.min(amount, Settings.MULTIBLOCK_ENERGY.whole() - energy));
        if (in > 0 && !simulate) {
            energy += in;
            site.changed();
        }
        return in;
    }

    @Override
    public long stored() {
        return energy;
    }

    @Override
    public long capacity() {
        return Settings.MULTIBLOCK_ENERGY.whole();
    }

    // ── what the player sees ──

    @Override
    public List<com.lumina.bridge.content.Text> about() {
        List<com.lumina.bridge.content.Text> out = new ArrayList<>();
        for (Stack each : making())
            out.add(com.lumina.bridge.content.Text.of("ae2_gvt.tooltip.making", each.key(), com.lumina.ae2_gvt.factory.Amounts.exact(each.amount())));
        return out;
    }

    /** What the lines make now. */
    protected final List<Stack> making() {
        List<Stack> out = new ArrayList<>();
        lines.forEach(line -> out.addAll(line.making));
        return out;
    }

    State state() {
        return state;
    }

    int busy() {
        return busy;
    }

    int lines() {
        return lines.size();
    }

    /** FE in this tick. */
    long used() {
        return used;
    }

    // ── saving ──

    @Override
    public void load(Data saved) {
        energy = Math.max(0, saved.getLong("energy"));
        DataList list = saved.getList("lines");
        for (int i = 0; i < Math.min(lines.size(), list.size()); i++) {
            lines.get(i).recipe = list.getData(i).getString("recipe");
            lines.get(i).spent = Math.max(0, list.getData(i).getLong("spent"));
            lines.get(i).ran = Math.max(0, list.getData(i).getInt("ran"));
        }
    }

    @Override
    public void save(Data out) {
        DataList list = new DataList();
        for (Line line : lines)
            list.add(new Data().putString("recipe", line.recipe).putLong("spent", line.spent).putInt("ran", line.ran));
        out.putLong("energy", energy).put("lines", list);
    }
}
