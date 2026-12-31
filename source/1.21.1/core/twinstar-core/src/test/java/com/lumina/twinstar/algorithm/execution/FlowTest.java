package com.lumina.twinstar.algorithm.execution;

import com.lumina.bridge.Face;
import com.lumina.bridge.Place;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.TestKeys;
import com.lumina.twinstar.algorithm.TestGraphs;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.Flow;
import com.lumina.twinstar.algorithm.model.Flow.Compare;
import com.lumina.twinstar.algorithm.model.Flow.How;
import com.lumina.twinstar.algorithm.model.Flow.Step;
import com.lumina.twinstar.algorithm.model.Flow.Thing;
import com.lumina.twinstar.algorithm.model.Flow.Where;
import com.lumina.twinstar.algorithm.model.InputKind;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.planning.Planner;
import com.lumina.twinstar.api.IMachine;
import com.lumina.twinstar.port.MachineStorage;
import com.lumina.twinstar.port.World;
import com.lumina.twinstar.port.WorldActions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An altar with four pedestals: ingots on the pedestals, a board in the altar, a hammer on it, the wand taken off its top. */
class FlowTest {
    private static final int INGOT = 0, BOARD = 1, WAND = 2, HAMMER = 3, ALTAR = 4, SCRAP = 5;
    private static final Pos AT = Pos.of(10, 64, 10);

    private final KeyIndex index = new KeyIndex();
    private final HubState hub = new HubState();
    private final AltarWorld world = new AltarWorld();
    private final Map<Key, Long> network = new HashMap<>();
    private final TestGraphs graph = new TestGraphs();
    private long parallelism;

    @BeforeEach
    void keys() {
        for (int i = 0; i <= SCRAP; i++)
            assertEquals(i, index.idOf(TestKeys.item(i)));
        network.put(TestKeys.item(INGOT), 64L);
        network.put(TestKeys.item(BOARD), 16L);
        network.put(TestKeys.item(HAMMER), 1L);
        graph.stock(INGOT, 64).stock(BOARD, 16).stock(HAMMER, 1);
    }

    private static Where pedestals() {
        return new Where("", List.of(0, 0, 2, -2, 0, 0, 2, 0, 0, 0, 0, -2), 0, 0);
    }

    private static List<Step> altarSteps() {
        return List.of(Step.put(Thing.slot(0), 1, pedestals(), How.INSIDE),
                Step.put(Thing.slot(1), 1, Where.MACHINE, How.INSIDE),
                Step.click(Flow.Click.RIGHT, Thing.of(TestKeys.item(HAMMER)), Where.MACHINE, 1),
                Step.await(Flow.WaitFor.THINGS, Thing.of(Flow.What.PRODUCTS), Where.at(0, 1, 0), Compare.AT_LEAST, 1),
                Step.take(Thing.of(Flow.What.PRODUCTS), 0, Where.at(0, 1, 0), How.GROUND),
                Step.take(Thing.of(Flow.What.BYPRODUCTS), 0, pedestals(), How.INSIDE));
    }

    private void pattern(Consumer<Pattern.Builder> more) {
        graph.pattern(b -> {
            b.input(INGOT, 4).input(BOARD, 1).input(HAMMER, Amount.ONE, InputKind.CONTAINER, 0, new int[0]).role(InputRoles.TOOL)
                    .output(WAND, 1).machine(ALTAR);
            more.accept(b);
        });
    }

    private Job order(long amount) {
        var snap = graph.flush();
        var plan = Planner.plan(snap, graph.stockSnapshot(), WAND, Amount.of(amount), new Overlay(), Deadline.NONE);
        assertTrue(plan.isComplete(), plan.toString());
        Job job = hub.submit(plan, snap, env());
        assertTrue(job != null);
        return job;
    }

    private ExecutionEnv env() {
        return new ExecutionEnv(index, new Network(), (amount, simulate) -> amount, null, p -> List.of(), List.of(world.machine),
                parallelism == 0 ? null : Amount.of(parallelism), world.time * 50_000_000L, 1_000_000_000L, null);
    }

