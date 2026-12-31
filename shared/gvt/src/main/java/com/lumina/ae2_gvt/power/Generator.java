package com.lumina.ae2_gvt.power;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.factory.Amounts;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.factory.Factory;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.factory.OnlySlots;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.material.Materials;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.ScreenSpec;
import com.lumina.lmb.world.Multiblocks;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;

/** Puts energy into the ME network it is cabled to, one without any too; what the network has no room for is lost. */
public final class Generator implements Machine {
    public enum Kind {
        /** Burns a crystal dust every two seconds: from its slot, or else from the network. */
        CRYSTAL("crystal_generator", Settings.CRYSTAL_OUTPUT),
        /** Burns a graviton of the network every second. */
        GRAVITON("graviton_generator", Settings.GRAVITON_OUTPUT),
        /** Burns nothing, but has to touch a white hole. */
        ACCRETION("accretion_generator", Settings.ACCRETION_OUTPUT);

        final String id;
        /** FE a tick */
        private final com.lumina.corelib.settings.Setting output;

        Kind(String id, com.lumina.corelib.settings.Setting output) {
            this.id = id;
            this.output = output;
        }

        long output() {
            return output.whole();
        }
    }

    /** What the graviton generator takes. */
    enum Take {
        ANY, GRAVITON, ANTIGRAVITON;

        private static Take of(int number) {
            return values()[Math.floorMod(number, values().length)];
        }
    }

    public static final ScreenSpec CRYSTAL_SCREEN = GeneratorPanel.CRYSTAL, PLAIN_SCREEN = GeneratorPanel.PLAIN;
    static final int TICKS = 20;
    private static final int FUEL = 64;
    private static final List<String> DUSTS = List.of("gravity_dust", "antigravity_dust", "paradox_dust");
    private static final String BEST_DUST = "paradox_dust", WHITE_HOLE = GravityTech.ID + ":white_hole";
    /** Without a channel, as AE2's own cells and acceptors. */
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(true, false, false);

    private final Site site;
    final Kind kind;
    final OnlySlots fuel;
    private final ItemSlots door;
    private @Nullable NetworkNode node;
    private Take take = Take.ANY;
    /** ticks what burns now still lasts, and FE a tick of it */
    private int burn;
    private long power;
    // for the screen
    private long made;
    private int holes;

    private Generator(Site site, Kind kind) {
        this.site = site;
        this.kind = kind;
        fuel = new OnlySlots(1, FUEL, key -> dust(key) > 0, site::changed);
        door = new InsertOnly(fuel);
    }

    public static void register(Registrar registrar) {
        for (Kind kind : Kind.values()) {
            BlockSpec spec = BlockSpec.of(kind.id, GravityTech.ID, BlockSpec.Material.METAL, 2.2f, 11).turned(BlockSpec.Turn.FRONT).withMachine(site -> new Generator(site, kind));
            registrar.block(kind == Kind.CRYSTAL ? spec : spec.seeThrough());
        }
        registrar.screen(CRYSTAL_SCREEN);
        registrar.screen(PLAIN_SCREEN);
    }

    /** FE a tick while it burns; 0 for what does not. */
    private static long dust(Key key) {
        for (String dust : DUSTS)
            if (key.equals(Hub.items.named(Materials.full(dust))))
                return dust.equals(BEST_DUST) ? (long) (Settings.PARADOX_DUST_MULTIPLIER.real() * Kind.CRYSTAL.output()) : Kind.CRYSTAL.output();
        return 0;
    }

    @Override
    public void started() {
        node = site.node(NODE);
    }

    @Override
    public void stopped() {
        node = null;
    }

    /** One without energy too: that is what it is for. */
    private @Nullable Network network() {
        return node != null && node.service() instanceof NetworkEngine engine ? engine.network() : null;
    }

    // ── at work ──

    @Override
    public int every() {
        return 1;
    }

    @Override
    public void tick() {
        made = 0;
        Network network = network();
        if (network == null)
            return;
        if (kind == Kind.ACCRETION) {
            made = (long) (kind.output() * share());
        } else {
            if (burn <= 0)
                light(network);
            if (burn > 0) {
                burn--;
                made = power;
                site.changed();
            }
        }
        if (made > 0)
            network.power().insert(made / Factory.FE_PER_AE);
    }

