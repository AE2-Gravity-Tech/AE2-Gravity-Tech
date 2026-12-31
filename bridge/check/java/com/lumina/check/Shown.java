package com.lumina.check;

import com.lumina.ae2_gvt.access.MachineAccess;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.hub.TwinStarHub;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.twinstar.network.NetworkEngine;
import com.lumina.twinstar.network.StockRequests;

/** What the pictures of the stock requests and of the interface with a card show: one request of each sort. */
final class Shown {
    private Shown() {
    }

    static void prepare(World world, Key planks, Key ingot, Key glass) {
        Key diamond = Hub.items.named("minecraft:diamond"), coal = Hub.items.named("minecraft:coal");
        NetworkEngine engine = (NetworkEngine) ((TwinStarHub) world.machine(Pos.of(400, 10, 400))).node().service();
        StockRequests requests = engine.requests();
        requests.set(coal, 1, 0, true);
        requests.set(ingot, 1000, 6, true);
        requests.set(diamond, 64, 0, true);
        requests.set(glass, 2_500_000, 1000, false);
        MachineAccess access = (MachineAccess) world.machine(Pos.of(401, 11, 400), Face.NORTH);
        access.machines().get(0).stock(1, diamond, 3);
        access.machines().get(0).stock(2, ingot, 2000);
        if (access.card().count(0) == 0)
            access.card().insert(0, Hub.items.craftingCard(), 1, false);
    }
}