    private void ticks(int n) {
        for (int i = 0; i < n; i++) {
            hub.hubTick(env());
            world.tick();
        }
    }

    private long inNetwork(int item) {
        return network.getOrDefault(TestKeys.item(item), 0L);
    }

    @Test
    void stepsRunInOrderAndTheToolComesBack() {
        pattern(b -> b.flow(new Flow(altarSteps())));
        Job job = order(1);
        ticks(1);
        for (Pos p : world.pedestals)
            assertEquals(1L, world.inside(p, INGOT), "one ingot on each pedestal");
        assertEquals(1L, world.inside(AT, BOARD));
        ticks(60);
        assertTrue(job.isFinished());
        assertEquals(1, inNetwork(WAND));
        assertEquals(1, inNetwork(HAMMER));
        assertEquals(60, inNetwork(INGOT));
        assertEquals(4, inNetwork(SCRAP), "what is left on the pedestals goes to the network");
    }

    @Test
    void nextRunStartsAfterTheLastStep() {
        pattern(b -> b.flow(new Flow(altarSteps())));
        Job job = order(3);
        ticks(200);
        assertTrue(job.isFinished());
        assertEquals(3, inNetwork(WAND));
        assertEquals(3, world.crafts);
        assertEquals(52, inNetwork(INGOT));
        assertEquals(1, world.mostAtOnce, "never two runs on the altar");
    }

    @Test
    void wornToolDoesForTheNextRun() {
        pattern(b -> b.flow(new Flow(altarSteps())));
        world.wears = true;
        Job job = order(3);
        ticks(200);
        assertTrue(job.isFinished());
        assertEquals(3, inNetwork(WAND));
    }

    @Test
    void waitsAtTheStepThatIsNotOver() {
        pattern(b -> b.flow(new Flow(altarSteps())));
        world.broken = true;
        Job job = order(1);
        ticks(100);
        assertEquals(3, hub.machines.get(world.machine).feed.step);
        world.broken = false;
        assertTrue(!job.isFinished());
    }

    /** Only the pedestals are named: the board goes in as usual and the hammer strikes at the end. */
    @Test
    void whatTheStepsDoNotNameGoesAsUsual() {
        pattern(b -> b.flow(new Flow(altarSteps().subList(0, 1))));
        order(1);
        ticks(20);
        assertEquals(1, world.crafts);
        assertEquals(1, inNetwork(HAMMER) + hub.jobs().get(0).inventory.get(HAMMER).saturatedLong());
    }

    /** Without a flow too: the hammer struck with at the end of one run is there for the next. */
    @Test
    void toolIsThereForTheNextRunWithoutAFlow() {
        graph.pattern(b -> b.input(BOARD, 1).input(HAMMER, Amount.ONE, InputKind.CONTAINER, 0, new int[0]).role(InputRoles.TOOL)
                .output(WAND, 1).machine(ALTAR));
        order(3);
        ticks(30);
        assertEquals(3L, world.inside(AT, BOARD));
    }

    @Test
    void placesFollowTheMachinesFront() {
        world.front = Face.EAST;
        pattern(b -> b.flow(new Flow(List.of(Step.put(Thing.slot(0), 4, Where.at(1, 2, 3), How.GROUND)))));
        order(1);
        ticks(1);
        // in front = east (+x), to the right of that = south (+z)
        assertEquals(4L, world.ground.get(AT.offset(3, 2, 1)).get(TestKeys.item(INGOT)));
    }

    @Test
    void signalLastsItsTime() {
        pattern(b -> b.flow(new Flow(List.of(Step.signal(Where.MACHINE, 7, 20), Step.put(Thing.of(Flow.What.INPUTS), 0, Where.MACHINE, How.INSIDE)))));
        order(1);
        ticks(10);
        assertEquals(List.of("7x20@" + AT.toShortString()), world.signals);
        assertEquals(0L, world.inside(AT, INGOT));
        ticks(15);
        assertEquals(4L, world.inside(AT, INGOT));
    }

    @Test
    void batchLimitHoldsRunsBackUntilTheLastBatchIsDone() {
        graph.pattern(b -> b.input(INGOT, 1).output(WAND, 1).machine(ALTAR).maxBatch(5).oneBatchAtATime(true));
        order(12);
        ticks(3);
        assertEquals(5L, world.inside(AT, INGOT));
    }

