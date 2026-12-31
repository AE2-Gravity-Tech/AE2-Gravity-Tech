package com.lumina.check;

import com.lumina.ae2_gvt.hole.Ripples;
import com.lumina.ae2_gvt.rift.Rift;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

/** What the pictures of the holes and the tear show: before a player who stands at 60, 104, 80 and looks south, and a wall with a pattern behind. */
final class ShownHoles {
    static final Pos BLACK = Pos.of(63, 105, 86), WHITE = Pos.of(57, 105, 86), TEAR = Pos.of(60, 106, 90);

    private ShownHoles() {
    }

    private static void put(World world, Pos pos, String id) {
        Multiblocks.game().place(world, pos, new Block(id, null, Half.WHOLE));
    }

    static void holes(World world) {
        for (int x = -16; x <= 16; x++) {
            for (int z = -4; z <= 18; z++) {
                put(world, Pos.of(60 + x, 102, 80 + z), Math.floorMod(x / 2 + z / 2, 2) == 0 ? "ae2_gvt:gravity_block" : "minecraft:stone");
                for (int y = 103; y < 116; y++)
                    put(world, Pos.of(60 + x, y, 80 + z), "minecraft:air");
            }
            for (int y = 103; y < 116; y++)
                put(world, Pos.of(60 + x, y, 98), x % 4 == 0 || y % 4 == 0 ? "ae2_gvt:antigravity_block" : "minecraft:stone");
        }
        put(world, BLACK, "ae2_gvt:black_hole");
        put(world, WHITE, "ae2_gvt:white_hole");
        put(world, Pos.of(61, 103, 84), "minecraft:stone");     // one in front
    }

    static void bang(World world, int reach) {
        Ripples.burst(world, Pos.of(60, 105, 95), reach);
    }

    static void tear(World world) {
        Multiblocks.game().erase(world, BLACK);
        Multiblocks.game().erase(world, WHITE);
        Rift.open(world, TEAR);
    }
}
