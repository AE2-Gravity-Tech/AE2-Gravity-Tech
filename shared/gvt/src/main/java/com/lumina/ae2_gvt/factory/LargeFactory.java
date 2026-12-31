package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.assembly.Order;
import com.lumina.ae2_gvt.assembly.StockAssembly;
import com.lumina.bridge.Face;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.Energy;
import com.lumina.bridge.screen.ScreenSpec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The large gravity factory's controller. It keeps no orders: they are in the assemblies built into the machine, and each tick it does what it finds there, on up
 * to {@link #LINES} lines at once. So machines that share an assembly share its orders too. A run takes one tick whatever the recipe. In a tick a line does up to
 * {@link Parallel#runs} runs of one recipe, and no two lines the same recipe (two recipes that make the same thing are fine).
 * <ul>
 *   <li>gravitons: each run costs what its recipe says. The parallel costs {@link Parallel#cost} on top, for every tick the machine runs and not by the run. With
 *   too few for the parallel set it runs at the highest it can pay.</li>
 *   <li>energy: FE from any side, and what the lines need next from the ME network</li>
 * </ul>
 */
public final class LargeFactory implements Machine, Energy {
    static final int LINES = 4;
    public static final ScreenSpec SCREEN = LargePanel.SCREEN;
    /** The screen shows a finished order this long, and the machine looks at work: most orders take a tick or two. */
    private static final int SHOW_TICKS = 20;
    /** Half of what can be counted, so that adding to it is always safe. */
    private static final long MOST_ENERGY = Long.MAX_VALUE / 2;
    /** FE it holds, for each run a line can do at once. */

    /** What a line did in the last tick it ran. */
    record Work(String id, FactoryRecipe recipe, long runs) {
        /** Runs of several orders together may make more than can be counted; the screen shows the most then. */
        long times(long amount) {
            return (double) amount * runs >= Long.MAX_VALUE ? Long.MAX_VALUE : amount * runs;
        }
    }

    private final Site site;
    private int steps;
    private long energy;
    /** What each last did, so that a recipe stays on its line; never the same recipe twice; not saved. */
    private final Work[] lines = new Work[LINES];
    /** The parallel, in this tick. */
    private boolean paid;
    // for the screen only
    private final int[] shownTicks = new int[LINES];
    private final double[] energyUsed = new double[SHOW_TICKS], itemsMade = new double[SHOW_TICKS];
    private int workingTicks;

    private LargeFactory(Site site) {
        this.site = site;
    }

    public static void register(Registrar registrar) {
        registrar.block(BlockSpec.of("large_gravity_factory", GravityTech.ID, BlockSpec.Material.METAL, 2.2f, 11).turned(BlockSpec.Turn.FRONT).seeThrough().withWorkingLook()
                .withEffect(LargeEffect.SPEC).withMachine(LargeFactory::new));
        registrar.screen(SCREEN);
        registrar.command("gvt factory build", LargeStructure.BUILD);
    }

    /** Once the game's structures are there. */
    public static void start() {
        LargeStructure.register();
    }

    public boolean isFormed() {
        return LargeStructure.isFormed(site.world(), site.pos());
    }

    /** The assemblies of this machine that are on a running network. */
    private List<Assembly> assemblies() {
        List<Assembly> all = LargeStructure.assemblies(site.world(), site.pos());
        all.removeIf(assembly -> assembly.network() == null);
        return all;
    }

    boolean isConnected() {
        return !assemblies().isEmpty();
    }

    int steps() {
        return steps;
    }

    /** The player's choice: more runs in the same tick, and each tick dearer. */
    void steps(int steps) {
        this.steps = Math.max(0, Math.min(Parallel.last(), steps));
        site.changed();
    }

    // ── processing ──

    @Override
    public int every() {
        return 1;
    }

    @Override
    public void tick() {
        int now = (int) (site.world().getGameTime() % SHOW_TICKS);
        energyUsed[now] = itemsMade[now] = 0;
        for (int i = 0; i < LINES; i++)
            if (shownTicks[i] > 0 && --shownTicks[i] == 0)
                lines[i] = null;
        if (isFormed())
            work(now);
        site.working(workingTicks > 0);
        if (workingTicks > 0)
            workingTicks--;
    }

    private static @Nullable FactoryRecipe recipe(Order order) {
        return FactoryRecipes.find(order.id);
    }

    private static List<Order> orders(List<Assembly> assemblies) {
        List<Order> all = new ArrayList<>();
        for (Assembly assembly : assemblies)
            for (Order order : assembly.orders())
                if (recipe(order) != null)      // not one for another machine the assembly is part of too
                    all.add(order);
        return all;
    }

    private void work(int now) {
        List<Assembly> assemblies = assemblies();
        List<Order> orders = orders(assemblies);
        // the lines nothing is ordered for go to what the stock assemblies are marked with
        Set<String> ordered = new HashSet<>();
        for (Order order : orders)
            if (!order.isStock())
                ordered.add(order.id);
        boolean drawn = false;
        for (Assembly assembly : assemblies)
            if (ordered.size() < LINES && assembly instanceof StockAssembly stock) {
                stock.prepare(FactoryRecipes.FOR_ASSEMBLIES, LINES - ordered.size(), Parallel.runs(steps));
                drawn = true;
            }
        if (drawn)
            orders = orders(assemblies);
        if (orders.isEmpty())
            return;
        Assembly payer = assemblies.get(0);
        drawPower(payer.network(), orders);
        int payable = payableSteps(payer, orders);
        if (payable < 0)
            return;     // nothing here can be done now
        paid = false;
        Set<String> tried = new HashSet<>();
        boolean[] ran = new boolean[LINES];
        for (int stock = 0; stock < 2; stock++) {
            Set<String> ids = new LinkedHashSet<>();
            for (Order order : orders)
                if (order.isStock() == (stock == 1) && !tried.contains(order.id))
                    ids.add(order.id);
            tried.addAll(ids);
            // a recipe goes on on the line it is on; the lines left take the other recipes in turn
            for (int i = 0; i < LINES; i++)
                if (!ran[i] && lines[i] != null && ids.remove(lines[i].id))
                    ran[i] = fill(now, i, lines[i].id, orders, payer, payable);
            Iterator<String> others = ids.iterator();
            for (int i = 0; i < LINES; i++)
                while (!ran[i] && others.hasNext())
                    ran[i] = fill(now, i, others.next(), orders, payer, payable);
        }
        if (paid) {
            workingTicks = SHOW_TICKS;
            site.changed();
        }
    }

    /** A line's work of a tick: runs of one recipe, from all the orders of it, up to the parallel. False if none can be done. */
    private boolean fill(int now, int line, String id, List<Order> orders, Assembly payer, int steps) {
        FactoryRecipe r = FactoryRecipes.find(id);
        long runs = 0;
        for (Order order : orders)
            if (runs < Parallel.runs(steps) && order.id.equals(id))
                runs += run(now, order, r, payer, steps, Parallel.runs(steps) - runs);
        if (runs <= 0)
            return false;
        lines[line] = new Work(id, r, runs);
        shownTicks[line] = SHOW_TICKS;
        return true;
    }

    /** Does up to {@code most} runs of an order; how many it was. The first to run in a tick pays the parallel. */
    private long run(int now, Order order, FactoryRecipe r, Assembly payer, int steps, long most) {
        Network network = order.home.network();
        long n = runsNow(order, r, most, paid || network != payer.network() ? 0 : Parallel.cost(steps));
        if (n <= 0)
            return 0;
        if (!paid)
            take(payer.network(), Parallel.cost(steps), Parallel.cost(steps));
        paid = true;
        take(network, r.gravitons() * n, r.antigravitons() * n);
        energy -= r.energy() * n;
        energyUsed[now] += (double) r.energy() * n;
        for (Stack out : r.outputs())
            if (out.key().kind() == Key.Kind.ITEM)
                itemsMade[now] += (double) out.amount() * n;
        order.done(n, r.outputs());
        return n;
    }

    /** The parallel set, or the highest that can be paid and still leaves enough for a run; -1 when no order can go on. */
    private int payableSteps(Assembly payer, List<Order> orders) {
        Network network = payer.network();
        long gravitons = has(network, Gravitons.graviton()), antigravitons = has(network, Gravitons.antigraviton()), best = -1;
        for (Order order : orders) {
            FactoryRecipe r = recipe(order);
            if (runsNow(order, r, 1, 0) <= 0)
                continue;
            boolean same = order.home.network() == network;
            best = Math.max(best, Math.min(gravitons - (same ? r.gravitons() : 0), antigravitons - (same ? r.antigravitons() : 0)));
        }
        return best < 0 ? -1 : Parallel.payable(steps, best);
    }

    private static long has(Network network, Key what) {
        return network.storage().extract(what, Long.MAX_VALUE, true);
    }

    /** The runs of an order that can be done now, at most {@code most}, with {@code reserved} gravitons of each kind kept back for the parallel. */
    private long runsNow(Order order, FactoryRecipe r, long most, long reserved) {
        long n = Math.min(order.ready(), most);     // none when it is done, or its products have no room
        if (n > 0 && r.energy() > 0)
            n = Math.min(n, energy / r.energy());
        if (n > 0 && r.gravitons() > 0)
            n = Math.min(n, (has(order.home.network(), Gravitons.graviton()) - reserved) / r.gravitons());
        if (n > 0 && r.antigravitons() > 0)
            n = Math.min(n, (has(order.home.network(), Gravitons.antigraviton()) - reserved) / r.antigravitons());
        return Math.max(0, n);
    }

    private static void take(Network from, long gravitons, long antigravitons) {
        Contents storage = from.storage();
        if (gravitons > 0)
            storage.extract(Gravitons.graviton(), gravitons, false);
        if (antigravitons > 0)
            storage.extract(Gravitons.antigraviton(), antigravitons, false);
    }

    /**
     * Tops the buffer up to what the dearest recipes, one a line, can use next: whichever get to run, it is enough. Never more than half of what the network has, or
     * it would go dark.
     */
    private void drawPower(Network network, List<Order> orders) {
        Map<String, Double> runs = new HashMap<>();
        for (Order order : orders)
            runs.merge(order.id, (double) order.left(), Double::sum);
        List<Double> costs = new ArrayList<>();
        runs.forEach((id, n) -> costs.add(FactoryRecipes.find(id).energy() * Math.min(n, Parallel.runs(steps))));
        costs.sort(Comparator.reverseOrder());
        double use = 0;
        for (int i = 0; i < Math.min(LINES, costs.size()); i++)
            use += costs.get(i);
        double need = (Math.min(use, MOST_ENERGY) - energy) / Factory.FE_PER_AE;
        if (need > 0)
            energy += (long) (network.power().extract(Math.min(need, network.power().extract(Double.MAX_VALUE / 4, true) / 2), false) * Factory.FE_PER_AE);
    }

    // ── energy from cables ──

    @Override
    public Energy energy(@Nullable Face side) {
        return this;
    }

    @Override
    public long insert(long amount, boolean simulate) {
        long in = Math.max(0, Math.min(amount, capacity() - energy));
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
        return (long) Math.min(MOST_ENERGY, (double) Settings.LARGE_FACTORY_ENERGY.whole() * Parallel.runs(steps));
    }

    // ── what the player sees ──

    @Nullable Work line(int line) {
        return lines[line];
    }

    /** FE a tick, over the last second. */
    long powerUsed() {
        double all = 0;
        for (double each : energyUsed)
            all += each;
        return (long) (all / SHOW_TICKS);
    }

    long itemsPerMinute() {
        double all = 0;
        for (double each : itemsMade)
            all += each;
        return (long) (all * (60 * 20 / SHOW_TICKS));
    }

    @Override
    public boolean used(Player player, Face face) {
        if (com.lumina.ae2_gvt.building.Projection.asked(player, site.world(), site.pos()))
            return true;
        player.open(SCREEN, site);
        return true;
    }

    @Override
    public Data settings() {
        return new Data().putInt("steps", steps);
    }

    @Override
    public void settings(Data copied, Player player) {
        steps(copied.getInt("steps"));
    }

    @Override
    public void load(Data saved) {
        steps = Math.max(0, Math.min(Parallel.last(), saved.getInt("steps")));
        energy = Math.max(0, saved.getLong("energy"));
    }

    @Override
    public void save(Data out) {
        out.putInt("steps", steps).putLong("energy", energy);
    }
}
