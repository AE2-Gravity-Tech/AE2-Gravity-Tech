package com.lumina.check;

import java.util.Collections;

import com.lumina.ae2_gvt.annihilation.Aftermath;
import com.lumina.ae2_gvt.annihilation.Blast;
import com.lumina.ae2_gvt.hole.Hole;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.rift.Rift;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Life;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

/** Holes, what explosions make, and annihilation TNT, in a running world. */
final class HoleCheck {
    private static final int FOOD = 60;
    static final Pos HOLE = Pos.of(30, 101, 28);
    private static final Pos MADE = Pos.of(24, 101, 28), TNT = Pos.of(1600, 30, 1600), FIELD = Pos.of(1600, 128, 1600), FELL = Pos.of(2408, 10, 1608);
    private static final String ID = "ae2_gvt:", RIFT = ID + "space_rift";

    private final World world;
    private final OrderCheck.Stage stage;
    private final Structures blocks = Multiblocks.game();
    private final Key singularity, anti, chaos, dust, paradox, cobble;
    private int step, passed;
    private long since, begun;
    private World field;

    HoleCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
        since = world.getGameTime();
        singularity = stage.item("singularity");
        anti = ours("anti_singularity");
        chaos = ours("chaos_matter");
        dust = ours("gravity_dust");
        paradox = ours("paradox_dust");
        cobble = stage.item("cobblestone");
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    private static Key ours(String id) {
        return Hub.items.named(ID + id);
    }

    private void put(Pos pos, String id) {
        same(blocks.place(world, pos, new Block(id, null, Half.WHOLE)), true, "places " + id);
    }

    private void drop(Pos pos, Key key, int count) {
        world.life().drop(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, key, count, 0);
    }

    private int lies(Pos pos, Key key) {
        return lies(world, pos, key);
    }

    private static int lies(World in, Pos pos, Key key) {
        int n = 0;
        for (Life.Lying item : in.life().lying(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, 3))
            if (item.key().equals(key))
                n += item.count();
        return n;
    }

    private void clear(Pos pos) {
        for (Life.Lying item : world.life().lying(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, 6))
            item.take(item.count());
    }

    private Hole hole() {
        return (Hole) world.machine(HOLE);
    }

    static int after(World world) {
        // crystals may have grown of some of it: six, in four steps each
        long food = world.machine(HOLE) instanceof Hole ? ((Hole) world.machine(HOLE)).nutrients() : -1;
        if (food > FOOD || food < FOOD - 24)
            throw new AssertionError("the hole has its nutrients after the restart: " + food);
        return 1;
    }

