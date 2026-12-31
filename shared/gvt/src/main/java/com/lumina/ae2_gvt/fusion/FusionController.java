package com.lumina.ae2_gvt.fusion;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.factory.Amounts;
import java.util.ArrayList;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.assembly.Assemblies;
import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.assembly.AssemblyRecipe;
import com.lumina.ae2_gvt.assembly.Order;
import com.lumina.ae2_gvt.assembly.StockAssembly;
import com.lumina.ae2_gvt.factory.Factory;
import com.lumina.ae2_gvt.factory.OnlySlots;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.storage.Fe;
import com.lumina.ae2_gvt.hub.HubPort;
import com.lumina.ae2_gvt.hub.HubStructure;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.screen.ScreenSpec;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The fusion generator's controller. Energy that is burnt heats the star, which settles where it loses as much; the player sets the temperature, and that is the most
 * burnt in a tick. A {@link Reaction} runs from its temperature on, and while it does more energy comes back than is burnt.
 * <p>
 * It keeps no materials: it does the orders in the tower's pattern assemblies one after the other, then what its stock assemblies are marked with. Cables reach it by hub
 * ports; in a tower without one it joins the network of one of its assemblies.
 */
public final class FusionController implements Machine {
    public static final ScreenSpec SCREEN = FusionPanel.SCREEN;
    static final int CARDS = 4;
    /** Far past what any reaction needs, and still a number that screens can send. */
    static final int HOTTEST = 2_000_000_000;
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(false, false, false);
    private static final int LOOK_EVERY = 20, SHOW_EVERY = 5;
    /** Energy from and for the energy ports: a second of it, and never less than this. */
    private static final long LEAST_HELD = 1_000_000;
    private static final int HELD_TICKS = 20;
    /** So many looks an assembly may be off the network before another one is joined instead: joining alone has it start anew. */
    private static final int PATIENCE = 10;
    private static final long MOST_RUNS = Long.MAX_VALUE >>> 24;

    enum State {
        UNFORMED, UNCONNECTED, IDLE,
        /** what was made has no room in the network */
        FULL,
        HEATING,
        /** it is set to less than the reaction needs */
        TOO_COLD,
        RUNNING
    }

    private final Site site;
    final OnlySlots cards;
    private @Nullable NetworkNode node;
    private double temperature = Plasma.ambient();
    /** The most burnt in a tick. */
    private long cap;
    /** Of the energy ports: brought in, and to be drawn. */
    private long brought, toDraw;
    /** In this tick. */
    private long burning, giving;
    /** Just loaded, there is no energy for a few seconds, until the network is up; it does not cool in that time. */
    private int justLoaded = 200;
    private boolean formed;
    private final Map<Pos, NetworkNode> links = new LinkedHashMap<>();
    private int silent;
    private List<Pos> assemblies = List.of();
    private boolean hasEnergyPort;

    private @Nullable Order work;
    private @Nullable Reaction reaction;
    private int progress;
    private long runs = 1;
    /** Only for tests. */
    private boolean free;

    private FusionController(Site site) {
        this.site = site;
        Key card = Hub.items.speedCard();
        cards = new OnlySlots(CARDS, 1, card::equals, site::changed);
    }

    public static void register(Registrar registrar) {
        registrar.block(metal("gravity_constrainer").turned(BlockSpec.Turn.FACING).seeThrough());
        registrar.block(metal("energy_port").standingIn("energy_port_overlay").withMachine(EnergyPort::new));
        registrar.block(metal("fusion_controller").turned(BlockSpec.Turn.FRONT).withLight(15).seeThrough().withFormedLook().withEffect(FusionEffect.SPEC).withMachine(FusionController::new));
        registrar.screen(SCREEN);
        registrar.page(FusionPanel.TARGET);
        registrar.command("gvt fusion build", Tower.BUILD);
        registrar.command("gvt fusion free", Tower.FREE);
        registrar.command("gvt fusion info", Tower.INFO);
    }

