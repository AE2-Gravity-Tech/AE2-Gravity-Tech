package com.lumina.check;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.MachineStorage;
import com.lumina.bridge.port.World;
import com.lumina.bridge.port.WorldActions;

/**
 * The same for every version, in a running world: chests, a furnace and things on the ground, worked through nothing but the neutral
 * interfaces. Every version has to give the same answers. In Java 8, as it runs with the old versions too.
 */
public final class WorldCheck {
    private static final List<Face> ALL = Arrays.asList(Face.UP, Face.DOWN, Face.NORTH, Face.SOUTH, Face.WEST, Face.EAST, null);

    private final World world;
    private final Function<String, Key> items;
    private int passed;

    private WorldCheck(World world, Function<String, Key> items) {
        this.world = world;
        this.items = items;
    }

    /** @param items the item of a block or item by its plain name ("chest"); started by the version's entry, see {@code GameCheck} there */
    public static String run(World world, Function<String, Key> items) {
        WorldCheck check = new WorldCheck(world, items);
        check.all();
        return "world check passed: " + check.passed + " answers";
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    private void all() {
        MachineStorage in = world.storage();
        WorldActions hands = world.actions();
        Key chest = items.apply("chest"), furnace = items.apply("furnace"), ore = items.apply("iron_ore"), coal = items.apply("coal"),
                stone = items.apply("stone"), ingot = items.apply("iron_ingot");
        Pos a = Pos.of(4, 100, 4), b = Pos.of(8, 100, 4), ground = Pos.of(12, 100, 4), cell = Pos.of(6, 100, 9);
        Map<Key, Long> out = new HashMap<>();

        same(world.isLoaded(a), true, "the test place is loaded");
        same(world.blockVariety(a) == null, true, "air is no machine");
        same(hands.place(a, chest), 1L, "places a chest");
        same(hands.place(b, furnace), 1L, "places a furnace");
        same(hands.place(a, stone), 0L, "does not place into a block");
        same(world.blockVariety(a), chest.variety(), "knows the chest");
        same(world.blockVariety(b), furnace.variety(), "knows the furnace");
        same(hands.front(b, Face.UP, 1), b.relative(Face.NORTH, 1), "the furnace faces whoever placed it, who always looks south");
        same(hands.isBlockItem(chest), true, "a chest is a block");
        same(hands.isBlockItem(coal), false, "coal is not");

        // a chest: 27 slots that take anything
        same(in.hasItemStorage(a), true, "the chest holds items");
        same(in.hasItemStorage(cell), false, "air does not");
        same(in.insert(a, ALL, ore, 100), 100L, "100 ore into the chest");
        same(in.count(a, ore::equals), 100L, "counts them once");
        same(in.room(a, ALL, coal, 100_000), 25L * 64, "room left for coal");
        same(in.insert(a, ALL, coal, 100_000), 25L * 64, "takes only what fits");
        same(in.retrieve(a, coal, 100_000, (k, n) -> out.merge(k, n, Long::sum)), 25L * 64, "gives the coal back");
        same(out, Collections.singletonMap(coal, 25L * 64), "and says so");
        out.clear();
        in.take(a, ore::equals, 70, (k, n) -> out.merge(k, n, Long::sum));
        same(out, Collections.singletonMap(ore, 70L), "takes 70 ore");
        same(in.count(a, k -> true), 30L, "30 stay");
        same(in.holdsAny(a, Collections.singleton(ore)), true, "an input that is still there");

        // a furnace: each side has its own slots and rules
        same(in.insert(b, Collections.singletonList(Face.UP), ore, 5), 5L, "ore in from above");
        same(in.insert(b, Collections.singletonList(Face.NORTH), coal, 3), 3L, "fuel in from the side");
        same(in.insert(b, Collections.singletonList(Face.NORTH), stone, 3), 0L, "stone is no fuel");
        same(in.count(b, ore::equals), 5L, "counts the ore once");
        same(in.count(b, coal::equals), 3L, "counts the fuel once, though four sides lead to it");
        out.clear();
        in.extractOutputs(b, Collections.emptySet(), Collections.singleton(ore), Collections.singleton(ingot), (k, n) -> out.merge(k, n, Long::sum));
        same(out, Collections.emptyMap(), "materials are not taken for products");

        // the furnace's GUI, as a player: ore, fuel, result
        same(hands.insertViaGui(b, Face.NORTH, ore, 10, 1, (k, n) -> out.merge(k, n, Long::sum)), 10L, "ore through the GUI: " + hands.lastClick());
        same(in.count(b, ore::equals), 15L, "it is in the furnace");
        same(hands.insertViaGui(b, Face.NORTH, stone, 10, 2, (k, n) -> out.merge(k, n, Long::sum)), 0L, "stone not into the fuel slot");
        same(hands.extractViaGui(b, Face.NORTH, Collections.singletonMap(ingot, 0), (k, n) -> out.merge(k, n, Long::sum), (k, n) -> out.merge(k, n, Long::sum)),
                0L, "no result yet");
        same(out, Collections.emptyMap(), "nothing went astray");
        same(hands.insertViaGui(cell, Face.NORTH, ore, 1, 0, (k, n) -> { }), 0L, "air has no GUI");

        // a click with an item that a block does not take gives it back
        same(hands.rightClick(a, Face.UP, coal, 7, (k, n) -> out.merge(k, n, Long::sum)), 0L, "a chest takes nothing by a click");
        same(coal.equals(hands.useTool(a, Face.UP, coal, (k, n) -> out.merge(k, n, Long::sum))), true, "the tool comes back");
        same(coal.equals(hands.click(b, Face.UP, coal, true, false, (k, n) -> out.merge(k, n, Long::sum))), true, "also after a left click");
        same(out, Collections.emptyMap(), "and nothing else");

        // things on the ground
        same(hands.place(ground.offset(0, -1, 0), stone), 1L, "a floor");
        same(hands.drop(ground, ore, 150), 150L, "drops 150 ore");
        same(hands.count(ground, ore::equals), 150L, "they lie there");
        same(hands.drop(ground, ore, 50), 50L, "50 more");
        out.clear();
        hands.take(ground, ore::equals, 60, false, (k, n) -> out.merge(k, n, Long::sum));
        same(out, Collections.singletonMap(ore, 60L), "takes 60");
        hands.pickUp(ground, ore::equals, (k, n) -> out.merge(k, n, Long::sum));
        same(out, Collections.singletonMap(ore, 200L), "and the rest");
        same(hands.holdsAny(ground, Collections.singleton(ore)), false, "nothing left");

        // blocks as items
        same(hands.place(cell, stone), 1L, "places stone");
        same(hands.count(cell, stone::equals), 1L, "sees it");
        out.clear();
        hands.take(cell, stone::equals, 1, true, (k, n) -> out.merge(k, n, Long::sum));
        same(out, Collections.singletonMap(stone, 1L), "takes the block");
        hands.take(a, chest::equals, 1, true, (k, n) -> out.merge(k, n, Long::sum));
        same(world.blockVariety(a), chest.variety(), "a chest with things in it is left alone");
        same(world.place(a).equals(world.place(a)) && !world.place(a).equals(world.place(b)), true, "places");
    }
}