    /** Once a tick; how many answers when it is done, 0 until then. */
    int tick() {
        long waited = world.getGameTime() - since;
        if (waited > 900)
            throw new AssertionError("step " + step + " of the holes does not end");
        switch (step) {
            case 0:
                swallows();
                grows();
                ground(MADE);
                drop(MADE, chaos, 1);
                drop(MADE, singularity, 1);
                drop(MADE, dust, 64);
                stage.explode(MADE, 3);
                next();
                break;
            case 1:
                if (waited < 3)
                    break;
                same(blocks.at(world, MADE).id(), ID + "black_hole", "chaos matter, a singularity and dust fall in");
                same(lies(MADE, dust), 0, "the dust is in it");
                stage.explode(MADE.relative(Face.UP, 1), 3);
                same(blocks.at(world, MADE).id(), "minecraft:air", "an explosion takes it");
                same(lies(MADE, chaos), 1, "and leaves chaos matter");
                clear(MADE);
                ground(MADE);
                drop(MADE, chaos, 1);
                drop(MADE, anti, 1);
                drop(MADE, dust, 70);
                stage.explode(MADE, 3);
                next();
                break;
            case 2:
                if (waited < 3)
                    break;
                same(blocks.at(world, MADE).id(), ID + "white_hole", "with an anti-singularity a white one");
                same(lies(MADE, dust), 6, "what is over is spared");
                blocks.erase(world, MADE);
                clear(MADE);
                ground(MADE);
                drop(MADE, anti, 3);
                drop(MADE, singularity, 2);
                drop(MADE, paradox, 5);
                stage.explode(MADE, 1);
                same(lies(MADE, ours("paradox_quantum_entangled_singularity")), 4, "two times two");
                same(lies(MADE, anti), 1, "one is over");
                clear(MADE);
                // the blast is a crater of its own, far from the rest
                begun = System.nanoTime();
                stage.load(TNT, 16);
                for (int x = -3; x <= 3; x++)       // it hops when it is lit
                    for (int z = -3; z <= 3; z++)
                        put(TNT.offset(x, -1, z), "minecraft:stone");
                put(TNT.relative(Face.DOWN, 20), "minecraft:chest");
                world.storage().insert(TNT.relative(Face.DOWN, 20), Collections.singletonList(Face.UP), cobble, 5);
                for (int x = 0; x < 20; x++)        // some of the crater's wall
                    for (int y = -8; y < 8; y++)
                        for (int z = -8; z < 8; z++)
                            blocks.place(world, TNT.offset(Blast.RADIUS - 8 + x, y, z), new Block("minecraft:stone", null, Half.WHOLE));
                put(TNT, ID + "annihilation_tnt");
                world.actions().click(TNT, Face.UP, stage.item("flint_and_steel"), false, false, (k, n) -> { });
                same(blocks.at(world, TNT).id(), "minecraft:air", "flint and steel light it: " + world.actions().lastClick());
                next();
                break;
            case 3:
                if (!Aftermath.of(world).isBlasting())
                    break;
                same(waited >= 70 && waited <= 100, true, "it burns as long as TNT: " + waited);
                next();
                break;
            case 4:
                if (Aftermath.of(world).isBlasting())
                    break;
                int rock = 0, stone = 0;
                for (int x = 0; x < 20; x++)
                    for (int y = -8; y < 8; y++)
                        for (int z = -8; z < 8; z++) {
                            Pos at = TNT.offset(Blast.RADIUS - 8 + x, y, z);
                            String id = blocks.at(world, at).id();
                            if (at.distSqr(TNT) <= (Blast.RADIUS - 2) * (Blast.RADIUS - 2))
                                same(id, "minecraft:air", "all inside is gone: " + at.toShortString());
                            else if (id.contains("sky"))
                                rock++;
                            else if (id.equals("minecraft:stone"))
                                stone++;
                        }
                same(rock > 100 && stone > 100, true, "the wall is sky stone in patches: " + rock + " of it, " + stone + " stone");
                same(world.life().lying(TNT.x(), TNT.y(), TNT.z(), Blast.RADIUS).size(), 0, "nothing falls out");
                System.out.println("the blast took " + (System.nanoTime() - begun) / 1_000_000 + " ms, " + waited + " ticks");
                same(blocks.at(world, TNT).id(), RIFT, "space is torn in the middle");
                same(count(world, TNT.relative(Face.DOWN, 4), 2, "sky_stone_block"), 25, "with a landing under it");
                field = stage.other("ae2_gvt:shattered_starfield", FIELD);
                drop(TNT, cobble, 9);
                next();
                break;
            case 5:
                // not every tick: nobody is there, so each look loads it for a moment, and what was put there may not be written yet
                if (waited % 40 != 39 || waited < 300 && lies(field, FIELD.relative(Face.DOWN, 2), cobble) == 0)     // the land round it is made first
                    break;
                same(lies(TNT, cobble), 0, "what falls into the tear is gone");
                same(blocks.at(field, FIELD).id(), RIFT, "there is a tear in the starfield");
                same(count(field, FIELD.relative(Face.DOWN, 4), 2, "sky_stone_block"), 25, "with a landing, too" + landing());
                same(lies(field, FIELD.relative(Face.DOWN, 2), cobble), 9, "there it lies, and does not go back");
                same(count(field, Pos.of(FIELD.x() + 40, 60, FIELD.z() + 40), 30, "sky_stone") > 100, true, "pieces of sky stone adrift");
                Rift.open(field, FIELD.relative(Face.UP, 9));
                same(blocks.at(field, FIELD.relative(Face.UP, 9)).id().equals(RIFT), false, "it is torn already");
                field.life().drop(FIELD.x() + 0.5, FIELD.y() + 0.5, FIELD.z() + 0.5, dust, 3, 0);
                next();
                break;
            case 6:
                if (waited < 5)
                    break;
                same(lies(field, FIELD.relative(Face.DOWN, 2), dust), 0, "the other tear leads back");
                same(lies(world, TNT.relative(Face.DOWN, 2), dust), 3, "to where the first is");
                crater();
                keep();
                return passed;
            default:
                throw new IllegalStateException();
        }
        return 0;
    }

    private void next() {
        step++;
        since = world.getGameTime();
    }

