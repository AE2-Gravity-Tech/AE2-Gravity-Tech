package com.lumina.check;

import java.util.ArrayList;
import java.util.List;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

/** What the pictures of the materials show: on the ground before a player who stands at 60, 105, 52 and looks south. */
final class ShownMaterials {
    private static final String[] CRYSTALS = {"gravity", "antigravity", "paradox"};

    private ShownMaterials() {
    }

    private static void put(World world, int x, int y, int z, String id, Face front, Half half) {
        Multiblocks.game().place(world, Pos.of(60 + x, 101 + y, 60 + z), new Block(id.contains(":") ? id : "ae2_gvt:" + id, front, half));
    }

    private static void put(World world, int x, int y, int z, String id) {
        put(world, x, y, z, id, null, Half.WHOLE);
    }

    static void build(World world) {
        for (int x = -10; x <= 10; x++)
            for (int z = -5; z <= 5; z++) {
                put(world, x, -1, z, "minecraft:stone");
                for (int y = 0; y < 6; y++)
                    put(world, x, y, z, "minecraft:air");
            }
        for (int c = 0; c < 3; c++) {
            int left = 7 - c * 7;       // she looks south: west is on the right
            for (int i = 0; i < 3; i++)
                for (int y = 0; y < 3; y++) {
                    put(world, left - i, y, 4, CRYSTALS[c] + "_machine_casing");
                    put(world, left - i, y, 3, y < 2 && i < 2 ? CRYSTALS[c] + "_window" : "minecraft:air");
                }
            put(world, left, 0, 1, CRYSTALS[c] + "_frame");
            put(world, left - 1, 0, 1, CRYSTALS[c] + "_frame");
            put(world, left - 1, 1, 1, CRYSTALS[c] + "_frame");
            put(world, left - 3, 0, 1, CRYSTALS[c] + "_block");
            String[] ages = {"small_" + CRYSTALS[c] + "_bud", "medium_" + CRYSTALS[c] + "_bud", "large_" + CRYSTALS[c] + "_bud", CRYSTALS[c] + "_cluster"};
            for (int age = 0; age < 4; age++)
                put(world, left - age, 0, -1, ages[age], Face.UP, Half.WHOLE);
        }
        String[] tiers = {"almost_flawless", "flawed", "chipped", "damaged"};
        for (int i = 0; i < 4; i++) {
            put(world, 8 - i * 2, 0, -3, tiers[i] + "_budding_paradox");
            put(world, 8 - i * 2, 1, -3, "paradox_cluster", Face.UP, Half.WHOLE);
            put(world, 8 - i * 2, 0, -4, "large_paradox_bud", Face.NORTH, Half.WHOLE);
        }
        // a casing that goes over into slabs and stairs
        for (int i = 0; i < 3; i++) {
            put(world, -2 - i, 0, -3, "antigravity_machine_casing");
            put(world, -2 - i, 1, -3, "antigravity_machine_casing_slab", null, Half.LOWER);
            put(world, -6 - i, 0, -3, "antigravity_machine_casing_stairs", i == 0 ? Face.WEST : Face.SOUTH, Half.LOWER);
        }
        put(world, -6, 0, -4, "antigravity_machine_casing_stairs", Face.WEST, Half.LOWER);
        put(world, -2, 0, -5, "blank_unit");
        put(world, -3, 0, -5, "black_hole_core");
        put(world, -4, 0, -5, "white_hole_core");
    }

    static List<Key> items() {
        List<Key> out = new ArrayList<>();
        for (String crystal : CRYSTALS)
            for (String form : new String[]{"_crystal", "_dust", "_circuit", "_processor", "_alloy_dust", "_alloy_ingot", "_frame", "_window", "_machine_casing"})
                out.add(Hub.items.named("ae2_gvt:" + crystal + form));
        for (String id : new String[]{"paradox_crystal_seed", "anti_singularity", "chaos_matter", "paradox_alloy_plate", "paradox_quantum_entangled_singularity", "small_gravity_bud",
                "paradox_cluster", "antigravity_machine_casing_stairs", "antigravity_machine_casing_slab"})
            out.add(Hub.items.named("ae2_gvt:" + id));
        return out;
    }
}
