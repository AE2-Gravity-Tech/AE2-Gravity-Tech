package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * The hub's controller: one black-hole slot (capacity), one white-hole slot (parallel runs) and up to 50,000 encoded patterns. It brings the
 * engine to its network while the hub is formed and both slots hold units; otherwise AE2's own CPUs do the crafting. Cables do not reach
 * it: they join the hub at its {@link HubPort}s, which it links itself to.
 */
public final class TwinStarHub implements Machine, NetworkHost {
    static final String RUNNING = "running";
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(false, false, false);

    private final Site site;
    private final UnitSlots units;
    private final HubPatterns patterns;
    private @Nullable HostNode node;
    private final List<NetworkNode> ports = new ArrayList<>();
    /** The jobs while it is in no network. */
    private @Nullable Data parked;
    /** What the player attached to the network's patterns. */
    private @Nullable Data book;
    /** What the network is to have in stock. */
    private @Nullable Data requests;

    TwinStarHub(Site site) {
        this.site = site;
        units = new UnitSlots(site::changed);
        patterns = new HubPatterns(() -> {
            site.changed();
            if (node != null)
                node.patternsChanged();
        });
    }

    public Site site() {
        return site;
    }

    /** Black hole, then white hole. */
    public ItemSlots units() {
        return units;
    }

    /** Its place in the network; null until it is started. */
    public @Nullable HostNode node() {
        return node;
    }

    /** Null while it is in no network. */
    @Nullable NetworkEngine engine() {
        return node != null && node.service() instanceof NetworkEngine engine ? engine : null;
    }

    // ── what it brings to the network ──

    @Override
    public List<Key> patterns() {
        return patterns.all();
    }

    @Override
    public boolean store(Key pattern) {
        return patterns.hopper.insert(pattern, 1, false) == 1;
    }

    @Override
    public @Nullable BigInteger capacity() {
        Key unit = units.key(UnitSlots.BLACK);
        return unit == null ? BigInteger.ZERO : Hub.capacity(Hub.craftingTier(unit), units.count(UnitSlots.BLACK));
    }

    @Override
    public @Nullable BigInteger parallelism() {
        Key unit = units.key(UnitSlots.WHITE);
        return unit == null ? BigInteger.ZERO : Hub.parallelism(Hub.computingTier(unit), units.count(UnitSlots.WHITE));
    }

    public boolean isFormed() {
        return HubStructure.isFormed(site.world(), site.pos());
    }

    /** By a port that has one: AE2 lets the network through a port without. */
    private boolean hasChannel() {
        return ports.stream().anyMatch(NetworkNode::hasChannel);
    }

    private boolean hasUnits() {
        return units.key(UnitSlots.BLACK) != null && units.key(UnitSlots.WHITE) != null;
    }

    @Override
    public boolean isActive() {
        return isFormed() && hasChannel() && hasUnits();
    }

    @Override
    public void park(@Nullable Data jobs) {
        parked = jobs;
        site.changed();
    }

    @Override
    public @Nullable Data takeParked() {
        Data jobs = parked;
        parked = null;
        return jobs;
    }

    @Override
    public @Nullable Data patternBook() {
        return book;
    }

    @Override
    public void patternBook(@Nullable Data book) {
        this.book = book;
        site.changed();
    }

    @Override
    public @Nullable Data requests() {
        return requests;
    }

    @Override
    public void requests(@Nullable Data requests) {
        this.requests = requests;
        site.changed();
    }

    @Override
    public void changed() {
        site.changed();
    }

    // ── its ports ──

    @Override
    public void started() {
        node = site.host(NODE, this);
    }

    @Override
    public void stopped() {
        ports.clear();
    }

    @Override
    public int every() {
        return 20;
    }

    /** A link to each port of the formed hub, and to no other. */
    @Override
    public void tick() {
        if (node == null)
            return;
        List<NetworkNode> now = new ArrayList<>();
        if (isFormed())
            for (Pos pos : HubStructure.ports(site.world(), site.pos()))
                if (site.world().machine(pos) instanceof HubPort port && port.node() != null)
                    now.add(port.node());
        for (NetworkNode old : ports)
            if (!now.contains(old))
                node.unlink(old);
        ports.clear();
        for (NetworkNode port : now)
            if (node.isLinked(port) || node.link(port))
                ports.add(port);
    }

    // ── saving ──

    @Override
    public void load(Data saved) {
        units.load(saved.getData("units"));
        patterns.load(saved.getList("patterns"));
        book = saved.contains("book") ? saved.getData("book") : null;
        requests = saved.contains("requests") ? saved.getData("requests") : null;
        parked = saved.contains("jobs") ? saved.getData("jobs") : null;
    }

    @Override
    public void save(Data out) {
        Data in = new Data();
        units.save(in);
        out.put("units", in).put("patterns", patterns.save());
        if (book != null)
            out.put("book", book);
        if (requests != null)
            out.put("requests", requests);
        Data jobs = node == null ? null : node.jobs();
        if (jobs == null)
            jobs = parked;
        if (jobs != null)
            out.put("jobs", jobs);
    }

    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        if (node != null)
            node.giveBack(drops);
        for (int i = 0; i < units.size(); i++)
            if (units.key(i) != null)
                drops.accept(units.key(i), (long) units.count(i));
        for (Key pattern : patterns.all())
            drops.accept(pattern, 1L);
    }

    // ── the player ──

    @Override
    public boolean used(Player player, Face face) {
        if (com.lumina.ae2_gvt.building.Projection.asked(player, site.world(), site.pos()))
            return true;
        player.open(HubPanel.SCREEN, site);
        return true;
    }

    /** What it lacks to work, or {@link #RUNNING}: the end of a lang key. */
    String state() {
        return !isFormed() ? "not_formed" : ports.isEmpty() ? "no_port" : !hasChannel() ? "no_channel" : !hasUnits() ? "no_units"
                : node == null || !node.isActive() ? "no_power" : RUNNING;
    }

    UnitSlots unitSlots() {
        return units;
    }

    HubPatterns patternSlots() {
        return patterns;
    }

    /**
     * Brings the network's patterns for molecular assemblers here. Those for machines stay: they belong to the machine their provider faces.
     * One that is hidden from the pattern terminal is left alone, which is how a player keeps it out of this.
     *
     * @return how many; a full hub leaves the rest where they are
     */
    public int takeAssemblerPatterns() {
        int taken = 0;
        for (ItemSlots shelf : node == null ? List.<ItemSlots>of() : node.shelves())
            for (int slot = 0; slot < shelf.size(); slot++) {
                Key pattern = shelf.key(slot);
                if (pattern == null || !Hub.items.isForAssembler(pattern, site.world()))
                    continue;
                if (patterns.hopper.insert(pattern, 1, true) == 0)
                    return taken;
                if (shelf.extract(slot, 1, false) == 1) {
                    patterns.hopper.insert(pattern, 1, false);
                    taken++;
                }
            }
        return taken;
    }

    @Override
    public ItemSlots slots(@Nullable Face side) {
        return patterns.hopper;
    }
}
