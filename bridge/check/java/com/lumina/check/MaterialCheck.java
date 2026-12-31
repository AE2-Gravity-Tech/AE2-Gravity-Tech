package com.lumina.check;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

/** The materials in a running world: their recipes, what the blocks give, how crystals grow, stairs and slabs. All in one tick. */
final class MaterialCheck {
    static final Pos KEPT = Pos.of(36, 101, 12);
    private static final Pos AT = Pos.of(30, 101, 12), SLAB = Pos.of(38, 101, 12);
    private static final String ID = "ae2_gvt:";

    private final World world;
    private final OrderCheck.Stage stage;
    private final Structures blocks = Multiblocks.game();
    private int passed;

    private MaterialCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    static int run(World world, OrderCheck.Stage stage) {
        MaterialCheck check = new MaterialCheck(world, stage);
        check.recipes();
        check.crystals();
        check.shapes();
        return check.passed;
    }

    static int after(World world, OrderCheck.Stage stage) {
        MaterialCheck check = new MaterialCheck(world, stage);
        check.same(check.blocks.at(world, KEPT), new Block(ID + "gravity_cluster", Face.UP, Half.WHOLE), "the crystal is there after the restart");
        check.same(check.blocks.at(world, SLAB), new Block(ID + "antigravity_machine_casing_slab", null, Half.UPPER), "and the slab in its half");
        return check.passed;
    }

    private static Key ours(String id) {
        Key key = Hub.items.named(ID + id);
        if (key == null)
            throw new AssertionError("there is no " + id);
        return key;
    }

    private void put(Pos pos, String id, Face front, Half half) {
        same(blocks.place(world, pos, new Block(id, front, half)), true, "places " + id);
    }

