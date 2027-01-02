package com.lumina.twinstar.theory;

import com.lumina.bridge.data.Data;
import com.lumina.twinstar.metrics.TheoryReport;

/**
 * The theory layer's state: its version and size, whether the engine has caught up with every change, and what it takes of memory and time.
 *
 * @param loops  both kinds: the engine's policy loops and the loops that make items mined
 * @param queued what waits for a worker, of all networks
 */
public record TheoryStatus(long version, int items, int patterns, int loops, boolean upToDate, int queued, TheoryReport report) {
    public static final TheoryStatus NONE = new TheoryStatus(-1, 0, 0, 0, false, 0, TheoryReport.NONE);

    public Data write() {
        TheoryReport r = report;
        return new Data().putLong("version", version).putInt("items", items).putInt("patterns", patterns).putInt("loops", loops).putBoolean("upToDate", upToDate).putInt("queued", queued)
                .putBoolean("measured", r.memoryReady()).putInt("policyLoops", r.loops()).putLong("patternBytes", r.patternBytes()).putLong("itemBytes", r.itemBytes()).putLong("bomBytes", r.bomBytes())
                .putLong("otherBytes", r.otherBytes()).putLong("flushes", r.flushes()).putLong("rebuilds", r.rebuilds()).putLong("lastFlush", r.lastFlushNanos()).putBoolean("lastRebuilt", r.lastRebuilt())
                .putLong("lastRebuild", r.lastRebuildNanos()).putLong("slowest", r.incrMaxNanos()).putLong("alloc", r.lastFlushAlloc()).putInt("plans", r.plans()).putLong("lastPlan", r.lastPlanNanos())
                .putLong("longestPlan", r.maxPlanNanos()).putInt("soft", r.softHits()).putInt("hard", r.hardHits()).putInt("growth", r.growthPermille());
    }

    public static TheoryStatus read(Data in) {
        int items = in.getInt("items"), patterns = in.getInt("patterns");
        return new TheoryStatus(in.getLong("version"), items, patterns, in.getInt("loops"), in.getBoolean("upToDate"), in.getInt("queued"),
                new TheoryReport(in.getBoolean("measured"), items, patterns, in.getInt("policyLoops"), in.getLong("patternBytes"), in.getLong("itemBytes"), in.getLong("bomBytes"), in.getLong("otherBytes"),
                        in.getLong("flushes"), in.getLong("rebuilds"), in.getLong("lastFlush"), in.getBoolean("lastRebuilt"), in.getLong("lastRebuild"), in.getLong("slowest"), in.getLong("alloc"),
                        in.getInt("plans"), in.getLong("lastPlan"), in.getLong("longestPlan"), in.getInt("soft"), in.getInt("hard"), in.getInt("growth")));
    }
}
