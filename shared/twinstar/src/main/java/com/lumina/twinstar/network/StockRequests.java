package com.lumina.twinstar.network;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What the network is to have in stock. Example: iron ingots, 1000 of them, at most 200 at once. The network has 150: 850 are missing, so 200 are
 * ordered, and when those are there the next 200.
 */
public final class StockRequests {
    public static final int MOST = 64;
    private static final int MOST_PLANNING = 8;

    /** One thing that is to be there. */
    public static final class Request {
        public final Key what;
        long target, batch;
        boolean on = true;
        private final Restock restock = new Restock();

        private Request(Key what) {
            this.what = what;
        }

        public long target() {
            return target;
        }

        /** Most that is ordered at once; 0 for no limit. */
        public long batch() {
            return batch;
        }

        public boolean isOn() {
            return on;
        }

        public Restock.State state() {
            return restock.state();
        }

        private long missing(long stock) {
            long need = on ? Math.max(0, target - stock) : 0;
            return batch > 0 ? Math.min(need, batch) : need;
        }
    }

    private final List<Request> all = new ArrayList<>();
    private final Predicate<Key> marks;
    private final Runnable changed;

    /** @param marks what never is in stock, so that it would be ordered without end */
    StockRequests(Predicate<Key> marks, Runnable changed) {
        this.marks = marks;
        this.changed = changed;
    }

    public List<Request> all() {
        return all;
    }

    /** Changes what there is for it, or adds it at the end; nothing when there are too many. */
    public void set(Key what, long target, long batch, boolean on) {
        Request there = all.stream().filter(r -> r.what.equals(what)).findFirst().orElse(null);
        if (there == null) {
            if (all.size() >= MOST || marks.test(what))
                return;
            all.add(there = new Request(what));
        }
        there.target = Math.max(0, target);
        there.batch = Math.max(0, batch);
        there.on = on;
        changed.run();
    }

    public void remove(Key what) {
        all.removeIf(r -> {
            if (!r.what.equals(what))
                return false;
            r.restock.drop();
            return true;
        });
        changed.run();
    }

    /** A few times a second. */
    void tick(NetworkEngine engine, long now) {
        int planning = (int) all.stream().filter(r -> r.restock.isPlanning()).count();
        for (Request r : all) {
            boolean was = r.restock.isPlanning();
            r.restock.tick(engine, r.what, r.missing(engine.amountOf(r.what)), now, planning < MOST_PLANNING);
            if (r.restock.isPlanning() != was)
                planning += was ? -1 : 1;
        }
    }

    @Nullable Data save(Function<Key, Data> write) {
        if (all.isEmpty())
            return null;
        DataList out = new DataList();
        for (Request r : all)
            out.add(new Data().put("what", write.apply(r.what)).putLong("target", r.target).putLong("batch", r.batch).putBoolean("on", r.on));
        return new Data().put("requests", out);
    }

    void load(@Nullable Data saved, Function<Data, @Nullable Key> read) {
        all.forEach(r -> r.restock.drop());
        all.clear();
        if (saved == null)
            return;
        for (Data each : saved.getList("requests")) {
            Key what = read.apply(each.getData("what"));
            if (what == null || all.size() >= MOST)
                continue;
            Request r = new Request(what);
            r.target = each.getLong("target");
            r.batch = each.getLong("batch");
            r.on = each.getBoolean("on");
            all.add(r);
        }
    }
}
