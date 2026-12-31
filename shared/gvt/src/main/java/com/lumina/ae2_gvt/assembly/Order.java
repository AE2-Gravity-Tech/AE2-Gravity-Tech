package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.factory.Amounts;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.Contents;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An order for a machine: runs of one recipe, all from copies of the same pattern (or a batch the stock assembly drew). It is kept in the assembly it
 * came through, and any machine that one is built into that has the recipe works on it. Its materials are out of the network from the start, so the
 * order carries them, and what was made until the network has room for it.
 */
public final class Order {
    /** Of the recipe. */
    public final String id;
    /** Where it is kept; it is paid from, and its products go into, that one's network. */
    public final Assembly home;
    /** Runs in one copy of the pattern (a pattern may be a multiple of the recipe), and what a copy uses up. */
    private final long copyRuns;
    private final Map<Key, Long> copyMaterials;
    /** Runs ordered in all, and still to do. */
    long runs, left;
    /** Made or given back, but not in the network yet. */
    final Map<Key, Long> undelivered = new LinkedHashMap<>();

    Order(String id, Assembly home, long copyRuns, Map<Key, Long> copyMaterials) {
        this.id = id;
        this.home = home;
        this.copyRuns = copyRuns;
        this.copyMaterials = copyMaterials;
    }

    boolean sameAs(Order other) {
        return id.equals(other.id) && copyRuns == other.copyRuns && copyMaterials.equals(other.copyMaterials);
    }

    /** Whether all amounts of that many runs can be counted. */
    boolean countable(AssemblyRecipe r, long runs) {
        for (Stack out : r.outputs())
            if (!fits(out.amount(), runs))
                return false;
        for (long amount : copyMaterials.values())
            if (!fits(amount, runs / copyRuns))
                return false;
        for (long amount : r.perRun())
            if (!fits(amount, runs))
                return false;
        return true;
    }

    private static boolean fits(long amount, long times) {
        return amount <= 0 || times <= Long.MAX_VALUE / amount;
    }

    /** Null when no machine has it any more. */
    public @Nullable AssemblyRecipe recipe() {
        return Assemblies.find(id);
    }

    // ── for the controllers ──

    private @Nullable Object worker;
    private long workedAt;

    /** For a controller that begins, or goes on with, a run of this that takes time; false while another one is at it. */
    public boolean claim(Object by, long now) {
        if (worker != null && worker != by && Math.abs(now - workedAt) <= 2)
            return false;
        worker = by;
        workedAt = now;
        return true;
    }

    /** Something made or given back has no room in the network. */
    public boolean isStuck() {
        return !undelivered.isEmpty();
    }

    /** Runs still to do. */
    public long left() {
        return left;
    }

    /** Runs that can be done now: none while something made or given back has no room in the network. */
    public long ready() {
        return undelivered.isEmpty() ? left : 0;
    }

    /** Not ordered by the network but drawn by a stock assembly: ordered work comes first. */
    public boolean isStock() {
        return home instanceof StockAssembly;
    }

    /** That many runs, no more than {@link #ready}, are done: what they made goes into the network, or waits for room in it. */
    public void done(long n, List<Stack> outputs) {
        left -= n;
        for (Stack out : outputs)
            undelivered.merge(out.key(), out.amount() * n, Math::addExact);
        Network network = home.network();
        if (network != null)
            deliver(network.storage());
        home.changed();
    }

    // ── ending it ──

    /** Ends it early: the materials of the runs not done are to go back. */
    void giveUp() {
        giveUp(left);
    }

    void giveUp(long unwanted) {
        copyMaterials.forEach((key, amount) -> {
            long back = materials(amount, left) - materials(amount, left - unwanted);
            if (back > 0)
                undelivered.merge(key, back, Math::addExact);
        });
        left -= unwanted;
        runs -= unwanted;
        home.changed();
    }

    /** Adds the materials it still holds. */
    void addMaterials(Map<Key, Long> to) {
        copyMaterials.forEach((key, amount) -> add(to, key, materials(amount, left)));
    }

    /** Totals of several orders, for show: no more than can be counted. */
    static void add(Map<Key, Long> to, Key key, long amount) {
        if (amount > 0)
            to.merge(key, amount, (a, b) -> a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b);
    }

    private long materials(long inACopy, long runs) {
        return BigInteger.valueOf(inACopy).multiply(BigInteger.valueOf(runs)).divide(BigInteger.valueOf(copyRuns)).longValueExact();
    }

    /** Into the network with what was made, as far as it takes it. */
    void deliver(Contents storage) {
        for (Iterator<Map.Entry<Key, Long>> all = undelivered.entrySet().iterator(); all.hasNext(); ) {
            Map.Entry<Key, Long> each = all.next();
            long rest = each.getValue() - storage.insert(each.getKey(), each.getValue(), false);
            if (rest <= 0)
                all.remove();
            else
                each.setValue(rest);
        }
    }

    boolean finished() {
        return left <= 0 && undelivered.isEmpty();
    }

    // ── saving ──

    Data save() {
        return new Data().putString("recipe", id).putLong("copyRuns", copyRuns).putLong("runs", runs).putLong("left", left).put("materials", list(copyMaterials))
                .put("undelivered", list(undelivered));
    }

    static @Nullable Order load(Assembly home, Data saved) {
        if (saved.getLong("copyRuns") <= 0)
            return null;
        Order order = new Order(saved.getString("recipe"), home, saved.getLong("copyRuns"), read(saved.getList("materials")));
        order.runs = saved.getLong("runs");
        order.left = saved.getLong("left");
        order.undelivered.putAll(read(saved.getList("undelivered")));
        return order;
    }

    private static DataList list(Map<Key, Long> amounts) {
        DataList out = new DataList();
        amounts.forEach((key, amount) -> out.add(Amounts.write(key, amount)));
        return out;
    }

    private static Map<Key, Long> read(DataList saved) {
        Map<Key, Long> out = new LinkedHashMap<>();
        for (Data each : saved) {
            Key key = Hub.items.read(each.getData("key"));
            if (key != null)        // else its mod is gone
                out.merge(key, each.getLong("amount"), Long::sum);
        }
        return out;
    }
}
