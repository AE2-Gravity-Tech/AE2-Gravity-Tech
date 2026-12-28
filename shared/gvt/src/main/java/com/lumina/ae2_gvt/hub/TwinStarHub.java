package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.Face;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.ItemSlots;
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
    private static final String SAYS = "message.ae2_gvt.twin_star_hub.", STATE = "gui.ae2_gvt.twin_star_hub.state.";
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(false, false, false);

    private final Site site;
    private final UnitSlots units;
    private final HubPatterns patterns;
    private @Nullable HostNode node;
    private final List<NetworkNode> ports = new ArrayList<>();
    /** The jobs while it is in no network. */
    private @Nullable Data parked;
    /** Until there is the structure: it counts as formed, with the ports that touch the controller. */
    private boolean testFormed;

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

    // ── what it brings to the network ──

    @Override
    public List<Key> patterns() {
        return patterns.all();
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

    private boolean isFormed() {
        return testFormed;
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
            for (Face face : Face.values())
                if (site.world().machine(site.pos().relative(face, 1)) instanceof HubPort port && port.node() != null)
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
        testFormed = saved.getBoolean("testFormed");
        parked = saved.contains("jobs") ? saved.getData("jobs") : null;
    }

    @Override
    public void save(Data out) {
        Data in = new Data();
        units.save(in);
        out.put("units", in).put("patterns", patterns.save()).putBoolean("testFormed", testFormed);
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

    /** What is in it and what it lacks, as a line in the chat until there is a screen. Sneaking turns the test switch. */
    @Override
    public boolean used(Player player, Face face) {
        if (player.isSneaking()) {
            testFormed = !testFormed;
            site.changed();
            tick();
            player.tell(Text.of(SAYS + (testFormed ? "test_on" : "test_off")));
        } else
            player.tell(Text.of(SAYS + "holds", unit(UnitSlots.BLACK), unit(UnitSlots.WHITE), patterns.all().size(), Text.of(STATE + state())));
        return true;
    }

    private String state() {
        return !isFormed() ? "not_formed" : ports.isEmpty() ? "no_port" : !hasChannel() ? "no_channel" : !hasUnits() ? "no_units"
                : node == null || !node.isActive() ? "no_power" : "running";
    }

    private Text unit(int slot) {
        Key key = units.key(slot);
        return key == null ? Text.of(SAYS + "no_unit") : Text.of(SAYS + "unit", key, units.count(slot));
    }

    @Override
    public ItemSlots slots(@Nullable Face side) {
        return patterns.hopper;
    }
}
