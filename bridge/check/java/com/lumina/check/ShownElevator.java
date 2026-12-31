package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.World;

/** For pictures: the space elevator of the world the checks made, at work. */
final class ShownElevator {
    private ShownElevator() {
    }

    static void start(World world, OrderCheck.Stage stage) {
        Contents storage = ((Assembly) world.machine(ElevatorCheck.STOCK)).network().storage();
        storage.insert(Hub.items.named("ae2_gvt:paradox_mining_probe"), 3000, false);
        storage.insert(stage.item("stone"), 9000, false);
    }
}