    private static BlockSpec metal(String id) {
        return BlockSpec.of(id, GravityTech.ID, BlockSpec.Material.METAL, 2.2f, 11);
    }

    /** Once the game's structures are there. */
    public static void start() {
        Tower.register();
    }

    Site site() {
        return site;
    }

    // ── its network ──

    @Override
    public void started() {
        node = site.node(NODE);
    }

    @Override
    public void stopped() {
        node = null;
        links.clear();
    }

    /** By a port or an assembly that has a channel: AE2 lets the network through one without. */
    private @Nullable Network network() {
        return node != null && node.isActive() && links.values().stream().anyMatch(NetworkNode::hasChannel) && node.service() instanceof NetworkEngine engine ? engine.network() : null;
    }

    private void look() {
        formed = Tower.isFormed(site.world(), site.pos());
        assemblies = Tower.members(site.world(), site.pos(), Assemblies.PATTERN, Assemblies.STOCK);
        hasEnergyPort = !Tower.members(site.world(), site.pos(), Tower.ENERGY_PORT).isEmpty();
        Map<Pos, NetworkNode> wanted = new LinkedHashMap<>();
        for (Pos pos : Tower.members(site.world(), site.pos(), HubStructure.PORT))
            if (site.world().machine(pos) instanceof HubPort port && port.node() != null)
                wanted.put(pos, port.node());
        if (wanted.isEmpty())
            assemblyAsPort(wanted);
        links.entrySet().removeIf(link -> {
            boolean stays = link.getValue() == wanted.get(link.getKey()) && node.isLinked(link.getValue());
            if (!stays)
                node.unlink(link.getValue());
            return !stays;
        });
        wanted.forEach((pos, other) -> {
            if (!links.containsKey(pos) && node.mayLink(other) && node.link(other))
                links.put(pos, other);
        });
    }

    /** Only one: two may be on different networks, which would be one then. */
    private void assemblyAsPort(Map<Pos, NetworkNode> wanted) {
        Pos found = null;
        for (Pos pos : assemblies)
            if (assembly(pos) != null && assembly(pos).node() != null) {
                boolean linked = links.containsKey(pos), active = assembly(pos).network() != null;
                if (linked) {
                    silent = active ? 0 : silent + 1;
                    if (silent < PATIENCE) {
                        found = pos;
                        break;
                    }
                } else if (active && found == null) {
                    found = pos;
                }
            }
        if (found != null)
            wanted.put(found, assembly(found).node());
    }

    private @Nullable Assembly assembly(Pos pos) {
        return site.world().machine(pos) instanceof Assembly assembly ? assembly : null;
    }

    // ── a tick ──

    @Override
    public int every() {
        return 1;
    }

    @Override
    public void tick() {
        long now = site.world().getGameTime();
        if (node != null && Math.floorMod(now + site.pos().packed(), LOOK_EVERY) == 0)
            look();
        Network network = formed ? network() : null;
        burning = formed ? burn(network) : 0;
        giving = 0;
        if (formed)
            react(now);
        else
            stop();
        if (giving > 0)
            giveBack(network);
        double goal = Plasma.settles(burning);
        if (justLoaded > 0)
            justLoaded--;
        if (justLoaded == 0 || goal >= temperature)
            temperature = Plasma.next(temperature, goal);
        if (now % SHOW_EVERY == 0)
            site.shows((int) temperature);
        if (burning > 0 || temperature > Plasma.ambient())
            site.changed();
    }

    /** What cables brought, then the FE the network stores, then its own energy; no more than half of that in a tick, or it would go dark. */
    private long burn(@Nullable Network network) {
        if (free)
            return cap;
        long burnt = Math.min(cap, brought);
        brought -= burnt;
        burnt += Fe.take(network, cap - burnt);
        if (burnt < cap && network != null) {
            double wanted = (cap - burnt) / Factory.FE_PER_AE, there = network.power().extract(Double.MAX_VALUE / 4, true) / 2;
            burnt = Math.min(cap, burnt + (long) (network.power().extract(Math.min(wanted, there), false) * Factory.FE_PER_AE));
        }
        return burnt;
    }

