package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.material.Materials;
import com.lumina.bridge.Face;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.Energy;
import com.lumina.bridge.port.FluidTanks;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The gravity processing factory, one block. It finds the recipe its inputs are enough for and runs it on FE, from cables or from its ME network, whose
 * gravitons a recipe may cost too: those are taken as it is done, and it waits on its last tick for them.
 * <ul>
 *   <li>each chaos matter in it doubles the runs it does at once, as far as all else goes; none is used up</li>
 *   <li>each speed card is one more step a tick, for the same energy in all</li>
 *   <li>a pattern provider beside it hands it whole patterns: what they ask for is done in turn, and no more than that; only without such orders is a recipe
 *   guessed from what lies in it</li>
 * </ul>
 */
public final class Factory implements Machine, Energy {
    public static final com.lumina.bridge.screen.ScreenSpec SCREEN = FactoryPanel.SCREEN;
    static final int SLOTS = 12, CARDS = 4, MOST_CHAOS = 16;
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(true, false, false);
    /** FE it holds and takes in a tick, for each run it can do at once. */
    private static final long HOLDS = 10_000_000, TAKES = 1_000_000;
    static final double FE_PER_AE = 2;
    private static final int STORE_EVERY = 10;
    /** It looks at work so long after the last step: short gaps would have it flicker. */
    private static final int WORKING_TICKS = 20;

    private final Site site;
    private @Nullable NetworkNode node;
    final Holding inputs = new Holding(SLOTS, this::slotsChanged), outputs = new Holding(SLOTS, this::slotsChanged);
    private final Doors doors = new Doors(inputs, outputs);
    final OnlySlots chaos, cards;
    private long energy;
    /** Taken from the network for a run that could not be paid whole; to go back. */
    private long owed, owedAnti;
    private boolean stores;
    private @Nullable FactoryRecipe recipe;
    /** ticks of it done, and how many runs those are */
    private int progress;
    private long runs = 1;
    /** Runs that providers asked for and are still to do, by recipe, first come first. */
    private final Map<String, Long> orders = new LinkedHashMap<>();
    private boolean look = true;
    private Object version;
    private int workingTicks;

    private Factory(Site site) {
        this.site = site;
        Key matter = Hub.items.named(Materials.full("chaos_matter")), card = Hub.items.speedCard();
        chaos = new OnlySlots(1, MOST_CHAOS, matter::equals, this::slotsChanged);
        cards = new OnlySlots(CARDS, 1, card::equals, site::changed);
    }

    public static void register(Registrar registrar) {
        registrar.block(BlockSpec.of("gravity_processing_factory", GravityTech.ID, BlockSpec.Material.METAL, 2.2f, 11).seeThrough().withWorkingLook().withMachine(Factory::new));
        registrar.screen(FactoryPanel.SCREEN);
    }

    private void slotsChanged() {
        look = true;
        site.changed();
    }

    // ── its network ──

    @Override
    public void started() {
        node = site.node(NODE);
    }

    @Override
    public void stopped() {
        node = null;
    }

    private @Nullable Network network() {
        return node != null && node.isActive() && node.service() instanceof NetworkEngine engine ? engine.network() : null;
    }

    boolean stores() {
        return stores;
    }

    /** What it makes goes into the network by itself. */
    void stores(boolean on) {
        stores = on;
        site.changed();
    }

    void returnInputs() {
        store(inputs);
    }

    private void store(Holding from) {
        Network network = network();
        if (network == null)
            return;
        for (int i = 0; i < from.size(); i++)
            if (from.key(i) != null)
                from.extract(i, network.storage().insert(from.key(i), from.amount(i), false), false);
    }

    // ── energy ──

    /** The runs it may do at once. */
    long parallel() {
        return 1L << chaos.total();
    }

    @Override
    public @Nullable Energy energy(@Nullable Face side) {
        return this;
    }

    @Override
    public long insert(long amount, boolean simulate) {
        long in = Math.max(0, Math.min(Math.min(amount, TAKES * parallel()), capacity() - energy));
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
        return HOLDS * parallel();
    }

    private void drawPower() {
        Network network = network();
        long room = Math.min(TAKES * parallel(), capacity() - energy);
        if (network != null && room > 0)
            energy += (long) (network.power().extract(room / FE_PER_AE, false) * FE_PER_AE);
    }

    // ── orders of pattern providers ──

    @Override
    public boolean takesPatterns() {
        return true;
    }

    @Override
    public boolean push(NetworkPattern pattern, Map<Key, Long> oneRun, long copies) {
        for (FactoryRecipe r : FactoryRecipes.making(pattern.outputs())) {
            long each = r.runs(pattern.outputs(), oneRun, inputs.all());
            if (each <= 0)
                continue;
            Map<Key, Long> sent = new LinkedHashMap<>();
            for (Map.Entry<Key, Long> e : oneRun.entrySet()) {
                if (e.getValue() > Long.MAX_VALUE / copies)
                    return false;
                sent.put(e.getKey(), e.getValue() * copies);
            }
            if (each > Long.MAX_VALUE / copies || !inputs.fits(sent))
                return false;
            sent.forEach((key, amount) -> inputs.insert(key, amount, false));
            orders.merge(r.id(), each * copies, Long::sum);
            slotsChanged();
            return true;
        }
        return false;
    }

