package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Face;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.screen.ScreenSpec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Keeps a multiblock machine at work without any order. The player marks materials, or lets {@link AutoPull} mark what the network has; whenever the
 * machine has nothing ordered to do, a batch of them, as large as the machine and the network's stock allow, is drawn from the ME network and kept here
 * as an order like those of a pattern assembly. The products go back into the network the same way.
 * <p>
 * Which recipes: those the marks alone are enough for, moulds and the like included, each if it uses a mark no recipe with more materials uses already, so a
 * mark meant for a big recipe is not eaten by a small one. Of recipes that need a {@link AssemblyRecipe#circuit} those of the one chosen here run.
 */
public final class StockAssembly extends Assembly {
    public static final ScreenSpec SCREEN = StockAssemblyPanel.SCREEN;
    static final int MARKS = 64, MOST_CIRCUIT = 999;
    /** Marks have no amount: with this much of each, every recipe made of them only is covered; sums of it are still far from overflowing. */
    private static final long PLENTY = 1L << 50;
    /** How often the network is looked through for things to mark, and at most how many new kinds of things a look checks. */
    private static final int PULL_TICKS = 50, PULL_CHECKS = 512;
    /** After finding nothing in the network, this long until the next look; with more recipes than the machine has lines, how long each has one. */
    private static final int LOOK_AGAIN_TICKS = 5, TURN_TICKS = 20;
    private static final int MOST_CHOICES = 256;

    /** What marks the materials: the player, or the network's stock of the things the machine has a recipe for. */
    enum AutoPull {
        OFF, ALL, ITEMS,
        /** and whatever else is no item */
        FLUIDS;

        private boolean wants(Key key) {
            return this == ALL || this != OFF && key.kind() == Key.Kind.ITEM == (this == ITEMS);
        }

        AutoPull next() {
            return values()[(ordinal() + 1) % values().length];
        }

        static AutoPull of(String name) {
            for (AutoPull mode : values())
                if (mode.name().equals(name))
                    return mode;
            return OFF;
        }
    }

    /** A recipe that runs by itself, and the kind of machine that has it. */
    private record Marked(AssemblyRecipes machine, AssemblyRecipe recipe) {
    }

    private final Key[] marks = new Key[MARKS];
    private AutoPull autoPull = AutoPull.OFF;
    /** Off: no new batches; those here are still done. */
    private boolean working = true;
    /** 0 for none. */
    private int circuit;
    /** What the network marked; the player's marks are kept meanwhile. */
    private List<Key> pulled = List.of();
    private long nextPull;
    /** Whether a recipe wants a thing, as far as asked since the machines or recipes last changed. */
    private final Map<Key, Boolean> wanted = new HashMap<>();
    private @Nullable List<AssemblyRecipe> wanting;
    /** Null: to be found from the marks again. */
    private @Nullable List<Marked> made;
    /** A bit for each mark no recipe uses. */
    private long unused;
    /** By circuit, what the marks can make with it. */
    private final Map<Integer, Set<Key>> choices = new TreeMap<>();
    /** For a kind of machine: when to look into the network again. */
    private final Map<AssemblyRecipes, Long> nextLook = new HashMap<>();
    /** For a kind of machine that does one recipe at a time: which it did last. */
    private final Map<AssemblyRecipes, Integer> last = new HashMap<>();

    StockAssembly(Site site) {
        super(site);
    }

    @Override
    NetworkNode join() {
        return site.node(NODE);
    }

    @Override
    void looked(boolean changed) {
        if (changed)
            forget();
        if (autoPull != AutoPull.OFF && site.world().getGameTime() >= nextPull)
            pull();
        // what is not marked any more, or has no machine to be made in, goes back
        for (Order order : orders)
            if (order.left > 0 && (machines.isEmpty() || made().stream().noneMatch(m -> m.recipe.id().equals(order.id))))
                order.giveUp();
    }

    // ── marks ──

    /** @param key null to clear it */
    void mark(int slot, @Nullable Key key) {
        marks[slot] = key;
        settingsChanged();
    }

    AutoPull autoPull() {
        return autoPull;
    }

    void autoPull(AutoPull mode) {
        autoPull = mode;
        pulled = List.of();
        settingsChanged();
    }

    boolean isWorking() {
        return working;
    }

    void working(boolean on) {
        working = on;
        site.changed();
    }

    int circuit() {
        return circuit;
    }

    void circuit(int number) {
        circuit = Math.max(0, Math.min(MOST_CIRCUIT, number));
        settingsChanged();
    }

    private void settingsChanged() {
        forget();
        site.changed();
    }

    /** What was found out from the marks and recipes is to be found out again. */
    private void forget() {
        made = null;
        wanted.clear();
        wanting = null;
        nextPull = 0;
        nextLook.clear();
    }

    /** What each circuit would make of the marks, with the circuit's number as the amount. */
    List<Stack> choices() {
        made();
        List<Stack> out = new ArrayList<>();
        choices.forEach((number, things) -> things.forEach(thing -> out.add(new Stack(thing, number))));
        return out.subList(0, Math.min(MOST_CHOICES, out.size()));
    }

    /** What is marked in a slot, by the player or by the network. */
    @Nullable Key marked(int slot) {
        return autoPull == AutoPull.OFF ? marks[slot] : slot < pulled.size() ? pulled.get(slot) : null;
    }

    /** How much of it the network has. */
    long stock(Key key) {
        Network network = network();
        return network == null ? 0 : network.storage().extract(key, Long.MAX_VALUE, true);
    }

    /**
     * Marks what the network has and a recipe wants. What is marked already stays in its place while there is any of it, in the network or in a batch here:
     * a batch whose material is not marked any more would be given back.
     */
    private void pull() {
        Network network = network();
        if (network == null)
            return;
        Map<Key, Long> stock = new LinkedHashMap<>(), here = new HashMap<>();
        network.storage().forEach(stock::put);
        for (Order order : orders)
            order.addMaterials(here);
        Set<Key> found = new LinkedHashSet<>();
        for (Key key : pulled)
            if (here.containsKey(key) || stock.getOrDefault(key, 0L) > 0 && wants(key))
                found.add(key);
        int checks = 0;
        for (Map.Entry<Key, Long> each : stock.entrySet()) {
            if (found.size() >= MARKS || checks >= PULL_CHECKS)
                break;
            Key key = each.getKey();
            if (each.getValue() <= 0 || !autoPull.wants(key))
                continue;
            if (!wanted.containsKey(key))
                checks++;
            if (wants(key))
                found.add(key);
        }
        nextPull = checks >= PULL_CHECKS ? 0 : site.world().getGameTime() + PULL_TICKS;
        List<Key> now = copy(new ArrayList<>(found));
        if (!now.equals(pulled)) {
            pulled = now;
            made = null;
        }
    }

    /** Whether a recipe takes it. */
    private boolean wants(Key key) {
        if (wanting == null) {
            wanting = new ArrayList<>();
            for (AssemblyRecipes machine : machines)
                wanting.addAll(machine.all());
        }
        return wanted.computeIfAbsent(key, k -> wanting.stream().anyMatch(recipe -> recipe.takes(k)));
    }

    long unused() {
        made();
        return unused;
    }

    private Map<Key, Long> marked() {
        Map<Key, Long> amounts = new LinkedHashMap<>();
        for (int i = 0; i < MARKS; i++)
            if (marked(i) != null)
                amounts.put(marked(i), PLENTY);
        return amounts;
    }

    // ── what it makes ──

    private List<Marked> made() {
        if (made != null)
            return made;
        Map<Key, Long> have = marked();
        List<Marked> found = new ArrayList<>();
        Set<Key> used = new HashSet<>();
        choices.clear();
        // in no machine yet: as if in all, so that the marks can be set up before
        Collection<AssemblyRecipes> asked = machines.isEmpty() ? Assemblies.all() : machines;
        for (AssemblyRecipes machine : asked) {
            Set<Key> usedHere = new HashSet<>();
            for (AssemblyRecipe recipe : have.isEmpty() ? List.<AssemblyRecipe>of() : machine.covered(have)) {
                Set<Key> uses = recipe.uses(have);
                if (recipe.circuit() != 0) {
                    choices.computeIfAbsent(recipe.circuit(), k -> new LinkedHashSet<>()).add(recipe.outputs().get(0).key());
                    if (recipe.circuit() != circuit) {
                        used.addAll(uses);      // good for something, only not now
                        continue;
                    }
                }
                if (usedHere.addAll(uses))
                    found.add(new Marked(machine, recipe));
            }
            used.addAll(usedHere);
        }
        unused = 0;
        for (int i = 0; i < MARKS; i++)
            if (autoPull == AutoPull.OFF && marks[i] != null && !used.contains(marks[i]))
                unused |= 1L << i;
        return made = found;
    }

    // ── drawing materials ──

    /** For a machine with several lines: a batch of up to {@code most} runs for each of {@code lines} recipes, unless there is one still. */
    public void prepare(AssemblyRecipes machine, int lines, long most) {
        Network network = network();
        long now = site.world().getGameTime();
        if (network == null || !working || now < nextLook.getOrDefault(machine, 0L))
            return;
        List<AssemblyRecipe> recipes = made(machine);
        int first = recipes.size() <= lines ? 0 : (int) (now / TURN_TICKS % recipes.size());
        Map<Key, Long> have = null;
        boolean any = false;
        for (int i = 0; i < Math.min(lines, recipes.size()); i++) {
            AssemblyRecipe recipe = recipes.get((first + i) % recipes.size());
            if (has(recipe)) {
                any = true;
                continue;
            }
            if (have == null)
                have = available(network.storage());
            any |= draw(network.storage(), recipe, have, most) != null;
        }
        if (!any)
            nextLook.put(machine, now + LOOK_AGAIN_TICKS);
    }

    private List<AssemblyRecipe> made(AssemblyRecipes machine) {
        List<AssemblyRecipe> out = new ArrayList<>();
        for (Marked each : made())
            if (each.machine == machine)
                out.add(each.recipe);
        return out;
    }

    /** For a controller that does one recipe at a time: the batch to do next of those that {@code can} be done, claimed for it; null if there is none. */
    public @Nullable Order next(AssemblyRecipes machine, Predicate<AssemblyRecipe> can, long most, Object controller) {
        Network network = network();
        long now = site.world().getGameTime();
        if (network == null)
            return null;
        List<AssemblyRecipe> recipes = made(machine);
        for (Order order : orders)
            for (AssemblyRecipe recipe : recipes)
                if (order.ready() > 0 && recipe.id().equals(order.id) && can.test(recipe) && order.claim(controller, now))
                    return order;
        if (!working || now < nextLook.getOrDefault(machine, 0L))
            return null;
        Map<Key, Long> have = null;
        for (int i = 1; i <= recipes.size(); i++) {
            int at = (last.getOrDefault(machine, -1) + i) % recipes.size();
            AssemblyRecipe recipe = recipes.get(at);
            if (!can.test(recipe) || has(recipe))
                continue;
            if (have == null)
                have = available(network.storage());
            Order order = draw(network.storage(), recipe, have, most);
            if (order != null) {
                last.put(machine, at);
                order.claim(controller, now);
                return order;
            }
        }
        nextLook.put(machine, now + LOOK_AGAIN_TICKS);
        return null;
    }

    /** The network may have more again: the next look is not put off. */
    public void lookAgain(AssemblyRecipes machine) {
        nextLook.remove(machine);
    }

    /** A marked recipe that {@code cannot} be done yet, for a controller to get ready for; nothing is drawn for it. */
    public @Nullable AssemblyRecipe waiting(AssemblyRecipes machine, Predicate<AssemblyRecipe> cannot) {
        if (network() != null && working)
            for (AssemblyRecipe recipe : made(machine))
                if (cannot.test(recipe))
                    return recipe;
        return null;
    }

    /** Whether a batch of it is still here, or its products are, for want of room in the network. */
    private boolean has(AssemblyRecipe recipe) {
        return orders.stream().anyMatch(order -> !order.finished() && order.id.equals(recipe.id()));
    }

    /** What the network has of the marked things. */
    private Map<Key, Long> available(Contents storage) {
        Map<Key, Long> amounts = marked();
        amounts.replaceAll((key, amount) -> storage.extract(key, amount, true));
        amounts.values().removeIf(amount -> amount <= 0);
        return amounts;
    }

    /** Takes a batch of up to {@code most} runs out of the network, and out of {@code have}; null if there is not enough for one. */
    private @Nullable Order draw(Contents storage, AssemblyRecipe recipe, Map<Key, Long> have, long most) {
        long runs = recipe.most(have, most);
        Order order = null;
        Map<Key, Long> used = null;
        for (; runs > 0; runs /= 2) {
            used = recipe.take(have, runs);
            order = used == null ? null : new Order(recipe.id(), this, runs, used);
            if (order != null && order.countable(recipe, runs))
                break;
        }
        if (runs <= 0 || order == null)
            return null;
        Map<Key, Long> got = new LinkedHashMap<>();
        used.forEach((key, amount) -> got.put(key, storage.extract(key, amount, false)));
        orders.add(order);
        site.changed();
        if (!got.equals(used)) {
            // the network gave less than it had said: all of it back
            got.values().removeIf(amount -> amount <= 0);
            order.undelivered.putAll(got);
            return null;
        }
        order.runs = order.left = runs;
        used.forEach((key, amount) -> have.computeIfPresent(key, (k, had) -> had > amount ? had - amount : null));
        return order;
    }

    // ── the player, saving ──

    @Override
    public boolean used(Player player, Face face) {
        player.open(StockAssemblyPanel.SCREEN, site);
        return true;
    }

    /** Everything the player set. */
    @Override
    public Data settings() {
        DataList list = new DataList();
        for (int i = 0; i < MARKS; i++)
            if (marks[i] != null)
                list.add(new Data().putInt("slot", i).put("key", Hub.items.write(marks[i])));
        return new Data().put("marks", list).putString("autoPull", autoPull.name()).putBoolean("stopped", !working).putInt("circuit", circuit);
    }

    @Override
    public void settings(Data copied, Player player) {
        read(copied);
        site.changed();
    }

    private void read(Data saved) {
        Arrays.fill(marks, null);
        for (Data each : saved.getList("marks"))
            if (each.getInt("slot") >= 0 && each.getInt("slot") < MARKS)
                marks[each.getInt("slot")] = Hub.items.read(each.getData("key"));
        autoPull = AutoPull.of(saved.getString("autoPull"));
        working = !saved.getBoolean("stopped");
        circuit = Math.max(0, Math.min(MOST_CIRCUIT, saved.getInt("circuit")));
        pulled = List.of();
        forget();
    }

    @Override
    public void save(Data out) {
        super.save(out);
        out.put("settings", settings());
    }

    @Override
    public void load(Data saved) {
        super.load(saved);
        read(saved.getData("settings"));
    }
}