    private void ovenPattern(List<Step> steps, Consumer<Pattern.Builder> more) {
        world.oven = true;
        graph.pattern(b -> {
            b.input(INGOT, 1).output(WAND, 1).machine(ALTAR).flow(new Flow(steps));
            more.accept(b);
        });
    }

    /** A million runs of a flow with nothing to wait for froze the game for 11 s: each was fed on its own. */
    @Test
    void runsWithNothingToWaitForGoTogether() {
        network.put(TestKeys.item(INGOT), 1_000_000L);
        graph.stock(INGOT, 1_000_000);
        ovenPattern(List.of(Step.put(Thing.of(Flow.What.INPUTS), 0, Where.at(0, 1, 0), How.GROUND)), b -> {
        });
        order(1_000_000);
        ticks(2);
        assertEquals(1_000_000L, world.ground.get(AT.offset(0, 1, 0)).get(TestKeys.item(INGOT)));
        assertTrue(world.drops < 50, world.drops + " drops");
    }

    /** A hole turns what is dropped on it only after the flow is over: "take everything" still picks it up, all at once. */
    @Test
    void takingEverythingGoesOnUntilTheProductsAreBack() {
        network.put(TestKeys.item(INGOT), 1_000_000L);
        graph.stock(INGOT, 1_000_000);
        ovenPattern(List.of(Step.put(Thing.of(Flow.What.INPUTS), 0, Where.MACHINE, How.GROUND),
                Step.take(Thing.of(Flow.What.PRODUCTS), 0, Where.at(0, 1, 0), How.GROUND)), b -> b.maxBatch(1_000_000));
        world.hole = true;
        Job job = order(1_000_000);
        ticks(3);
        assertTrue(!job.isFinished(), "nothing has come out yet");
        ticks(30);
        assertTrue(job.isFinished());
        assertEquals(1_000_000, inNetwork(WAND));
        assertTrue(world.drops < 50, world.drops + " drops");
        assertTrue(hub.machines.get(world.machine).collectors.isEmpty());
    }

    /** The same with a save between the drop and the product. */
    @Test
    void takingEverythingGoesOnAfterASave() {
        ovenPattern(List.of(Step.put(Thing.of(Flow.What.INPUTS), 0, Where.MACHINE, How.GROUND),
                Step.take(Thing.of(Flow.What.PRODUCTS), 0, Where.at(0, 1, 0), How.GROUND)), b -> {
        });
        world.hole = true;
        order(60);
        ticks(3);
        var saved = JobStore.save(hub, index, new KeyCodec(), 0, job -> new com.lumina.bridge.data.Data());
        HubState loaded = new HubState();
        int[] next = {100};
        JobStore.load(loaded, saved, index, new KeyCodec(), () -> next[0]++, item -> 8, 0, s -> {
        });
        for (int i = 0; i < 30; i++) {
            loaded.hubTick(env());
            world.tick();
        }
        assertEquals(60, inNetwork(WAND));
    }

    /** The step that takes comes after one that cannot go on before something is taken. */
    @Test
    void fullMachineIsEmptiedBeforeTheStepThatTakes() {
        world.room = 64;
        network.put(TestKeys.item(INGOT), 300L);
        graph.stock(INGOT, 300);
        ovenPattern(List.of(Step.put(Thing.of(Flow.What.INPUTS), 0, Where.MACHINE, How.INSIDE),
                Step.take(Thing.of(Flow.What.PRODUCTS), 0, Where.MACHINE, How.INSIDE)), b -> b.maxBatch(300));
        Job job = order(300);
        ticks(400);
        assertTrue(job.isFinished());
        assertEquals(300, inNetwork(WAND));
    }

    private static List<Step> ovenSteps() {
        return List.of(Step.put(Thing.slot(0), 1, Where.MACHINE, How.INSIDE),
                Step.await(Flow.WaitFor.THINGS, Thing.of(Flow.What.PRODUCTS), Where.MACHINE, Compare.AT_LEAST, 1),
                Step.take(Thing.of(Flow.What.PRODUCTS), 1, Where.MACHINE, How.INSIDE));
    }

