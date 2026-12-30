package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Face;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.network.PatternHolder;
import com.lumina.bridge.network.ProviderNode;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.ScreenSpec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

/**
 * The own pattern provider of a multiblock machine, built in instead of one of its blocks. Its patterns are offered to the ME network it is cabled to
 * while a machine it is part of is complete. What the network sends for them is kept here as orders, materials and all; the controllers read them here
 * and do the work, so any number of machines built round it work on the same orders. A pattern the machine has no recipe for is not offered.
 */
public final class PatternAssembly extends Assembly implements PatternHolder {
    public static final ScreenSpec SCREEN = PatternAssemblyPanel.SCREEN;
    static final int SLOTS = 36;
    /** Different orders kept; more of one that is kept always fits. */
    private static final int MOST_ORDERS = 64;
    /** All there are, in every world: what is made for a network may come from several. */
    private static final Set<PatternAssembly> ALL = Collections.newSetFromMap(new WeakHashMap<>());

    final PatternSlots patterns = new PatternSlots(SLOTS, this::patternsChanged);
    /** Null: to be read from the slots again. */
    private @Nullable List<Key> offered;
    /** A bit for each slot with a pattern the machine cannot make. */
    private long unknown;
    /** Products a job waited for while they were still to be made, with the CPUs there were then. */
    private final Map<Key, Integer> awaited = new HashMap<>();

    PatternAssembly(Site site) {
        super(site);
    }

    @Override
    NetworkNode join() {
        ALL.add(this);
        return site.provider(NODE, this);
    }

    @Override
    public void stopped() {
        ALL.remove(this);
        super.stopped();
    }

    private void patternsChanged() {
        offered = null;
        site.changed();
        if (node instanceof ProviderNode provider)
            provider.patternsChanged();
    }

    @Override
    void looked(boolean changed) {
        if (changed)
            patternsChanged();
        giveBackCancelled();
    }

    // ── what it offers ──

    long unknown() {
        read();
        return unknown;
    }

    private List<Key> read() {
        if (offered == null) {
            List<Key> list = new ArrayList<>();
            unknown = 0;
            for (int i = 0; i < SLOTS; i++) {
                Key item = patterns.key(i);
                NetworkPattern pattern = item == null ? null : Hub.items.pattern(item, site.world());
                if (pattern != null && hasRecipe(pattern))
                    list.add(item);
                else if (item != null)
                    unknown |= 1L << i;
            }
            offered = list;
        }
        return offered;
    }

    private boolean hasRecipe(NetworkPattern pattern) {
        Map<Key, Long> sent = new LinkedHashMap<>();
        for (NetworkPattern.Input in : pattern.inputs())
            sent.merge(in.options().get(0).key(), in.options().get(0).amount(), Long::sum);
        Collection<AssemblyRecipes> asked = machines.isEmpty() ? Assemblies.all() : machines;
        for (AssemblyRecipes machine : asked)
            if (machine.match(pattern.outputs(), sent, null) != null)
                return true;
        return false;
    }

    @Override
    public List<Key> patterns() {
        return isAttached() ? read() : List.of();
    }

    @Override
    public ItemSlots shelf() {
        return patterns;
    }

    // ── orders ──

    @Override
    public boolean isBusy() {
        return orders.size() >= MOST_ORDERS;
    }

    @Override
    public boolean push(NetworkPattern pattern, Map<Key, Long> oneRun, long copies) {
        Network network = network();
        if (network == null || copies <= 0)
            return false;
        for (AssemblyRecipes machine : findMachines()) {
            AssemblyRecipes.Match match = machine.match(pattern.outputs(), oneRun, network.storage());
            if (match != null)
                return keep(match, oneRun, copies);
        }
        return false;
    }