    private void light(Network network) {
        Key own = fuel.key(0);
        if (own != null) {
            burn(Settings.DUST_BURN_TICKS.number(), dust(own));
            fuel.extract(0, 1, false);
        } else if (node.isActive() && kind == Kind.CRYSTAL) {
            for (String dust : DUSTS) {
                Key key = Hub.items.named(Materials.full(dust));
                if (network.storage().extract(key, 1, false) > 0) {
                    burn(Settings.DUST_BURN_TICKS.number(), dust(key));
                    return;
                }
            }
        } else if (node.isActive()) {
            if (take != Take.ANTIGRAVITON && network.storage().extract(Gravitons.graviton(), 1, false) > 0
                    || take != Take.GRAVITON && network.storage().extract(Gravitons.antigraviton(), 1, false) > 0)
                burn(Settings.GRAVITON_TICKS.number(), kind.output());
        }
    }

    private void burn(int ticks, long power) {
        burn = ticks;
        this.power = power;
    }

    /** 0 with no white hole beside it; 1, or less when its hole has more generators than it feeds. */
    private double share() {
        double best = 0;
        holes = 0;
        for (Face face : Face.values()) {
            Pos hole = site.pos().relative(face, 1);
            if (!is(hole, WHITE_HOLE))
                continue;
            holes++;
            int fed = 0;
            for (Face round : Face.values())
                if (is(hole.relative(round, 1), GravityTech.ID + ":" + kind.id))
                    fed++;
            best = Math.max(best, Math.min(1, (double) Settings.ACCRETION_PER_HOLE.number() / fed));
        }
        return best;
    }

    private boolean is(Pos pos, String id) {
        Block there = Multiblocks.game().at(site.world(), pos);
        return there != null && there.id().equals(id);
    }

    // ── the player ──

    /** AE a tick, as AE2's own screens have it. */
    @Override
    public java.util.List<com.lumina.bridge.content.Text> about() {
        return java.util.List.of(made > 0 ? com.lumina.bridge.content.Text.of("ae2_gvt.tooltip.generator.output", Amounts.exact((long) (made / Factory.FE_PER_AE))) : com.lumina.bridge.content.Text.of("ae2_gvt.tooltip.generator.idle"));
    }

    long output() {
        return (long) (made / Factory.FE_PER_AE);
    }

    int burnTicks() {
        return burn;
    }

    int holes() {
        return holes;
    }

    int take() {
        return take.ordinal();
    }

    void take(int number) {
        take = Take.of(number);
        site.changed();
    }

    /** Dust in the hand goes in: a network without energy cannot hand any out. */
    @Override
    public boolean used(Player player, Face face) {
        Key held = kind == Kind.CRYSTAL ? player.inHand() : null;
        int room = held == null ? 0 : fuel.insert(held, FUEL, true);
        if (room > 0)
            fuel.insert(held, player.fetch(held, room), false);
        else if (held == null || dust(held) == 0)
            player.open(kind == Kind.CRYSTAL ? CRYSTAL_SCREEN : PLAIN_SCREEN, site);
        return true;
    }

    @Override
    public @Nullable ItemSlots slots(@Nullable Face side) {
        return kind == Kind.CRYSTAL ? door : null;
    }

    @Override
    public @Nullable Data settings() {
        return kind == Kind.GRAVITON ? new Data().putInt("take", take.ordinal()) : null;
    }

    @Override
    public void settings(Data copied, Player player) {
        take(copied.getInt("take"));
    }

    // ── saving ──

    @Override
    public void load(Data saved) {
        Key key = saved.contains("fuel") ? Hub.items.read(saved.getData("fuel")) : null;
        if (key != null)
            fuel.insert(key, saved.getInt("count"), false);
        burn = saved.getInt("burn");
        power = saved.getLong("power");
        take = Take.of(saved.getInt("take"));
    }

    @Override
    public void save(Data out) {
        if (fuel.key(0) != null)
            out.put("fuel", Hub.items.write(fuel.key(0))).putInt("count", fuel.count(0));
        out.putInt("burn", burn).putLong("power", power).putInt("take", take.ordinal());
    }

    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        if (fuel.key(0) != null)
            drops.accept(fuel.key(0), (long) fuel.count(0));
    }
}
