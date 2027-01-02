package com.lumina.check;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Future;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.screen.Beside;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.network.NetworkEngine;
import com.lumina.twinstar.network.Planned;

/** Development only: two orders, one that is done at once and one that waits for what is missing; and the mouse on AE2's screens. In Java 8. */
final class ShownBeside {
    /** What is held in turn: the first is put into the air. */
    static final String PUT = "ae2_gvt:large_gravity_factory", TALL = "ae2_gvt:fusion_controller", PART = "ae2_gvt:pattern_assembly";
    private static Future<Planned> small, large;

    private ShownBeside() {
    }

    static void plan(NetworkEngine engine) {
        small = engine.plan(Hub.items.named("minecraft:stick"), Amount.of(1), false);
        large = engine.plan(Hub.items.named("minecraft:stick"), Amount.of(9999), false);
    }

    static void start(NetworkEngine engine, UUID player) {
        try {
            System.out.println("look: started " + engine.start(small.get(), player).refusal() + " " + engine.startForced(large.get(), player).refusal());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static void cancel(NetworkEngine engine) {
        List<NetworkJob> jobs = new ArrayList<>(engine.jobs());
        for (NetworkJob job : jobs)
            job.cancel();
    }

    /** The place of the first thing in AE2's list; null when the screen has none under the mouse anywhere. */
    static int[] first(Beside.Over over) {
        for (int y = over.top(); y < over.height(); y += 4)
            for (int x = over.left(); x < over.left() + over.wide(); x += 4)
                if (over.under(x, y) != null)
                    return new int[]{x, y};
        return null;
    }

    static void twice(Beside.Over over, int x, int y) {
        for (int i = 0; i < 2; i++)
            Beside.Line.all.pressed(over, x, y, 0);
    }

    static void button(Beside.Over over) {
        System.out.println("look: button at " + over.free() + " " + Beside.Line.all.pressed(over, over.free().left() + 3, over.free().top() + 3, 0));
    }
}