    /** Amounts are for one run: with room for a stack, a stack goes in and a stack is waited for. */
    @Test
    void flowThatWaitsTakesAsManyRunsAsFit() {
        world.room = 48;
        ovenPattern(ovenSteps(), b -> {
        });
        Job job = order(60);
        ticks(1);
        assertEquals(47L, world.inside(AT, INGOT));
        ticks(80);
        assertTrue(job.isFinished());
        assertEquals(60, inNetwork(WAND));
    }

    @Test
    void parallelismLimitsTheRunsOfAFlow() {
        ovenPattern(ovenSteps(), b -> {
        });
        parallelism = 8;
        order(60);
        ticks(1);
        assertEquals(7L, world.inside(AT, INGOT));
    }

    @Test
    void batchSizeOfThePlayerIsKept() {
        ovenPattern(ovenSteps(), b -> b.maxBatch(5));
        order(60);
        ticks(1);
        assertEquals(4L, world.inside(AT, INGOT));
    }

    /** The machine is full of its own products: they are taken although the flow still has something to put in. */
    @Test
    void fullMachineIsEmptiedWhileAFlowOnlyPutsIn() {
        world.room = 64;
        network.put(TestKeys.item(INGOT), 300L);
        graph.stock(INGOT, 300);
        ovenPattern(List.of(Step.put(Thing.of(Flow.What.INPUTS), 0, Where.MACHINE, How.INSIDE)), b -> {
        });
        Job job = order(300);
        ticks(400);
        assertTrue(job.isFinished());
        assertEquals(300, inNetwork(WAND));
    }

    /** A mark for every run of a batch, not one for all of them. */
    @Test
    void marksAreCreditedForEveryRun() {
        graph.pattern(b -> b.input(INGOT, 1).output(WAND, 1).machine(ALTAR).virtualOf(WAND));
        Job job = order(60);
        ticks(5);
        assertTrue(job.isFinished());
    }

    /** A save in the middle of a flow goes on at the same step. */
    @Test
    void feedAndFlowSurviveASave() {
        pattern(b -> b.flow(new Flow(altarSteps())));
        world.broken = true;
        order(1);
        ticks(20);
        var saved = JobStore.save(hub, index, new KeyCodec(), 0, job -> new com.lumina.bridge.data.Data());
        HubState loaded = new HubState();
        int[] next = {100};
        JobStore.load(loaded, saved, index, new KeyCodec(), () -> next[0]++, item -> 8, 0, s -> {
        });
        loaded.hubTick(env());
        HubState.Feed feed = loaded.machines.get(world.machine).feed;
        assertEquals(3, feed.step);
        assertEquals(altarSteps(), feed.job.snapshot().pattern(feed.pattern).flow.steps());
    }

    private static final class KeyCodec implements SaveCodec {
        public com.lumina.bridge.data.Data writeKey(Key key) {
            for (int i = 0; i <= SCRAP; i++)
                if (TestKeys.item(i).equals(key))
                    return new com.lumina.bridge.data.Data().putInt("i", i);
            throw new AssertionError(key);
        }

        public Key readKey(com.lumina.bridge.data.Data data) {
            return TestKeys.item(data.getInt("i"));
        }

        public com.lumina.bridge.data.Data writeSource(Object source) {
            return null;
        }

        public Object readSource(com.lumina.bridge.data.Data data) {
            return null;
        }
    }

    private final class Network implements Stock {
        public Amount insert(Key key, Amount amount) {
            network.merge(key, amount.saturatedLong(), Long::sum);
            return amount;
        }

        public Amount extract(Key key, Amount amount) {
            long n = Math.min(network.getOrDefault(key, 0L), amount.saturatedLong());
            network.merge(key, -n, Long::sum);
            return Amount.of(n);
        }

        public boolean isInfinite(Key key) {
            return false;
        }
    }