    private void stop() {
        work = null;
        reaction = null;
        progress = 0;
    }

    private @Nullable Reaction reaction(Order order) {
        return Reaction.ALL.find(order.id);
    }

    private boolean isHot(AssemblyRecipe recipe) {
        return recipe instanceof Reaction r && temperature >= r.temperature();
    }

    /** The one half done goes on; else the first that can be done, those ordered first. With none, {@link #reaction} is what to heat up for. */
    private void choose(long now) {
        if (progress > 0 && work != null && work.ready() > 0 && reaction(work) == reaction && work.claim(this, now))
            return;
        stop();
        for (boolean stock : new boolean[]{false, true})
            for (Pos pos : assemblies) {
                Assembly assembly = assembly(pos);
                if (assembly == null || assembly.network() == null || assembly instanceof StockAssembly != stock)
                    continue;
                if (assembly instanceof StockAssembly from) {
                    work = from.next(Reaction.ALL, this::isHot, MOST_RUNS, this);
                    if (work != null) {
                        reaction = reaction(work);
                        return;
                    }
                    if (reaction == null && from.waiting(Reaction.ALL, r -> !isHot(r)) instanceof Reaction cold)
                        reaction = cold;
                    continue;
                }
                for (Order order : assembly.orders()) {
                    Reaction r = order.ready() <= 0 ? null : reaction(order);
                    if (r == null)
                        continue;
                    if (isHot(r) && order.claim(this, now)) {
                        work = order;
                        reaction = r;
                        return;
                    }
                    if (reaction == null && !isHot(r))
                        reaction = r;
                }
            }
    }

    private void react(long now) {
        choose(now);
        if (work == null || reaction == null)
            return;
        if (progress == 0)
            runs = Math.min(MOST_RUNS, work.ready());
        if (!isHot(reaction))
            return;
        giving = Plasma.given(burning, runs, reaction);
        // a step a tick, one more for each card
        if (progress < reaction.time() - 1) {
            progress = Math.min(reaction.time() - 1, progress + 1 + cards.total());
            return;
        }
        // its materials are in the assembly, and what it makes goes back there
        work.done(Math.min(runs, work.ready()), reaction.outputs());
        progress = 0;
    }

    /** The network's own energy first, as far as it has room; then what cables may draw; the rest is stored. */
    private void giveBack(@Nullable Network network) {
        long left = giving;
        if (network != null)
            left -= Math.min(left, (long) (network.power().insert(Math.min(left / Factory.FE_PER_AE, network.power().room())) * Factory.FE_PER_AE));
        if (hasEnergyPort && left > 0) {
            long drawn = Math.min(left, Math.max(0, holdsToGive() - toDraw));
            toDraw += drawn;
            left -= drawn;
        }
        Fe.store(network, left);
    }

    // ── the energy ports ──

    private static long second(long each) {
        return Math.min(Settings.FUSION_OUTPUT_BUFFER.whole(), Math.max(LEAST_HELD, each > Long.MAX_VALUE / HELD_TICKS ? Long.MAX_VALUE : each * HELD_TICKS));
    }

    long takeIn(long amount, boolean simulate) {
        long in = Math.max(0, Math.min(amount, second(cap) - brought));
        if (in > 0 && !simulate) {
            brought += in;
            site.changed();
        }
        return in;
    }

    long giveOut(long amount, boolean simulate) {
        long out = Math.max(0, Math.min(amount, toDraw));
        if (out > 0 && !simulate) {
            toDraw -= out;
            site.changed();
        }
        return out;
    }

