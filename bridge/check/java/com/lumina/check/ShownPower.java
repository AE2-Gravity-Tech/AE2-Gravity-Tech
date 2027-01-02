package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Face;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

import java.util.Collections;

/** For pictures: the generators and the fusion generator of the world the checks made. */
final class ShownPower {
    private static final String ID = "ae2_gvt:";

    private ShownPower() {
    }

    static void start(World world, OrderCheck.Stage stage) {
        world.storage().insert(PowerCheck.CRYSTAL, Collections.singletonList(Face.UP), Hub.items.named(ID + "paradox_dust"), 40);
        Multiblocks.game().place(world, PowerCheck.ACCRETION.relative(Face.UP, 1), new Block(ID + "white_hole", null, Half.WHOLE));
        Face[] ways = {Face.UP, Face.DOWN, Face.NORTH, Face.SOUTH, Face.WEST, Face.EAST};
        for (int i = 0; i < ways.length; i++)
            Multiblocks.game().place(world, PowerCheck.CRYSTAL.offset(i - 1, 2, 0), new Block(ID + "gravity_constrainer", ways[i], Half.WHOLE));
        Assembly any = (Assembly) world.machine(FusionCheck.STOCK);
        for (String dust : new String[]{"gravity_dust", "antigravity_dust", "paradox_dust"})
            any.network().storage().insert(Hub.items.named(ID + dust), 30_000, false);
        // not the way an unturned one looks: what is drawn must not depend on it
        Multiblocks.game().place(world, FusionCheck.CONTROLLER, new Block(ID + "fusion_controller", Face.EAST, Half.WHOLE));
    }

    /** How hot it is set. */
    static void heat(World world, int kelvin) {
        Data set = world.machine(FusionCheck.CONTROLLER).settings();
        world.machine(FusionCheck.CONTROLLER).settings(set.putLong("cap", (kelvin - 1500) * 2000L), null);
    }
}