    /** The altar works 10 ticks after a hammer blow with all five things in place, leaves scrap on the pedestals and the wand above. */
    private static final class AltarWorld implements World, MachineStorage, WorldActions {
        final Map<Pos, Map<Key, Long>> inside = new HashMap<>();
        final Map<Pos, Map<Key, Long>> ground = new HashMap<>();
        final List<Pos> pedestals = List.of(AT.offset(0, 0, -2), AT.offset(-2, 0, 0), AT.offset(2, 0, 0), AT.offset(0, 0, 2));
        final Set<String> seen = new HashSet<>();
        final List<String> signals = new ArrayList<>();
        final Altar machine = new Altar(this);
        Face front = Face.NORTH;
        boolean broken, wears;
        /** instead of the altar: a machine that turns an ingot a tick into a wand inside itself, until a stack of wands is in it */
        boolean oven;
        /** what is dropped into it becomes as many wands on top of it, ten ticks later */
        boolean hole;
        long room = Long.MAX_VALUE;
        int drops;
        long time, doneAt = -1;
        int crafts, mostAtOnce;

        long inside(Pos at, int item) {
            return inside.getOrDefault(at, Map.of()).getOrDefault(TestKeys.item(item), 0L);
        }

        void tick() {
            time++;
            mostAtOnce = (int) Math.max(mostAtOnce, inside(AT, BOARD));
            if (oven && inside(AT, INGOT) > 0 && inside(AT, WAND) < 64) {
                inside.get(AT).merge(TestKeys.item(INGOT), -1L, (a, b) -> a + b == 0 ? null : a + b);
                inside.get(AT).merge(TestKeys.item(WAND), 1L, Long::sum);
            }
            Map<Key, Long> dropped = ground.get(AT);
            if (hole && time % 10 == 0 && dropped != null && dropped.containsKey(TestKeys.item(INGOT)))
                ground.computeIfAbsent(AT.offset(0, 1, 0), k -> new HashMap<>()).merge(TestKeys.item(WAND), dropped.remove(TestKeys.item(INGOT)), Long::sum);
            if (time != doneAt)
                return;
            crafts++;
            inside.remove(AT);
            for (Pos p : pedestals)
                inside.put(p, new HashMap<>(Map.of(TestKeys.item(SCRAP), 1L)));
            ground.computeIfAbsent(AT.offset(0, 1, 0), k -> new HashMap<>()).merge(TestKeys.item(WAND), 1L, Long::sum);
        }

        public MachineStorage storage() { return this; }
        public WorldActions actions() { return this; }
        public boolean isLoaded(Pos pos) { return true; }
        public long getGameTime() { return time; }
        public int signalAt(Pos pos) { return 0; }
        public boolean isWorking(Pos pos) { return doneAt > time; }
        public boolean hasTag(Key key, String tag) { return false; }
        public String blockItemId(Pos pos) { return pos.equals(AT) ? TestKeys.item(ALTAR).id() : "minecraft:air"; }
        public String blockId(Pos pos) { return blockItemId(pos); }
        public Place place(Pos pos) { return new Place("test", pos); }

        public boolean hasItemStorage(Pos pos) { return pos.equals(AT) || pedestals.contains(pos); }

        public long insert(Pos pos, List<Face> faces, Key key, long amount) {
            if (!hasItemStorage(pos))
                return 0;
            amount = room(pos, faces, key, amount);
            if (amount <= 0)
                return 0;
            inside.computeIfAbsent(pos, k -> new HashMap<>()).merge(key, amount, Long::sum);
            return amount;
        }

        public long room(Pos pos, List<Face> faces, Key key, long amount) {
            return Math.min(amount, room - inside.getOrDefault(pos, Map.of()).getOrDefault(key, 0L));
        }

        public long retrieve(Pos pos, Key key, long amount, BiConsumer<Key, Long> taken) { return 0; }
        public void extractOutputs(Pos pos, Set<Key> wantOther, Set<Key> keep, Set<Key> products, BiConsumer<Key, Long> taken) {
            take(inside.get(pos), products::contains, Long.MAX_VALUE, taken);
        }

        public boolean holdsAny(Pos pos, Set<Key> keys) {
            return count(inside.get(pos), keys::contains) > 0;
        }

