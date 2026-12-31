package com.lumina.check;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.hub.TwinStarHub;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.bridge.port.WorldActions;

/**
 * The same for every version: the mod's own blocks in a running world. The first run places the hub, fills and clicks it; the second is
 * after the server ended and started again. In Java 8, as it runs with the old versions too.
 */
public final class BlockCheck {
    private static final Pos HUB = Pos.of(8, 101, 12), BROKEN = Pos.of(12, 101, 12), PROBE = Pos.of(4, 101, 12), GONE = Pos.of(4, 101, 14);

    private final World world;
    private final OrderCheck.Stage stage;
    private final boolean again;
    private int passed;
    /** in the world's own ticks: some versions ask twice in one */
    private long since = -1;
    private Probe.Told gone;
    private HoleCheck holes;
    private FactoryCheck factory;
    private LargeFactoryCheck large;
    private PowerCheck power;
    private FusionCheck fusion;
    private GravitonCheck gravitons;
    private ElevatorCheck elevator;
    private StorageCheck storage;
    private QuantumCheck quantum;

    /** @param again the second run */
    public BlockCheck(World world, OrderCheck.Stage stage, boolean again) {
        this.world = world;
        this.stage = stage;
        this.again = again;
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    private TwinStarHub hub(Pos pos) {
        same(world.machine(pos) instanceof TwinStarHub, true, "a hub stands at " + pos.toShortString() + " (" + stage.block(pos) + ")");
        return (TwinStarHub) world.machine(pos);
    }

    private Key first() {
        return stage.recipe("stick", 4, "oak_planks", null, null, "oak_planks");
    }

    private Key second() {
        return stage.forMachine("iron_ore", 1, "iron_ingot", 1);
    }

    /** Once a tick; null until it is done. */
    public String tick() {
        String only = System.getenv("CHECK");
        if (!again && only != null)
            return only(only);
        if (again) {
            // its chunk may have come only now, and 1.7.10 starts a block in its first tick
            if (since < 0) {
                since = world.getGameTime();
                stage.load(MaterialCheck.KEPT, 16);
                stage.load(FactoryCheck.KEPT, 4);
                stage.load(LargeFactoryCheck.FACTORY, 4);
                stage.load(FusionCheck.FOOT, 40);
                stage.load(GravitonCheck.COLLECTOR, 8);
                stage.load(GravitonCheck.RING, 12);
                stage.load(ElevatorCheck.FOOT, 48);
                stage.load(StorageCheck.DRIVE, 4);
                stage.load(QuantumCheck.MASTER, 40);
            }
            // structures are looked for once a second
            if (world.getGameTime() - since < 60)
                return null;
            after();
            passed += MaterialCheck.after(world, stage) + HoleCheck.after(world) + FactoryCheck.after(world, stage) + LargeFactoryCheck.after(world, stage) + FusionCheck.after(world) + GravitonCheck.after(world) + ElevatorCheck.after(world, stage) + StorageCheck.after(world, stage) + QuantumCheck.after(world, stage);
            return "blocks after a restart passed: " + passed + " answers";
        }
        if (since < 0) {
            place();
            since = world.getGameTime();
        }
        // a hopper takes 8 ticks for one thing
        if (world.getGameTime() - since < 60)
            return null;
        if (holes == null) {
            later();
            passed += MaterialCheck.run(world, stage) + WearCheck.run(world, stage);
            holes = new HoleCheck(world, stage);
        }
        int more = quantum != null ? quantum.tick() : storage != null ? storage.tick() : elevator != null ? elevator.tick() : gravitons != null ? gravitons.tick() : fusion != null ? fusion.tick() : power != null ? power.tick() : large != null ? large.tick() : factory != null ? factory.tick() : holes.tick();
        if (more == 0)
            return null;
        passed += more;
        if (factory == null) {
            factory = new FactoryCheck(world, stage);
            return null;
        }
        if (large == null) {
            large = new LargeFactoryCheck(world, stage);
            return null;
        }
        if (power == null) {
            power = new PowerCheck(world, stage);
            return null;
        }
        if (fusion == null) {
            fusion = new FusionCheck(world, stage);
            return null;
        }
        if (gravitons == null) {
            gravitons = new GravitonCheck(world, stage);
            return null;
        }
        if (elevator == null) {
            elevator = new ElevatorCheck(world, stage);
            return null;
        }
        if (storage == null) {
            storage = new StorageCheck(world, stage);
            return null;
        }
        if (quantum == null) {
            quantum = new QuantumCheck(world, stage);
            return null;
        }
        return "blocks passed: " + passed + " answers";
    }

    /** For trying one part of it by itself: CHECK=storage. */
    private @org.jetbrains.annotations.Nullable String only(String name) {
        if (alone == null)
            alone = name.equals("quantum") ? new QuantumCheck(world, stage)::tick : name.equals("storage") ? new StorageCheck(world, stage)::tick : name.equals("elevator") ? new ElevatorCheck(world, stage)::tick : name.equals("gravitons") ? new GravitonCheck(world, stage)::tick
                    : name.equals("fusion") ? new FusionCheck(world, stage)::tick : name.equals("power") ? new PowerCheck(world, stage)::tick : name.equals("large") ? new LargeFactoryCheck(world, stage)::tick
                    : new FactoryCheck(world, stage)::tick;
        if (name.equals("quantum") && passed == 0)
            passed = WearCheck.run(world, stage);
        int answers = alone.getAsInt();
        return answers == 0 ? null : name + " passed: " + answers + " answers";
    }

    private java.util.function.@org.jetbrains.annotations.Nullable IntSupplier alone;

    private void place() {
        WorldActions hands = world.actions();
        Key hubItem = Hub.items.named("ae2_gvt:twin_star_hub"), coal = stage.item("coal"), hopper = stage.item("hopper");
        same(Hub.items.named("ae2_gvt:no_such_thing") == null, true, "no such item");
        same(hands.place(HUB, hubItem), 1L, "places the hub");
        TwinStarHub hub = hub(HUB);
        same(world.machine(HUB) == hub, true, "it is the same one each time");
        same(world.machine(HUB.relative(Face.UP, 1)) == null, true, "air has no machine");
        same(hub.site().front(), Face.NORTH, "its front looks at who placed it, who always looks south");
        same(hub.site().pos(), HUB, "it knows where it stands");
        same(hub.site().world(), world, "and in which world");
        same(world.blockVariety(HUB), hubItem.variety(), "the block is the item's");

        // units by their own rules
        same(hub.units().insert(0, Hub.craftingUnit(2), 3, false), 3, "three paradox units into the black hole");
        same(hub.units().insert(0, Hub.craftingUnit(1), 3, false), 0, "no other tier beside them");
        same(hub.units().insert(0, Hub.computingUnit(1), 3, true), 0, "no white-hole unit there");
        same(hub.units().insert(1, Hub.computingUnit(3), 100, false), 64, "a stack of planck units into the white hole");

        // patterns through the block's sides, as pipes do
        same(world.storage().hasItemStorage(HUB), true, "pipes see it");
        same(world.storage().insert(HUB, Collections.singletonList(Face.WEST), first(), 1), 1L, "a pattern goes in");
        same(world.storage().insert(HUB, Collections.singletonList(Face.WEST), coal, 1), 0L, "coal does not");
        same(world.storage().retrieve(HUB, first(), 1, (k, n) -> { }), 0L, "nothing comes out");
        same(hub.patterns(), Collections.singletonList(first()), "it holds the pattern");
        // and by a real hopper on top
        same(hands.place(HUB.relative(Face.UP, 1), hopper), 1L, "a hopper");
        same(world.storage().insert(HUB.relative(Face.UP, 1), Collections.singletonList(Face.UP), second(), 1), 1L, "a pattern into the hopper");

        same(hands.rightClick(HUB, Face.EAST, coal, 1, (k, n) -> { }), 0L, "a click takes nothing");
        same(hands.lastClick().contains("PASS"), false, "but the hub answers: " + hands.lastClick());
        screen(hub, coal);

        // what a machine is told
        Key probe = Hub.items.named("ae2_gvt:probe");
        same(hands.place(PROBE, probe), 1L, "places the probe");
        same(hands.place(GONE, probe), 1L, "and another");
        gone = (Probe.Told) world.machine(GONE);
        Probe.Told told = (Probe.Told) world.machine(PROBE);
        hands.rightClick(PROBE, Face.EAST, coal, 1, (k, n) -> { });
        same(told.used, 1, "one click, told once");
        same(told.at, Face.EAST, "and where");

        // one that is broken with all in it
        same(hands.place(BROKEN, hubItem), 1L, "a second hub");
        TwinStarHub other = hub(BROKEN);
        other.units().insert(0, Hub.craftingUnit(0), 7, false);
        same(world.storage().insert(BROKEN, Collections.singletonList(Face.WEST), first(), 1), 1L, "a pattern in it");
    }

    /** Its screen, through the game's own slots: units, then the 36 pattern slots there are to be seen. */
    private void screen(TwinStarHub hub, Key coal) {
        WorldActions hands = world.actions();
        Map<Key, Long> back = new HashMap<>();
        same(hands.insertViaGui(HUB, Face.NORTH, Hub.craftingUnit(2), 2, 1, (k, n) -> back.merge(k, n, Long::sum)), 2L, "two more units by the screen: " + hands.lastClick());
        same(hub.units().count(0), 5, "they are with the others");
        same(hands.insertViaGui(HUB, Face.NORTH, Hub.craftingUnit(1), 1, 1, (k, n) -> back.merge(k, n, Long::sum)), 0L, "no other tier");
        same(hands.insertViaGui(HUB, Face.NORTH, coal, 1, 3, (k, n) -> back.merge(k, n, Long::sum)), 0L, "coal is no pattern");
        same(hands.insertViaGui(HUB, Face.NORTH, second(), 1, 20, (k, n) -> back.merge(k, n, Long::sum)), 1L, "a pattern into a slot further back");
        same(hub.patterns(), Arrays.asList(first(), second()), "goes behind the last");
        same(hands.extractViaGui(HUB, Face.NORTH, Collections.singletonMap(second(), 4), (k, n) -> back.merge(k, n, Long::sum), (k, n) -> back.merge(k, n, Long::sum)),
                1L, "and out again: " + hands.lastClick());
        same(hub.patterns(), Collections.singletonList(first()), "the first is still there");
        same(back.get(second()), 1L, "nothing went astray");
        hub.units().extract(0, 2, false);
    }

    private void later() {
        WorldActions hands = world.actions();
        same(hub(HUB).patterns(), Arrays.asList(first(), second()), "the hopper put its pattern behind the first");
        Probe.Told told = (Probe.Told) world.machine(PROBE);
        same(Arrays.asList(told.loaded, told.started, told.stopped, told.broken), Arrays.asList(1, 1, 0, 0), "loaded and started once");
        same(told.ticks >= 11 && told.ticks <= 13, true, "asked every 5 ticks: " + told.ticks);

        stage.breakBlock(GONE);
        same(Arrays.asList(gone.loaded, gone.started, gone.broken, gone.stopped), Arrays.asList(1, 1, 1, 1), "broken, then stopped");
        same(world.machine(GONE) == null, true, "no machine is left");

        stage.breakBlock(BROKEN);
        same(world.machine(BROKEN) == null, true, "the second hub is gone");
        Map<Key, Long> fell = new HashMap<>(), wanted = new HashMap<>();
        hands.pickUp(BROKEN, k -> true, (k, n) -> fell.merge(k, n, Long::sum));
        wanted.put(Hub.items.named("ae2_gvt:twin_star_hub"), 1L);
        wanted.put(Hub.craftingUnit(0), 7L);
        wanted.put(first(), 1L);
        same(fell, wanted, "it fell with all that was in it");
    }

    private void after() {
        TwinStarHub hub = hub(HUB);
        same(hub.site().front(), Face.NORTH, "it still looks north");
        List<Object> units = Arrays.asList(hub.units().key(0), hub.units().count(0), hub.units().key(1), hub.units().count(1));
        same(units, Arrays.asList(Hub.craftingUnit(2), 3, Hub.computingUnit(3), 64), "the units are there");
        same(hub.patterns(), Arrays.asList(first(), second()), "the patterns too, in order");
        Probe.Told told = (Probe.Told) world.machine(PROBE);
        same(Arrays.asList(told.loaded, told.started, told.before), Arrays.asList(1, 1, 1), "loaded once, with what it had saved");
    }
}