    /** Ends those that cannot go on: their recipe is gone, or their materials were taken out. One whose catalyst is missing only waits. */
    private void dropOrders() {
        Map<Key, Long> have = inputs.all();
        if (orders.keySet().removeIf(id -> {
            FactoryRecipe r = FactoryRecipes.find(id);
            return r == null || r.without().take(have, 1) == null;
        }))
            site.changed();
    }

    // ── processing ──

    /** The one half done goes on; else the first asked for that can be done now, or the first of all, which waits; without any, what the inputs are enough for. */
    private @Nullable FactoryRecipe next() {
        dropOrders();
        Map<Key, Long> have = inputs.all();
        if (!orders.isEmpty()) {
            if (progress > 0 && recipe != null && orders.containsKey(recipe.id()))
                return recipe;
            FactoryRecipe first = null;
            for (String id : orders.keySet()) {
                FactoryRecipe r = FactoryRecipes.find(id);
                if (canRun(r, 1))
                    return r;
                first = first == null ? r : first;
            }
            return first;
        }
        if (have.isEmpty())
            return null;
        if (recipe != null && recipe.take(have, 1) != null)
            return recipe;
        List<FactoryRecipe> covered = FactoryRecipes.covered(have);
        return covered.isEmpty() ? null : covered.get(0);
    }

    @Override
    public int every() {
        return 1;
    }

    @Override
    public void tick() {
        long now = site.world().getGameTime();
        payBack();
        if (now % STORE_EVERY == 0) {
            if (stores)
                store(outputs);
            pullChaos();
        }
        if (version != FactoryRecipes.version()) {
            version = FactoryRecipes.version();
            recipe = recipe == null ? null : FactoryRecipes.find(recipe.id());
            look = true;
        }
        if (look) {
            inputs.gather();
            look = false;
            FactoryRecipe found = next();
            if (found != recipe) {
                recipe = found;
                progress = 0;
            }
        }
        if (recipe != null) {
            drawPower();
            for (int steps = 1 + cards.total(); steps > 0 && recipe != null && step(recipe); )
                steps--;
        }
        site.working(workingTicks > 0);
        if (workingTicks > 0)
            workingTicks--;
    }

    /** Fills up with chaos matter from the network. */
    private void pullChaos() {
        Network network = network();
        int room = MOST_CHAOS - chaos.total();
        if (network == null || room <= 0)
            return;
        Key matter = Hub.items.named(Materials.full("chaos_matter"));
        int got = (int) network.storage().extract(matter, room, false);
        if (got > 0)
            chaos.insert(matter, got, false);
    }

    /** One tick of it, for its share of the energy; the last one ends it. False when it cannot go on now. */
    private boolean step(FactoryRecipe r) {
        if (progress == 0) {
            runs = runsNow(r);
            if (runs == 0) {
                runs = 1;
                look |= orders.size() > 1;      // another may be able to
                return false;
            }
        }
        boolean last = progress >= r.time() - 1;
        long total = r.energy() * runs, share = total / r.time() + (last ? total % r.time() : 0);
        if (energy < share)
            return false;
        if (last)
            return finish(r, share);
        energy -= share;
        workingTicks = WORKING_TICKS;
        progress++;
        site.changed();
        return true;
    }

    private boolean finish(FactoryRecipe r, long share) {
        Map<Key, Long> used = r.take(inputs.all(), runs);
        if (used == null) {
            progress = 0;
            slotsChanged();
            return false;
        }
        if (!resultsFit(r, runs) || !pay(r, runs))
            return false;
        energy -= share;
        workingTicks = WORKING_TICKS;
        progress = 0;
        used.forEach(inputs::take);
        for (Stack out : r.outputs())
            outputs.insert(out.key(), out.amount() * runs, false);
        if (orders.containsKey(r.id())) {
            long left = orders.get(r.id()) - runs;
            if (left > 0)
                orders.put(r.id(), left);
            else
                orders.remove(r.id());
            if (left <= 0)
                recipe = null;
        }
        if (recipe != null && r.take(inputs.all(), 1) == null)
            recipe = null;
        slotsChanged();
        return recipe != null;
    }

    /** As many as the chaos matter allows, all else goes for, and no more than was asked for. */
    private long runsNow(FactoryRecipe r) {
        if (!canRun(r, 1))
            return 0;
        long low = 1, high = Math.min(parallel(), orders.isEmpty() ? Long.MAX_VALUE : orders.getOrDefault(r.id(), 1L));
        while (low < high) {
            long middle = low + (high - low + 1) / 2;
            if (canRun(r, middle))
                low = middle;
            else
                high = middle - 1;
        }
        return low;
    }

    private boolean canRun(FactoryRecipe r, long n) {
        return r.take(inputs.all(), n) != null && resultsFit(r, n) && canPay(r, n);
    }