    long toGiveOut() {
        return toDraw;
    }

    long holdsToGive() {
        return second(giving);
    }

    // ── the player ──

    @Override
    public List<Text> about() {
        if (!formed)
            return List.of();
        List<Text> out = new ArrayList<>(List.of(Text.of("ae2_gvt.tooltip.fusion.temperature", Amounts.exact(Math.round(temperature)))));
        out.addAll(aboutEnergy());
        if (giving > 0 && reaction != null)
            reaction.outputs().forEach(each -> out.add(Text.of("ae2_gvt.tooltip.making", each.key(), Amounts.exact(each.amount()))));
        return out;
    }

    List<Text> aboutEnergy() {
        return List.of(Text.of("ae2_gvt.tooltip.fusion.in", Amounts.brief(burning), Amounts.brief(brought)), Text.of("ae2_gvt.tooltip.fusion.out", Amounts.brief(giving), Amounts.brief(toDraw)));
    }

    double temperature() {
        return temperature;
    }

    double target() {
        return Plasma.settles(cap);
    }

    void target(int kelvin) {
        cap = Plasma.burntFor(Math.max(0, Math.min(HOTTEST, kelvin)));
        site.changed();
    }

    long burning() {
        return burning;
    }

    long giving() {
        return giving;
    }

    /** Kelvin; 0 with no reaction. */
    int needed() {
        return reaction == null ? 0 : reaction.temperature();
    }

    State state() {
        if (!formed)
            return State.UNFORMED;
        if (reaction != null)
            return isHot(reaction) ? State.RUNNING : target() >= reaction.temperature() ? State.HEATING : State.TOO_COLD;
        boolean connected = false;
        for (Pos pos : assemblies) {
            Assembly assembly = assembly(pos);
            if (assembly == null || assembly.network() == null)
                continue;
            connected = true;
            for (Order order : assembly.orders())
                if (order.isStuck() && reaction(order) != null)
                    return State.FULL;
        }
        return connected ? State.IDLE : State.UNCONNECTED;
    }

    boolean toggleFree() {
        return free = !free;
    }

    Text describe() {
        String says = "message.ae2_gvt.fusion.";
        Text doing = reaction == null ? Text.of(says + "no_reaction") : isHot(reaction) ? Text.of(says + "reaction", reaction.id(), progress, reaction.time())
                : Text.of(says + "reaction_cold", reaction.id(), progress, reaction.time(), reaction.temperature());
        return Text.of(says + "info", Text.of(says + (formed ? "formed" : "not_formed")), Text.of(says + (network() != null ? "online" : "offline")), (long) temperature, cap, burning, giving, doing);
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
        return new Data().putLong("cap", cap).putInt("cards", cards.total());
    }

    @Override
    public void settings(Data copied, Player player) {
        cap = Math.max(0, Math.min(Plasma.burntFor(HOTTEST), copied.getLong("cap")));
        cards.setTotal(Hub.items.speedCard(), copied.getInt("cards"), player);
        site.changed();
    }

    // ── saving ──

    @Override
    public void load(Data saved) {
        temperature = saved.contains("temperature") ? Math.max(Plasma.ambient(), saved.getDouble("temperature")) : Plasma.ambient();
        cap = Math.max(0, saved.getLong("cap"));
        brought = Math.max(0, saved.getLong("brought"));
        toDraw = Math.max(0, saved.getLong("toDraw"));
        cards.insert(Hub.items.speedCard(), saved.getInt("cards"), false);
    }

    /** A reaction half done starts again: its order, materials and all, is kept by the assembly. */
    @Override
    public void save(Data out) {
        out.putDouble("temperature", temperature).putLong("cap", cap).putLong("brought", brought).putLong("toDraw", toDraw).putInt("cards", cards.total());
    }

    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        if (cards.total() > 0)
            drops.accept(Hub.items.speedCard(), (long) cards.total());
    }
}