    private void ground(Pos pos) {
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++) {
                blocks.place(world, pos.offset(x, -1, z), new Block("minecraft:bedrock", null, Half.WHOLE));
                blocks.place(world, pos.offset(x, 0, z), Block.AIR);
            }
    }

    private void swallows() {
        put(HOLE, ID + "black_hole");
        drop(HOLE, cobble, 5);
        hole().tick();
        same(hole().nutrients(), 5L, "a nutrient for each cobblestone");
        same(lies(HOLE, cobble), 0, "it is gone");
        drop(HOLE, dust, 4);
        hole().tick();
        same(lies(HOLE, dust), 4, "crystals and their dust are left alone");
        clear(HOLE);
        drop(HOLE, singularity, 3);
        hole().tick();
        same(lies(HOLE, anti), 3, "singularities are turned");
        hole().tick();
        same(lies(HOLE, anti), 3, "and those not eaten");
        same(hole().nutrients(), 5L, "nor was that food");
        clear(HOLE);
        // by a pipe, and back to where it came from
        same(world.storage().insert(HOLE, Collections.singletonList(Face.UP), cobble, 5), 0L, "no food by a pipe");
        put(HOLE.relative(Face.UP, 1), "minecraft:chest");
        same(world.storage().insert(HOLE, Collections.singletonList(Face.UP), singularity, 64), 64L, "singularities by a pipe");
        hole().tick();
        same(world.storage().count(HOLE.relative(Face.UP, 1), anti::equals), 64L, "they go into the chest they came from");
        blocks.erase(world, HOLE.relative(Face.UP, 1));
    }

    private void grows() {
        drop(HOLE, cobble, 60);
        hole().tick();
        long had = hole().nutrients();
        int steps = 0;
        for (int i = 0; i < 20_000; i++) {
            long before = hole().nutrients();
            stage.randomTick(HOLE);
            steps += before - hole().nutrients();
        }
        int grown = 0;
        for (Face side : Face.values()) {
            Block there = blocks.at(world, HOLE.relative(side, 1));
            same(there, new Block(ID + "gravity_cluster", side, Half.WHOLE), "grown on every side");
            grown++;
            blocks.place(world, HOLE.relative(side, 1), Block.AIR);
        }
        same(steps, grown * 4, "a nutrient for each step, of " + had);
    }

    private String landing() {
        StringBuilder out = new StringBuilder();
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                out.append(' ').append(x).append(',').append(z).append('=').append(blocks.at(field, FIELD.offset(x, -4, z)).id());
        return out.toString();
    }

    private int count(World in, Pos middle, int reach, String of) {
        int n = 0;
        int high = reach < 10 ? 0 : reach;
        for (int x = -reach; x <= reach; x++)
            for (int z = -reach; z <= reach; z++)
                for (int y = -high; y <= high; y++) {
                    blocks.load(in, middle.x() + x >> 4, middle.z() + z >> 4);
                    if (blocks.at(in, middle.offset(x, y, z)).id().contains(of))
                        n++;
                }
        return n;
    }

    /** A black hole that fell from the sky, into a block of stone. */
    private void crater() {
        stage.load(FELL, 32);
        int low = blocks.lowest(world);
        for (int x = -20; x <= 20; x++)
            for (int z = -20; z <= 20; z++)
                for (int y = 2; y < 40; y++)
                    blocks.place(world, Pos.of(FELL.x() + x, low + y, FELL.z() + z), new Block("minecraft:stone", null, Half.WHOLE));
        stage.natural(ID + "black_hole", FELL);
        Pos hole = null;
        for (int y = 0; y < 60; y++)
            if (blocks.at(world, Pos.of(FELL.x(), low + y, FELL.z())).id().equals(ID + "black_hole"))
                hole = Pos.of(FELL.x(), low + y, FELL.z());
        same(hole != null && world.machine(hole) instanceof Hole, true, "a black hole fell there: " + hole);
        for (int x = -3; x <= 3; x++)
            for (int z = -3; z <= 3; z++)
                same(x == 0 && z == 0 || x * x + z * z > 16 || blocks.at(world, hole.offset(x, 0, z)).equals(Block.AIR), true, "it ate a hollow");
        same(blocks.at(world, Pos.of(FELL.x() + 19, low + 9, FELL.z())).id(), "minecraft:stone", "not too much");
        same(blocks.at(world, Pos.of(FELL.x(), low, FELL.z())).id(), "minecraft:bedrock", "nor the bedrock");
    }

    /** It keeps some for after the restart. */
    private void keep() {
        com.lumina.bridge.data.Data now = new com.lumina.bridge.data.Data();
        hole().load(now.putLong("nutrients", 0));
        drop(HOLE, cobble, FOOD);
        hole().tick();
    }
}