    private boolean resultsFit(FactoryRecipe r, long n) {
        Map<Key, Long> made = new LinkedHashMap<>();
        for (Stack out : r.outputs())
            made.merge(out.key(), out.amount() * n, Long::sum);
        return outputs.fits(made);
    }

    // ── gravitons ──

    private boolean canPay(FactoryRecipe r, long n) {
        if (r.gravitons() == 0 && r.antigravitons() == 0)
            return true;
        Network network = network();
        return network != null && owed == 0 && owedAnti == 0 && has(network.storage(), Gravitons.graviton(), r.gravitons() * n) && has(network.storage(), Gravitons.antigraviton(), r.antigravitons() * n);
    }

    private static boolean has(Contents storage, Key what, long amount) {
        return amount == 0 || storage.extract(what, amount, true) >= amount;
    }

    /** All or nothing: what a network gives too little of goes back to it, and nothing else is paid before that. */
    private boolean pay(FactoryRecipe r, long n) {
        if (r.gravitons() == 0 && r.antigravitons() == 0)
            return true;
        if (!canPay(r, n))
            return false;
        Contents storage = network().storage();
        long first = r.gravitons() * n, second = r.antigravitons() * n;
        long got = first == 0 ? 0 : storage.extract(Gravitons.graviton(), first, false), gotToo = got < first || second == 0 ? 0 : storage.extract(Gravitons.antigraviton(), second, false);
        if (got == first && gotToo == second)
            return true;
        owed = got;
        owedAnti = gotToo;
        payBack();
        return false;
    }

    private void payBack() {
        Network network = owed == 0 && owedAnti == 0 ? null : network();
        if (network == null)
            return;
        if (owed > 0)
            owed -= network.storage().insert(Gravitons.graviton(), owed, false);
        if (owedAnti > 0)
            owedAnti -= network.storage().insert(Gravitons.antigraviton(), owedAnti, false);
        site.changed();
    }

    // ── what the player sees ──

    /** Of 1000. */
    int progress() {
        return recipe == null ? 0 : Math.min(1000, progress * 1000 / recipe.time());
    }

    @Override
    public boolean used(Player player, Face face) {
        player.open(FactoryPanel.SCREEN, site);
        return true;
    }

    @Override
    public ItemSlots slots(@Nullable Face side) {
        return doors.items;
    }

    @Override
    public FluidTanks tanks(@Nullable Face side) {
        return doors.fluids;
    }

    @Override
    public Data settings() {
        return new Data().putBoolean("stores", stores).putInt("cards", cards.total());
    }

    /** As with AE2's machines: the cards come out of the player's own slots, and those too many go back there. */
    @Override
    public void settings(Data copied, Player player) {
        stores(copied.getBoolean("stores"));
        int wanted = Math.max(0, Math.min(CARDS, copied.getInt("cards")));
        Key card = Hub.items.speedCard();
        if (wanted > cards.total())
            cards.insert(card, player.fetch(card, wanted - cards.total()), false);
        for (int i = CARDS - 1; i >= 0 && cards.total() > wanted; i--)
            if (cards.count(i) > 0 && player.store(card, 1) == 1)
                cards.extract(i, 1, false);
    }

    // ── saving ──

    @Override
    public void load(Data saved) {
        inputs.load(saved.getList("inputs"));
        outputs.load(saved.getList("outputs"));
        chaos.insert(Hub.items.named(Materials.full("chaos_matter")), saved.getInt("chaos"), false);
        cards.insert(Hub.items.speedCard(), saved.getInt("cards"), false);
        energy = Math.max(0, saved.getLong("energy"));
        stores = saved.getBoolean("stores");
        owed = saved.getLong("owed");
        owedAnti = saved.getLong("owedAnti");
        orders.clear();
        for (Data each : saved.getList("orders"))
            if (each.getLong("runs") > 0)
                orders.put(each.getString("recipe"), each.getLong("runs"));
        recipe = saved.contains("recipe") ? FactoryRecipes.find(saved.getString("recipe")) : null;
        progress = recipe == null ? 0 : saved.getInt("progress");
        runs = Math.max(1, saved.getLong("runs"));
        look = true;
    }

    @Override
    public void save(Data out) {
        DataList queue = new DataList();
        orders.forEach((id, left) -> queue.add(new Data().putString("recipe", id).putLong("runs", left)));
        out.put("inputs", inputs.save()).put("outputs", outputs.save()).putInt("chaos", chaos.total()).putInt("cards", cards.total()).putLong("energy", energy).putBoolean("stores", stores)
                .putLong("owed", owed).putLong("owedAnti", owedAnti).put("orders", queue).putInt("progress", progress).putLong("runs", runs);
        if (recipe != null)
            out.putString("recipe", recipe.id());
    }

    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        inputs.all().forEach(drops);
        outputs.all().forEach(drops);
        for (OnlySlots slots : new OnlySlots[]{chaos, cards})
            for (int i = 0; i < slots.size(); i++)
                if (slots.key(i) != null)
                    drops.accept(slots.key(i), (long) slots.count(i));
    }
}