    private static List<String> listed() {
        List<String> out = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(Hub.class.getResourceAsStream("/ae2_gvt/recipes.txt"), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; )
                out.add(line);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    private void recipes() {
        List<String> missing = listed();
        same(missing.size() > 30, true, "a list of recipes");
        missing.removeIf(stage::hasRecipe);
        same(missing, Collections.emptyList(), "recipes that are not in the game");
        Key iron = stage.item("iron_ingot"), dust = ours("gravity_dust"), crystal = ours("gravity_crystal"), casing = ours("antigravity_machine_casing");
        same(stage.crafted(crystal, crystal, null, crystal, crystal), new Stack(ours("gravity_block"), 1), "four crystals");
        same(stage.crafted(ours("gravity_block")), new Stack(crystal, 4), "and back");
        same(stage.crafted(iron, dust, iron, dust, null, dust, iron, dust, iron), new Stack(ours("machine_frame"), 8), "machine frames");
        same(stage.crafted(casing, null, null, casing, casing, null, casing, casing, casing), new Stack(ours("antigravity_machine_casing_stairs"), 4), "stairs");
        same(stage.crafted(casing, casing, casing), new Stack(ours("antigravity_machine_casing_slab"), 6), "slabs");
    }

    private Map<Key, Long> gives(String id, boolean silk) {
        put(AT, ID + id, Face.UP, Half.WHOLE);
        return stage.drops(AT, silk);
    }

    private static Map<Key, Long> one(String id) {
        return Collections.singletonMap(ours(id), 1L);
    }

    private void crystals() {
        put(AT.relative(Face.UP, -1), "minecraft:stone", null, Half.WHOLE);
        same(gives("small_gravity_bud", false), one("gravity_dust"), "a bud gives dust");
        same(gives("gravity_cluster", false), one("gravity_crystal"), "the grown one a crystal");
        same(gives("gravity_cluster", true), one("gravity_cluster"), "itself for silk touch");
        same(gives("almost_flawless_budding_paradox", true), one("flawed_budding_paradox"), "the best one cannot be carried away");
        same(gives("flawed_budding_paradox", true), one("flawed_budding_paradox"), "the next can");
        same(gives("damaged_budding_paradox", false), one("paradox_block"), "the last one leaves its block");
        same(gives("gravity_window", false), one("gravity_window"), "glass gives itself");

        // it grows on all sides, and falls back tier by tier to AE2's fluix
        put(AT, ID + "almost_flawless_budding_paradox", null, Half.WHOLE);
        Map<String, Integer> seen = new HashMap<>();
        int asked = 0;
        for (String last = ""; !last.equals("ae2:fluix_block") && asked < 400_000; asked++) {
            if (blocks.at(world, AT).id().equals("ae2:fluix_block"))
                put(AT, ID + "almost_flawless_budding_paradox", null, Half.WHOLE);      // by chance it was over before anything was grown up
            stage.randomTick(AT);
            last = blocks.at(world, AT).id();
            seen.merge(last, 1, Integer::sum);
            if (!seen.containsKey(ID + "paradox_cluster"))
                last = "";
            for (Face side : Face.values()) {
                Pos at = AT.relative(side, 1);
                Block there = blocks.at(world, at);
                if (!there.id().startsWith(ID) || side == Face.DOWN)
                    continue;
                if (there.front() != side)
                    throw new AssertionError(there + " grows on the side " + side);
                if (seen.merge(there.id(), 1, Integer::sum) > 0 && there.id().endsWith("_cluster"))
                    blocks.place(world, at, Block.AIR);       // room for the next
            }
        }
        same(blocks.at(world, AT).id(), "ae2:fluix_block", "in the end it is fluix again, after " + asked);
        for (String id : new String[]{"small_paradox_bud", "medium_paradox_bud", "large_paradox_bud", "paradox_cluster", "flawed_budding_paradox", "chipped_budding_paradox",
                "damaged_budding_paradox"})
            same(seen.containsKey(ID + id), true, "there was a " + id);
        for (Face side : Face.values())
            blocks.place(world, AT.relative(side, 1), Block.AIR);
        same(world.actions().click(AT, Face.UP, ours("paradox_crystal_seed"), false, false, (k, n) -> { }), ours("paradox_crystal_seed"), "a seed needs the two holes beside it");
        same(blocks.at(world, AT).id(), "ae2:fluix_block", "so nothing came of it");

        // nothing holds it any more
        put(KEPT.relative(Face.UP, -1), "minecraft:stone", null, Half.WHOLE);
        put(KEPT, ID + "gravity_cluster", Face.UP, Half.WHOLE);
        stage.breakBlock(KEPT.relative(Face.UP, -1));
        same(blocks.at(world, KEPT).id(), "minecraft:air", "a crystal falls with what it stands on");
        put(KEPT.relative(Face.UP, -1), "minecraft:stone", null, Half.WHOLE);
        put(KEPT, ID + "gravity_cluster", Face.UP, Half.WHOLE);
    }

    private void shapes() {
        put(SLAB, ID + "antigravity_machine_casing_slab", null, Half.UPPER);
        same(blocks.at(world, SLAB), new Block(ID + "antigravity_machine_casing_slab", null, Half.UPPER), "a slab in the upper half");
        put(AT, ID + "antigravity_machine_casing_slab", null, Half.LOWER);
        same(world.actions().click(AT, Face.UP, ours("antigravity_machine_casing_slab"), false, false, (k, n) -> { }) == null, true, "a second slab onto it");
        same(blocks.at(world, AT).half(), Half.WHOLE, "makes it whole: " + blocks.at(world, AT));
        same(stage.drops(AT, false), Collections.singletonMap(ours("antigravity_machine_casing_slab"), 2L), "which gives two");
        put(AT, ID + "antigravity_machine_casing_stairs", Face.WEST, Half.UPPER);
        same(blocks.at(world, AT), new Block(ID + "antigravity_machine_casing_stairs", Face.WEST, Half.UPPER), "stairs lead west, upside down");
        for (String id : new String[]{"antigravity_machine_casing_stairs", "gravity_frame", "paradox_window", "hub_port"}) {
            put(AT, ID + id, null, Half.WHOLE);
            same(stage.drops(AT, false), one(id), id + " gives itself");
            stage.wrench(AT);
            same(blocks.at(world, AT).id(), "minecraft:air", "a wrench takes it apart: " + id);
        }
        put(AT, ID + "gravity_block", null, Half.WHOLE);
        stage.wrench(AT);
        same(blocks.at(world, AT).id(), ID + "gravity_block", "but no crystal");
        blocks.place(world, AT, Block.AIR);
    }
}
