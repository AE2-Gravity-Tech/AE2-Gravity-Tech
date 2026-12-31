package com.lumina.ae2_gvt.graviton;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.World;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The graviton collector, a tower of five blocks. What a hole near it lets go goes into the ME network its lowest block is on; what has no room there is lost, as it is
 * without a collector that has power.
 */
public final class Collector implements Machine {
    static final String ID = GravityTech.ID + ":graviton_collector";
    /** Blocks along each axis. */
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(true, true, false);
    /** Those in loaded chunks, of all worlds. */
    private static final Set<Collector> ALL = Collections.newSetFromMap(new WeakHashMap<>());

    private final Site site;
    private @Nullable NetworkNode node;

    private Collector(Site site) {
        this.site = site;
    }

    public static void register(Registrar registrar) {
        registrar.block(BlockSpec.of("graviton_collector", GravityTech.ID, BlockSpec.Material.METAL, 4, 4).seeThrough().asTower(0, 0, 2, 2, 0).withMachine(Collector::new));
        registrar.scene(CollectorScene.SPEC);
    }

    @Override
    public void started() {
        node = site.node(NODE);
        ALL.add(this);
    }

    @Override
    public void stopped() {
        ALL.remove(this);
        node = null;
    }

    /** A hole lets them go: each collector near catches all of them, as a wave goes on when it has passed one. */
    public static void release(World world, Pos from, boolean white, long amount) {
        List<Collector> all = new ArrayList<>(ALL);
        for (Collector each : all) {
            Pos at = each.site.pos();
            if (each.site.world() == world && Math.abs(at.x() - from.x()) <= Settings.COLLECTOR_RANGE.number() && Math.abs(at.y() - from.y()) <= Settings.COLLECTOR_RANGE.number() && Math.abs(at.z() - from.z()) <= Settings.COLLECTOR_RANGE.number()
                    && each.node != null && each.node.isActive() && each.node.service() instanceof NetworkEngine engine && engine.network() != null)
                engine.network().storage().insert(white ? Gravitons.antigraviton() : Gravitons.graviton(), amount, false);
        }
    }
}
