package com.lumina.twinstar.algorithm.execution;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.TestKeys;
import com.lumina.bridge.port.PatternSite;
import com.lumina.twinstar.algorithm.TestGraphs;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.planning.Planner;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DispatchSplitTest {
    private static final class Site implements PatternSite {
        private final long limit;
        private int calls;
        private long got;

        Site(long limit) {
            this.limit = limit;
        }

        public int priority() {
            return 0;
        }

        public boolean isHub() {
            return false;
        }

        public boolean isBusy() {
            return false;
        }

        public long maxRuns(Object pattern, long wanted) {
            return Math.min(limit, wanted);
        }

        public boolean push(Object pattern, List<Map<Key, Long>> inputs) {
            throw new AssertionError("expected fixed inputs");
        }

        public boolean pushFixed(Object pattern, Key[] keys, long[] amounts, long runs) {
            assertEquals(2 * runs, amounts[0]);
            assertEquals(3 * runs, amounts[1]);
            calls++;
            if (limit == 0)
                return false;
            got += runs;
            return true;
        }
    }

    private void dispatch(long count, Site... sites) {
        HubState hub = new HubState();
        KeyIndex index = new KeyIndex();
        index.idOf(TestKeys.item(0));
        index.idOf(TestKeys.item(1));
        TestGraphs graph = new TestGraphs();
        graph.pattern(p -> p.input(0, 2).input(1, 3).output(2, 1).source("pattern"));
        graph.stock(0, 2 * count).stock(1, 3 * count);
        var snap = graph.flush();
        Amount runs = Amount.of(count);
        var plan = Planner.plan(snap, graph.stockSnapshot(), 2, runs, new Overlay(), Deadline.NONE);
        Job job = new Job(1, plan, snap, 0);
        hub.restore(job, 0);
        ExecutionEnv env = new ExecutionEnv(index, null, null, null, p -> List.of(sites),
                List.of(), null, 0, Long.MAX_VALUE, null);
        assertEquals(runs, hub.dispatchEven(job, new Task(0, 1, -1, runs), snap.pattern(0), runs, env, Long.MAX_VALUE));
        assertEquals(Amount.ZERO, job.inventory.get(0));
        assertEquals(Amount.ZERO, job.inventory.get(1));
        assertEquals(job.occupancy(), hub.used());
        assertEquals(runs, hub.requestedAmount(2));
    }

    @Test
    void singleUncappedSiteTakesWholeOrderInOnePush() {
        for (long count : new long[]{1025, 65536, 1048576, 1_000_000_000L, Long.MAX_VALUE / 3}) {
            Site site = new Site(Long.MAX_VALUE);
            dispatch(count, site);
            assertEquals(1, site.calls);
            assertEquals(count, site.got);
        }
    }

    @Test
    void equalBatchSitesSplitEvenly() {
        Site a = new Site(1024), b = new Site(1024);
        dispatch(8192, a, b);
        assertEquals(4096, a.got);
        assertEquals(4096, b.got);
        assertEquals(8, a.calls + b.calls);
    }

    @Test
    void unusedShareGoesToOpenSite() {
        for (int limit = 0; limit <= 1; limit++) {
            Site a = new Site(limit), b = new Site(1024);
            dispatch(8192, a, b);
            assertEquals(1, a.calls);
            assertEquals(limit, a.got);
            assertEquals(8192 - limit, b.got);
        }
    }
}
