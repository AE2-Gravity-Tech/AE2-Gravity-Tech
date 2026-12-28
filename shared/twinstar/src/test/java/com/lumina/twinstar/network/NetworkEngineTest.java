package com.lumina.twinstar.network;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.NamedKeys;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.network.Refusal;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.PatternSite;
import com.lumina.bridge.port.PatternSites;
import com.lumina.bridge.port.Power;
import com.lumina.twinstar.algorithm.model.Amount;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A network of maps: a machine takes 2 ore for 3 ingots and gives nothing back by itself. */
class NetworkEngineTest {
    private static final Key ORE = NamedKeys.item("ore"), INGOT = NamedKeys.item("ingot"), PLATE = NamedKeys.item("plate");

    private final Map<Key, Long> stored = new HashMap<>(Map.of(ORE, 10L));
    private long room = Long.MAX_VALUE;
    private final Net net = new Net();
    private final NetworkEngine engine = new NetworkEngine(net);

    private record Written(String name, Kind kind, List<Input> inputs, List<Stack> outputs) implements NetworkPattern {
        @Override
        public Object source() {
            return name;
        }
    }

    private static Written pattern(NetworkPattern.Kind kind, Key in, long n, Key out, long m) {
        return new Written(in + ">" + out, kind, List.of(new NetworkPattern.Input(List.of(new NetworkPattern.Stack(in, n)), null, 1)), List.of(new NetworkPattern.Stack(out, m)));
    }

    private final class Net implements Network {
        private List<Offer> offers = List.of(new Offer(pattern(NetworkPattern.Kind.PROCESSING, ORE, 2, INGOT, 3), 0, false));

        public List<Offer> patterns() { return offers; }

        public PatternSites sites() {
            return p -> List.of(new PatternSite() {
                public int priority() { return 0; }
                public boolean isBusy() { return false; }
                public boolean isHub() { return offers.stream().anyMatch(o -> o.inHub() && o.pattern().source().equals(p)); }
                public boolean push(Object pattern, List<Map<Key, Long>> inputs) { return true; }
                public boolean equals(Object o) { return o != null && o.getClass() == getClass(); }
                public int hashCode() { return 1; }
            });
        }

        private final Contents storage = new Contents() {
            public void forEach(BiConsumer<Key, Long> each) { stored.forEach(each); }

            public long insert(Key key, long amount, boolean simulate) {
                long n = Math.min(room, amount);
                room -= n;
                stored.merge(key, n, Long::sum);
                return n;
            }

            public long extract(Key key, long amount, boolean simulate) {
                long n = Math.min(amount, stored.getOrDefault(key, 0L));
                if (!simulate)
                    stored.merge(key, -n, Long::sum);
                return n;
            }
        };

        public Contents storage() { return storage; }
        public Power power() { return (amount, simulate) -> amount; }
        public boolean isActive(NetworkHost host) { return true; }
        public Data writeKey(Key key) { return new Data().putString("id", key.id()); }
        public Key readKey(Data data) { return NamedKeys.item(data.getString("id")); }
        public Data writePattern(Object source) { return new Data().putString("name", (String) source); }
        public Object readPattern(Data data) { return data.getString("name"); }
    }

    private static final class Hub implements NetworkHost {
        Data parked;
        BigInteger capacity;

        public BigInteger parallelism() { return null; }
        public BigInteger capacity() { return capacity; }
        public boolean isActive() { return true; }
        public void park(Data jobs) { parked = jobs; }

        public Data takeParked() {
            Data jobs = parked;
            parked = null;
            return jobs;
        }

        public void changed() { }
    }

    private Started order(Key what, long amount) throws Exception {
        return engine.start(engine.plan(what, Amount.of(amount), false).get(), null);
    }

    private void ticks(int n) {
        for (int i = 0; i < n; i++)
            engine.tick();
    }

    @Test
    void withoutAHubNothingStarts() throws Exception {
        assertEquals(Refusal.NO_HUB, order(INGOT, 3).refusal());
    }

    @Test
    void moreThanTheBlackHoleHoldsIsRefused() throws Exception {
        Hub hub = new Hub();
        hub.capacity = BigInteger.ONE;
        engine.added(hub);
        assertEquals(Refusal.TOO_BIG, order(INGOT, 9).refusal());
        assertEquals(10, stored.get(ORE));
    }

