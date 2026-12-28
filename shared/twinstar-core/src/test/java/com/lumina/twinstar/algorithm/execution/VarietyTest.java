package com.lumina.twinstar.algorithm.execution;

import com.lumina.bridge.Face;
import com.lumina.bridge.Place;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.NumberedKeys;
import com.lumina.twinstar.algorithm.TestGraphs;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.planning.Planner;
import com.lumina.twinstar.api.IMachine;
import com.lumina.bridge.port.MachineStorage;
import com.lumina.bridge.port.World;
import com.lumina.bridge.port.WorldActions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** A furnace and a macerator that share one name, as all of GregTech's machines do on 1.7.10: only the number tells them apart. */
class VarietyTest {
    private static final Key ORE = NumberedKeys.item("minecraft:iron_ore", 0), DUST = NumberedKeys.item("gregtech:dust", 32);
    private static final Key FURNACE = NumberedKeys.item("gregtech:machines", 100), MACERATOR = NumberedKeys.item("gregtech:machines", 300);
    private static final Pos FURNACE_AT = Pos.of(0, 64, 0), MACERATOR_AT = Pos.of(20, 64, 0);

    private final Map<Pos, Key> blocks = new HashMap<>(Map.of(FURNACE_AT, FURNACE, MACERATOR_AT, MACERATOR));
    private final Map<Pos, Long> fed = new HashMap<>();
    private final World world = new Place2();

    @Test
    void materialsGoOnlyToTheMachineWithTheRightNumber() {
        assertEquals(FURNACE.id(), MACERATOR.id());
        assertNotEquals(FURNACE.variety(), MACERATOR.variety());
        KeyIndex index = new KeyIndex();
        int ore = index.idOf(ORE), dust = index.idOf(DUST), macerator = index.idOf(MACERATOR);
        TestGraphs graph = new TestGraphs();
        graph.stock(ore, 8);
        graph.pattern(b -> b.input(ore, 1).output(dust, 1).machine(macerator));
        var snap = graph.flush();
        var plan = Planner.plan(snap, graph.stockSnapshot(), dust, Amount.of(8), new Overlay(), Deadline.NONE);
        Map<Key, Long> network = new HashMap<>(Map.of(ORE, 8L));
        ExecutionEnv env = new ExecutionEnv(index, new Network(network), (amount, simulate) -> amount, null, p -> List.of(),
                List.of(new Machine(world, FURNACE_AT), new Machine(world, MACERATOR_AT)), null, 0, 1_000_000_000L, null);
        HubState hub = new HubState();
        hub.submit(plan, snap, env);
        for (int i = 0; i < 5; i++)
            hub.hubTick(env);
        assertEquals(Map.of(MACERATOR_AT, 8L), fed);
    }

    @Test
    void subMachinesAreFoundByNumber() {
        Pos altar = Pos.of(50, 64, 50), right = altar.offset(1, 0, 0), wrong = altar.offset(-1, 0, 0);
        blocks.put(altar, FURNACE);
        blocks.put(right, NumberedKeys.item("mod:pedestal", 1));
        blocks.put(wrong, NumberedKeys.item("mod:pedestal", 2));
        assertEquals(List.of(right), SubMachines.find(world, altar, 3, List.of("mod:pedestal@1"), List.of()));
    }

    private record Network(Map<Key, Long> held) implements Stock {
        public Amount insert(Key key, Amount amount) {
            held.merge(key, amount.saturatedLong(), Long::sum);
            return amount;
        }

        public Amount extract(Key key, Amount amount) {
            long n = Math.min(held.getOrDefault(key, 0L), amount.saturatedLong());
            held.merge(key, -n, Long::sum);
            return Amount.of(n);
        }

        public boolean isInfinite(Key key) {
            return false;
        }
    }

    private final class Place2 implements World {
        /** Takes everything and makes nothing; what is not asked about here is "none". */
        private final MachineStorage storage = idle(MachineStorage.class);
        private final WorldActions actions = idle(WorldActions.class);

        private <T> T idle(Class<T> type) {
            return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, method, args) -> {
                switch (method.getName()) {
                    case "hasItemStorage":
                        return true;
                    case "room":
                        return args[3];
                    case "insert":
                        fed.merge((Pos) args[0], (Long) args[3], Long::sum);
                        return args[3];
                    default:
                        Class<?> r = method.getReturnType();
                        return r == long.class ? (Object) 0L : r == boolean.class ? (Object) false : r == String.class ? "" : null;
                }
            }));
        }

        public MachineStorage storage() { return storage; }
        public WorldActions actions() { return actions; }
        public boolean isLoaded(Pos pos) { return true; }
        public long getGameTime() { return 0; }
        public int signalAt(Pos pos) { return 0; }
        public boolean isWorking(Pos pos) { return false; }
        public boolean hasTag(Key key, String tag) { return false; }
        public String blockVariety(Pos pos) { return blocks.containsKey(pos) ? blocks.get(pos).variety() : null; }
        public String blockId(Pos pos) { return blocks.containsKey(pos) ? blocks.get(pos).id() : ""; }
        public Place place(Pos pos) { return new Place("test", pos); }
    }

    private record Machine(World world, Pos at) implements IMachine {
        public Key getMachine() { return null; }
        public boolean isBlocking() { return false; }
        public InsertMode getInsertMode() { return InsertMode.DEFAULT; }
        public World getMachineWorld() { return world; }
        public Pos getMachinePos() { return at; }
        public Face getMachineFace() { return Face.UP; }
        public boolean isAccessActive() { return true; }
    }
}