    /** Adds that many copies to an order like it, or keeps it as a new one; what a copy does not use up is to go back. False if there is no room. */
    private boolean keep(AssemblyRecipes.Match match, Map<Key, Long> sent, long copies) {
        Order order = new Order(match.recipe().id(), this, match.runs(), match.used());
        Order waiting = null;
        for (Order other : orders)
            if (other.left > 0 && other.sameAs(order))
                waiting = other;
        if (waiting == null && isBusy())
            return false;
        long before = waiting == null ? 0 : waiting.runs;
        if (copies > (Long.MAX_VALUE - before) / match.runs() || !order.countable(match.recipe(), before + copies * match.runs()))
            return false;
        if (waiting == null)
            orders.add(waiting = order);
        waiting.runs += copies * match.runs();
        waiting.left += copies * match.runs();
        for (Map.Entry<Key, Long> each : sent.entrySet()) {
            long back = (each.getValue() - match.used().getOrDefault(each.getKey(), 0L)) * copies;
            if (back > 0)
                waiting.undelivered.merge(each.getKey(), back, Math::addExact);
        }
        site.changed();
        return true;
    }

    /** The player's button: nothing kept here is made any more, and all materials go back. */
    void returnMaterials() {
        orders.forEach(Order::giveUp);
    }

    // ── cancelled jobs ──

    /**
     * Gives back the materials of a cancelled job: nobody tells a provider that a job it got them from is no more, and they would be made for nobody. Seen
     * by the network waiting for less than is still to be made here and in the other assemblies on it, after it had waited for all of that. With fewer
     * CPUs than then nothing is done: they may only be cut off for a moment.
     */
    private void giveBackCancelled() {
        Network network = orders.isEmpty() ? null : network();
        if (network == null) {
            if (orders.isEmpty())
                awaited.clear();
            return;
        }
        Set<Key> products = new LinkedHashSet<>();
        for (Order order : orders)
            if (order.left > 0)
                outputs(order).forEach(out -> products.add(out.key()));
        awaited.keySet().retainAll(products);
        int crafters = network.crafters();
        Map<Key, Long> unwanted = new HashMap<>();
        for (Key product : products) {
            double coming = 0;
            for (PatternAssembly each : ALL)
                if (each == this || each.network() == network)
                    for (Order order : each.orders) {
                        coming += order.undelivered.getOrDefault(product, 0L);
                        for (Stack out : outputs(order))
                            if (out.key().equals(product))
                                coming += (double) out.amount() * order.left;
                    }
            long waited = network.requested(product);
            if (waited >= coming)
                awaited.put(product, crafters);
            else if (awaited.getOrDefault(product, Integer.MAX_VALUE) <= crafters)
                unwanted.put(product, (long) Math.min(Long.MAX_VALUE, coming - waited));
        }
        for (int i = orders.size() - 1; i >= 0 && !unwanted.isEmpty(); i--)     // the last came last
            giveBack(orders.get(i), unwanted);
    }

    private void giveBack(Order order, Map<Key, Long> unwanted) {
        long runs = order.left;
        boolean any = false;
        for (Stack out : outputs(order)) {
            // a by-product the pattern does not name was never waited for, and says nothing
            if (!awaited.containsKey(out.key()))
                continue;
            any = true;
            runs = Math.min(runs, unwanted.getOrDefault(out.key(), 0L) / out.amount());
        }
        if (!any || runs <= 0)
            return;
        order.giveUp(runs);
        for (Stack out : outputs(order))
            unwanted.merge(out.key(), -out.amount() * runs, Long::sum);
    }

    private static List<Stack> outputs(Order order) {
        AssemblyRecipe recipe = order.recipe();
        return recipe == null ? List.of() : recipe.outputs();
    }

    // ── the player, saving ──

    @Override
    public boolean used(Player player, Face face) {
        player.open(PatternAssemblyPanel.SCREEN, site);
        return true;
    }

    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        super.broken(drops);
        for (int i = 0; i < SLOTS; i++)
            if (patterns.key(i) != null)
                drops.accept(patterns.key(i), 1L);
    }

    @Override
    public void save(Data out) {
        super.save(out);
        out.put("patterns", patterns.save());
    }

    @Override
    public void load(Data saved) {
        super.load(saved);
        patterns.load(saved.getList("patterns"));
        offered = null;
    }
}