    @Test
    void theFirstHubHasTheJobsAndASecondKeepsItsOwn() throws Exception {
        Hub first = new Hub(), second = new Hub();
        engine.added(first);
        assertNotNull(order(INGOT, 3).job());
        ticks(3);
        Data others = new Data().putString("jobs", "of another network");
        second.parked = others;
        engine.added(second);
        assertEquals(others, second.parked);
        assertNull(engine.jobsOf(second));
        assertNotNull(engine.jobsOf(first));
        engine.removed(second);
        assertEquals(1, engine.jobs().size());
        assertEquals(others, second.parked);
        // the first one leaves with its job, and brings it to another network
        engine.removed(first);
        assertTrue(engine.jobs().isEmpty());
        NetworkEngine next = new NetworkEngine(net);
        next.added(first);
        next.tick();
        assertEquals(1, next.jobs().size());
        assertEquals(3, next.insert(INGOT, 5, true));
        assertEquals(3, next.insert(INGOT, 5, false));
        next.tick();
        assertTrue(next.jobs().isEmpty());
        assertEquals(3, stored.get(INGOT));
        assertEquals(8, stored.get(ORE));
    }

    @Test
    void aBrokenHubGivesBackWhatItsJobsHold() throws Exception {
        Hub hub = new Hub();
        engine.added(hub);
        assertNotNull(order(INGOT, 6).job());       // 4 ore, not sent to the machine yet
        assertEquals(6, stored.get(ORE));
        room = 1;
        Map<Key, Amount> rest = new HashMap<>();
        engine.broken(hub, rest::put);
        assertEquals(7, stored.get(ORE));
        assertEquals(Map.of(ORE, Amount.of(3)), rest);
        assertTrue(engine.jobs().isEmpty());
    }

    @Test
    void aHubMakesOnlyRecipesOfTheGame() throws Exception {
        net.offers = List.of(new Network.Offer(pattern(NetworkPattern.Kind.PROCESSING, ORE, 1, INGOT, 64), 0, true),
                new Network.Offer(pattern(NetworkPattern.Kind.RECIPE, ORE, 1, PLATE, 2), 0, true));
        engine.added(new Hub());
        assertEquals(Refusal.INCOMPLETE, order(INGOT, 1).refusal());
        assertNotNull(order(PLATE, 4).job());
        // the engine paces itself by the clock, not by ticks
        for (int i = 0; i < 100 && !engine.jobs().isEmpty(); i++) {
            engine.tick();
            Thread.sleep(20);
        }
        assertEquals(4, stored.get(PLATE));
        assertEquals(8, stored.get(ORE));
    }

    @Test
    void anOrderAndItsJobAsScreensShowThem() throws Exception {
        engine.added(new Hub());
        Planned plan = engine.order(INGOT, 6, false).get();
        Map<Key, Long> used = new HashMap<>(), made = new HashMap<>(), missing = new HashMap<>();
        plan.used(used::put);
        plan.made(made::put);
        plan.missing(missing::put);
        assertEquals(Map.of(ORE, 4L), used);
        assertEquals(Map.of(INGOT, 6L), made);
        assertEquals(Map.of(), missing);
        assertEquals(Map.of("ITEM:ore>ITEM:ingot", 2L), plan.runs());
        NetworkJob job = engine.submit(plan, null, false).job();
        assertEquals(List.of(job), engine.jobs());
        assertEquals(6, job.total());
        assertEquals(6, job.left());
        for (int i = 0; i < 100 && engine.requested(INGOT) < 6; i++) {
            engine.tick();
            Thread.sleep(20);
        }
        engine.insert(INGOT, 4, false);
        engine.tick();
        assertEquals(2, job.left());
        Map<Key, List<Long>> lines = new HashMap<>();
        job.status((key, stored, active, pending) -> lines.put(key, List.of(active, pending)));
        assertEquals(List.of(2L, 0L), lines.get(INGOT));
        job.cancel();
        assertTrue(engine.jobs().isEmpty());

        // more than there is material for: refused, unless it may wait
        Planned large = engine.order(INGOT, 60, false).get();
        large.missing(missing::put);
        assertEquals(Map.of(ORE, 34L), missing);
        assertEquals(Refusal.INCOMPLETE, engine.submit(large, null, false).refusal());
        assertNotNull(engine.submit(large, null, true).job());
    }
}
