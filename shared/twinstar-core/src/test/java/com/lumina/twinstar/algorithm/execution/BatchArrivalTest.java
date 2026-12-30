package com.lumina.twinstar.algorithm.execution;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.TestKeys;
import com.lumina.bridge.port.PatternSite;
import com.lumina.twinstar.algorithm.TestGraphs;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.model.PatternLocation;
import com.lumina.twinstar.algorithm.model.Rational;
import com.lumina.twinstar.algorithm.planning.Planner;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BatchArrivalTest {
    private final HubState hub = new HubState();
    private final KeyIndex index = new KeyIndex();
    private final Site upstream = new Site();
    private final Site buffer = new Site();
    private final List<String> log = new ArrayList<>();
    private List<PatternSite> downstream = List.of(buffer);
    private Amount parallel;
    private double energy = 100;
    private int ticks;

    private static final class Site implements PatternSite {
        boolean gather = true;
        final List<Long> pushes = new ArrayList<>();

        public boolean prefersFullBatch(Object pattern) { return gather; }
        public boolean isHub() { return false; }
        public boolean isBusy() { return false; }
        public int priority() { return 0; }
        public long maxRuns(Object pattern, long wanted) { return wanted; }

        public boolean push(Object pattern, List<Map<Key, Long>> inputs) {
            throw new AssertionError("expected fixed inputs");
        }

        public boolean pushFixed(Object pattern, Key[] keys, long[] amounts, long runs) {
            assertEquals(runs, amounts[0]);
            pushes.add(runs);
            return true;
        }
    }

    private Job start() {
        return start(8);
    }

    private Job start(int count) {
        for (int i = 0; i <= 2; i++)
            index.idOf(TestKeys.item(i));
        TestGraphs g = new TestGraphs();
        g.pattern(b -> b.input(0, 1).output(1, 1).where(PatternLocation.EXTERNAL_PROCESS).source("a"));
        g.pattern(b -> b.input(1, 1).output(2, 1).energyPerRun(Rational.of(Amount.ONE))
                .where(PatternLocation.EXTERNAL_PROCESS).source("b"));
        g.stock(0, count);
        var snap = g.flush();
        var plan = Planner.plan(snap, g.stockSnapshot(), 2, Amount.of(count), new Overlay(), Deadline.NONE);
        Job job = new Job(1, plan, snap, 0);
        hub.restore(job, 0);
        hub.setDebugLog(log::add);
        tick(0);
        assertEquals(List.of((long) count), upstream.pushes);
        log.clear();
        return job;
    }

    private void tick(int arriving) {
        if (arriving > 0)
            assertEquals(Amount.of(arriving), hub.onInsert(1, Amount.of(arriving), ticks));
        hub.hubTick(new ExecutionEnv(index, null, (amount, simulate) -> {
            double given = Math.min(energy, amount);
            if (!simulate)
                energy -= given;
            return given;
        }, null, p -> p.equals("a") ? List.of(upstream) : downstream,
                List.of(), parallel, ++ticks, 1_000_000_000L, null));
    }

    @Test
    void largeOrderStartsFullOnFourthArrivalWithoutDiagnostics() {
        start(65536);
        hub.setDebugLog(null);
        energy = 65536;
        tick(1);
        tick(1023);
        tick(32768);
        assertTrue(buffer.pushes.isEmpty());
        tick(31744);
        assertEquals(List.of(65536L), buffer.pushes);
        assertEquals(0, energy);
        assertTrue(log.isEmpty());
    }

    @Test
    void insufficientOutstandingWorkDoesNotDelayFirstPush() {
        Job job = start();
        job.outstanding.sub(1, Amount.ONE);
        tick(1);
        assertEquals(List.of(1L), buffer.pushes);
        assertTrue(log.stream().anyMatch(s -> s.contains("reason=MATERIALS")));
    }

    @Test
    void combinesPartialReturnsWithoutChargingOrReservingEarly() {
        Job job = start();
        tick(1);
        tick(3);
        assertTrue(buffer.pushes.isEmpty());
        assertEquals(100, energy);
        assertEquals(Amount.of(4), job.inventory.get(1));
        assertTrue(log.stream().anyMatch(s -> s.contains("reason=GATHERING")));
        tick(4);
        assertEquals(List.of(8L), buffer.pushes);
        assertEquals(92, energy);
        assertEquals(Amount.ZERO, job.inventory.get(1));
        assertEquals(Amount.of(8), hub.requestedAmount(2));
        assertTrue(log.stream().anyMatch(s -> s.contains("siteCalls=1") && s.contains("accepted=8 reason=COMPLETE")));
    }

    @Test
    void stopsAtFirstStallAndDoesNotRestart() {
        start();
        tick(1);
        tick(0);
        tick(2);
        assertEquals(List.of(1L, 2L), buffer.pushes);
    }

    @Test
    void releasesAfterThreeTicksEvenWithMoreComing() {
        start();
        for (int i = 0; i < 4; i++)
            tick(1);
        assertEquals(List.of(4L), buffer.pushes);
    }

    @Test
    void completeOrderStartsImmediately() {
        start();
        tick(8);
        assertEquals(List.of(8L), buffer.pushes);
    }

    @Test
    void noDelayForOrdinarySites() {
        start();
        buffer.gather = false;
        tick(2);
        assertEquals(List.of(2L), buffer.pushes);
    }

    @Test
    void multipleProvidersKeepTheirSplit() {
        start();
        Site other = new Site();
        downstream = List.of(buffer, other);
        tick(4);
        assertEquals(List.of(2L), buffer.pushes);
        assertEquals(List.of(2L), other.pushes);
    }

    @Test
    void limitedPowerIsReportedAndChargedExactlyOnce() {
        start();
        energy = 2;
        tick(8);
        assertEquals(List.of(2L), buffer.pushes);
        assertEquals(0, energy);
        assertTrue(log.stream().anyMatch(s -> s.contains("afterEnergy=2") && s.contains("reason=ENERGY")));
    }

    @Test
    void limitedParallelismDoesNotWait() {
        start();
        parallel = Amount.of(2);
        tick(4);
        assertEquals(List.of(2L), buffer.pushes);
        assertTrue(log.stream().anyMatch(s -> s.contains("reason=PARALLEL")));
    }
}