        private static long count(Map<Key, Long> at, Predicate<Key> wanted) {
            return at == null ? 0 : at.entrySet().stream().filter(e -> wanted.test(e.getKey())).mapToLong(Map.Entry::getValue).sum();
        }

        private static void take(Map<Key, Long> at, Predicate<Key> wanted, long limit, BiConsumer<Key, Long> taken) {
            if (at == null)
                return;
            for (Key k : new ArrayList<>(at.keySet()))
                if (wanted.test(k) && limit > 0) {
                    long n = Math.min(limit, at.get(k));
                    limit -= n;
                    at.computeIfPresent(k, (x, v) -> v > n ? v - n : null);
                    taken.accept(k, n);
                }
        }

        // storage and ground both have take and count with the same arguments but one
        public void take(Pos pos, Predicate<Key> wanted, long limit, BiConsumer<Key, Long> taken) { take(inside.get(pos), wanted, limit, taken); }
        public void take(Pos cell, Predicate<Key> wanted, long limit, boolean block, BiConsumer<Key, Long> taken) { take(ground.get(cell), wanted, limit, taken); }
        public long count(Pos pos, Predicate<Key> wanted) { return count(inside.get(pos), wanted) + count(ground.get(pos), wanted); }

        public void forget(Pos pos) { }
        public String describe(Pos pos) { return ""; }
        public String contentsAt(Pos pos) { return ""; }
        public String describeInsert(Pos pos, List<Face> faces, Key key, long amount) { return ""; }
        public long rightClick(Pos pos, Face face, Key key, long amount, BiConsumer<Key, Long> stray) { return 0; }

        public Key useTool(Pos pos, Face face, Key tool, BiConsumer<Key, Long> stray) { return click(pos, face, tool, false, false, stray); }
        public void emptyClick(Pos pos, Face face, BiConsumer<Key, Long> stray) { }
        public long insertViaGui(Pos pos, Face face, Key key, long amount, int onlySlot, BiConsumer<Key, Long> stray) { return 0; }
        public long extractViaGui(Pos pos, Face face, Map<Key, Integer> products, BiConsumer<Key, Long> taken, BiConsumer<Key, Long> stray) { return 0; }
        public Pos front(Pos pos, Face interfaceFace, int distance) { return pos.relative(front, distance); }
        public long place(Pos cell, Key key) { return 0; }

        public long drop(Pos cell, Key key, long amount) {
            drops++;
            ground.computeIfAbsent(cell, k -> new HashMap<>()).merge(key, amount, Long::sum);
            return amount;
        }

        public boolean holdsAny(Pos cell, Set<Key> keys, boolean unused) { return false; }
        public boolean isBlockItem(Key key) { return false; }
        public void pickUp(Pos cell, Predicate<Key> wanted, BiConsumer<Key, Long> taken) { }

        public Key click(Pos pos, Face face, Key tool, boolean left, boolean sneak, BiConsumer<Key, Long> given) {
            boolean set = inside(AT, BOARD) == 1 && pedestals.stream().allMatch(p -> inside(p, INGOT) == 1);
            if (!broken && set && pos.equals(AT) && tool != null && tool.id().equals(TestKeys.item(HAMMER).id()))
                doneAt = time + 10;
            // each blow leaves the hammer another stack than before, as wear does
            return tool == null || !wears ? tool : TestKeys.item(HAMMER, "worn " + time);
        }

        public void signal(Pos pos, int strength, int ticks) { signals.add(strength + "x" + ticks + "@" + pos.toShortString()); }
        public String lastClick() { return ""; }
    }

    private record Altar(AltarWorld world) implements IMachine {
        public Key getMachine() { return null; }
        public boolean isBlocking() { return false; }
        public InsertMode getInsertMode() { return InsertMode.DEFAULT; }
        public World getMachineWorld() { return world; }
        public Pos getMachinePos() { return AT; }
        public Face getMachineFace() { return Face.DOWN; }
        public boolean isAccessActive() { return true; }
        @Override public boolean equals(Object o) { return this == o; }
        @Override public int hashCode() { return System.identityHashCode(this); }
    }
}
