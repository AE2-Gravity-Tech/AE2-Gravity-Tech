package com.lumina.ae2_gvt.quantum;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Face;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkNode;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** A quantum controller that is a slave: each of its sides is the end of a dense cable from the master, and gives as many channels as a side of a controller. */
final class Relay implements Machine {
    private final Site site;
    private final List<NetworkNode> sides = new ArrayList<>();
    private Quantum.One master;

    Relay(Site site) {
        this.site = site;
    }

    @Override
    public void started() {
        for (Face face : Face.values())
            sides.add(site.node(NetworkNode.Spec.side(face)));
    }

    @Override
    public void stopped() {
        sides.clear();
        master = null;
    }

    /** False when it cannot be now. */
    boolean join(Quantum.One to) {
        if (master != null && !(master.pos.equals(to.pos) && master.world.name().equals(to.world.name())))
            leave();
        boolean all = !sides.isEmpty();
        for (NetworkNode side : sides)
            all &= side.linkTo(to.world, to.pos);
        master = to;
        boolean online = all && sides.get(0).isActive();
        site.working(online);
        return all;
    }

    void leave() {
        if (master != null)
            sides.forEach(NetworkNode::unlinkAll);
        master = null;
        site.working(false);
    }

    @Override
    public boolean used(Player player, Face face) {
        Quantum.used(player, site.world(), site.pos());
        return true;
    }

    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        drops.accept(Hub.items.named(GravityTech.ID + ":" + Quantum.ID), 1L);
    }
}
