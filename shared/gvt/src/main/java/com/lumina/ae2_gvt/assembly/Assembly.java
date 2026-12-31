package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.storage.Storage;
import com.lumina.ae2_gvt.hub.HubPort;
import com.lumina.ae2_gvt.hub.HubStructure;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.lmb.core.Instance;
import com.lumina.lmb.world.Multiblocks;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * What the pattern assembly and the stock assembly share: each is built into a machine ({@link Assemblies}) and keeps orders, materials and all, that
 * the controllers read here and work on. The assemblies of a complete machine are joined, so one cable to any of them is enough.
 */
public abstract class Assembly implements Machine {
    /** Dense: the other parts of its machine may get their channels through it. */
    static final NetworkNode.Spec NODE = new NetworkNode.Spec(true, true, true);
    private static final int LOOK_EVERY = 10;

    final Site site;
    @Nullable NetworkNode node;
    final List<Order> orders = new ArrayList<>();
    /** The kinds of complete machines it is part of, as last looked. */
    Set<AssemblyRecipes> machines = Set.of();
    private @Nullable List<Object> version;
    private final Set<NetworkNode> links = new LinkedHashSet<>();

    Assembly(Site site) {
        this.site = site;
    }

    abstract NetworkNode join();

    @Override
    public void started() {
        node = join();
    }

    @Override
    public void stopped() {
        node = null;
        links.clear();
    }

    /** The running network it is on; null while there is none. */
    public @Nullable Network network() {
        return node != null && node.isActive() && node.service() instanceof NetworkEngine engine ? engine.network() : null;
    }

    /** Its place in the network; null until it is started. */
    public @Nullable NetworkNode node() {
        return node;
    }

    void changed() {
        site.changed();
    }

    /** It is built into a complete machine. */
    public boolean isAttached() {
        return !machines.isEmpty();
    }

    @Override
    public int every() {
        return 1;
    }

    @Override
    public void tick() {
        tidy();
        if (Math.floorMod(site.world().getGameTime() + site.pos().packed(), LOOK_EVERY) != 0)
            return;
        link();
        Set<AssemblyRecipes> now = findMachines();
        List<Object> version = Assemblies.version();
        boolean changed = !now.equals(machines) || !version.equals(this.version);
        machines = now;
        this.version = version;
        looked(changed);
    }

    /** Twice a second; {@code changed}: it is in other machines than before, or the recipes are new. */
    abstract void looked(boolean changed);

    private List<Instance<Block>> formed() {
        List<Instance<Block>> out = new ArrayList<>();
        for (Instance<Block> machine : Multiblocks.owners(site.world(), site.pos()))
            if (machine.isFormed())
                out.add(machine);
        return out;
    }

    Set<AssemblyRecipes> findMachines() {
        Set<AssemblyRecipes> found = new LinkedHashSet<>();
        for (Instance<Block> machine : formed()) {
            AssemblyRecipes recipes = Assemblies.of(machine.definition().id());
            if (recipes != null)
                found.add(recipes);
        }
        return found;
    }

    private @Nullable NetworkNode nodeAt(Pos pos) {
        Machine part = site.world().machine(pos);
        return part instanceof Assembly assembly ? assembly.node : part instanceof HubPort port ? port.node() : null;
    }

    /**
     * To the first hub port of each of its machines, or without one to the first assembly, the same for all of them. Two networks that each have an ME controller stay
     * apart: joined, both would stop.
     */
    private void link() {
        if (node == null)
            return;
        Set<NetworkNode> wanted = new LinkedHashSet<>();
        for (Instance<Block> machine : formed()) {
            Pos first = null;
            for (List<String> kinds : List.of(List.of(HubStructure.PORT), List.of(Assemblies.PATTERN, Assemblies.STOCK)))
                if (first == null)
                    for (String kind : kinds)
                        for (long at : machine.members(kind)) {
                            Pos pos = new Pos(at);
                            if (nodeAt(pos) != null && (first == null || pos.packed() < first.packed()))
                                first = pos;
                        }
            if (first != null && !first.equals(site.pos()))
                wanted.add(nodeAt(first));
        }
        for (NetworkNode old : new ArrayList<>(links))
            if (!wanted.contains(old) || !node.isLinked(old)) {
                node.unlink(old);
                links.remove(old);
            }
        // those side by side are joined by themselves
        for (NetworkNode other : wanted)
            if (!links.contains(other) && node.service() != other.service() && node.mayLink(other) && node.link(other))
                links.add(other);
    }

    // ── orders ──

    public List<Order> orders() {
        return orders;
    }

    private void tidy() {
        Network network = orders.isEmpty() ? null : network();
        if (network == null)
            return;
        for (Order order : orders) {
            if (order.left > 0 && order.recipe() == null)
                order.giveUp();     // a reload took the recipe away
            if (!order.undelivered.isEmpty()) {
                order.deliver(network.storage());
                changed();
            }
        }
        if (orders.removeIf(Order::finished))
            changed();
    }

    /** For the screen, the most first: the materials still to be used, or what is to go into the network. */
    List<Map.Entry<Key, Long>> held(boolean materials) {
        Map<Key, Long> all = new HashMap<>();
        for (Order order : orders)
            if (materials)
                order.addMaterials(all);
            else
                order.undelivered.forEach((key, amount) -> Order.add(all, key, amount));
        List<Map.Entry<Key, Long>> out = new ArrayList<>(all.entrySet());
        out.sort((a, b) -> a.getValue().equals(b.getValue()) ? a.getKey().id().compareTo(b.getKey().id()) : Long.compare(b.getValue(), a.getValue()));
        return out;
    }

    /** What the orders hold goes back into the network: it can be far more than a chunk could take. Only what has no room there falls out. */
    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        Network network = network();
        Map<Key, Long> rest = new LinkedHashMap<>();
        for (Order order : orders) {
            order.giveUp();
            if (network != null)
                order.deliver(network.storage());
            order.undelivered.forEach((key, amount) -> Order.add(rest, key, amount));
        }
        orders.clear();
        Storage.recover(rest, drops);
    }

    // ── saving ──

    @Override
    public void save(Data out) {
        DataList list = new DataList();
        for (Order order : orders)
            list.add(order.save());
        out.put("orders", list);
    }

    @Override
    public void load(Data saved) {
        orders.clear();
        for (Data each : saved.getList("orders")) {
            Order order = Order.load(this, each);
            if (order != null)
                orders.add(order);
        }
    }

    static <T> List<T> copy(List<T> of) {
        return Collections.unmodifiableList(new ArrayList<>(of));
    }
}
