package com.lumina.twinstar.theory;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.corelib.util.BigAmountFormat;
import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.model.PatternLocation;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;

/**
 * The whole theory layer for the theory viewer's map: every item some pattern takes or makes and every pattern, with the engine's best route of each item. Sent in
 * {@link Part}s, as a large pack has tens of thousands of patterns.
 */
public record TheoryMap(long version, List<Item> items, List<Recipe> patterns) {
    public static final int RAW = 1, MINED = 2, INFINITE = 4, CANNOT = 8;
    private static final int ITEMS_PER_PART = 1500, PATTERNS_PER_PART = 800;

    /**
     * @param logCost log10 of the cost of one (raw units); +∞ = cannot be made
     * @param best    index in {@link #patterns()} of the engine's route for it, −1 if none
     * @param loop    the engine's policy loop it is in, −1 if none
     */
    public record Item(Key key, int level, double logCost, int flags, int best, int loop) {
        public boolean is(int flag) {
            return (flags & flag) != 0;
        }
    }

    /**
     * A pattern; amounts per run; item numbers index {@link #items()}.
     *
     * @param machine  the one it names; null when it names none
     * @param crafting a recipe of the game, which needs no machine
     */
    public record Recipe(@Nullable Key machine, boolean crafting, List<In> inputs, List<Out> outputs) {
    }

    /** {@code kind}: {@link com.lumina.twinstar.algorithm.model.InputKind} ordinal. */
    public record In(int item, String amount, int kind) {
    }

    /** {@code logCost}: one of the item through this pattern (+∞ for a byproduct or when it cannot run). */
    public record Out(int item, String amount, boolean byproduct, double logCost) {
    }

    /** One share: a slice of the items, then of the patterns. */
    public record Part(long version, int count, int itemTotal, int patternTotal, int itemStart, List<Item> items, int patternStart, List<Recipe> patterns) {
        public Data write(Function<Key, Data> write) {
            DataList all = new DataList(), made = new DataList();
            for (Item i : items)
                all.add(new Data().put("key", write.apply(i.key)).putInt("level", i.level).putDouble("cost", i.logCost).putInt("flags", i.flags).putInt("best", i.best).putInt("loop", i.loop));
            for (Recipe p : patterns) {
                int[] in = new int[p.inputs.size() * 2], out = new int[p.outputs.size() * 2];
                StringBuilder inAmounts = new StringBuilder(), outAmounts = new StringBuilder(), costs = new StringBuilder();
                for (int i = 0; i < p.inputs.size(); i++) {
                    in[2 * i] = p.inputs.get(i).item;
                    in[2 * i + 1] = p.inputs.get(i).kind;
                    inAmounts.append(i == 0 ? "" : "|").append(p.inputs.get(i).amount);
                }
                for (int i = 0; i < p.outputs.size(); i++) {
                    out[2 * i] = p.outputs.get(i).item;
                    out[2 * i + 1] = p.outputs.get(i).byproduct ? 1 : 0;
                    outAmounts.append(i == 0 ? "" : "|").append(p.outputs.get(i).amount);
                    costs.append(i == 0 ? "" : "|").append(p.outputs.get(i).logCost);
                }
                Data one = new Data().putIntArray("in", in).putString("takes", inAmounts.toString()).putIntArray("out", out).putString("makes", outAmounts.toString()).putString("costs", costs.toString()).putBoolean("crafting", p.crafting);
                if (p.machine != null)
                    one.put("machine", write.apply(p.machine));
                made.add(one);
            }
            return new Data().putLong("version", version).putInt("count", count).putInt("itemTotal", itemTotal).putInt("patternTotal", patternTotal).putInt("itemStart", itemStart).put("items", all)
                    .putInt("patternStart", patternStart).put("patterns", made);
        }

        /** What is not in the game here any more has no key. */
        public static Part read(Data in, Function<Data, @Nullable Key> read) {
            List<Item> items = new ArrayList<>();
            for (Data i : in.getList("items"))
                items.add(new Item(read.apply(i.getData("key")), i.getInt("level"), i.getDouble("cost"), i.getInt("flags"), i.getInt("best"), i.getInt("loop")));
            List<Recipe> patterns = new ArrayList<>();
            for (Data p : in.getList("patterns")) {
                int[] takes = p.getIntArray("in"), makes = p.getIntArray("out");
                String[] inAmounts = p.getString("takes").split("\\|", -1), outAmounts = p.getString("makes").split("\\|", -1), costs = p.getString("costs").split("\\|", -1);
                List<In> ins = new ArrayList<>();
                for (int i = 0; 2 * i < takes.length; i++)
                    ins.add(new In(takes[2 * i], inAmounts[i], takes[2 * i + 1]));
                List<Out> outs = new ArrayList<>();
                for (int i = 0; 2 * i < makes.length; i++)
                    outs.add(new Out(makes[2 * i], outAmounts[i], makes[2 * i + 1] == 1, Double.parseDouble(costs[i])));
                patterns.add(new Recipe(p.contains("machine") ? read.apply(p.getData("machine")) : null, p.getBoolean("crafting"), ins, outs));
            }
            return new Part(in.getLong("version"), in.getInt("count"), in.getInt("itemTotal"), in.getInt("patternTotal"), in.getInt("itemStart"), items, in.getInt("patternStart"), patterns);
        }
    }

    // ── on the server: reads the engine's last published layer, never waits for the engine ──

    /** @param keys by the engine's number; null for what is not in the game any more */
    public static List<Part> parts(Snapshot snap, IntFunction<@Nullable Key> keys, Predicate<Key> endless) {
        // only items some pattern takes or makes: the index also has stock-only items and the machines patterns run in, which would stand alone on the map
        boolean[] used = new boolean[snap.itemCount()];
        for (int p = 0; p < snap.patternCount(); p++) {
            Pattern pat = snap.pattern(p);
            if (pat == null)
                continue;
            for (int s = 0; s < pat.inputCount(); s++)
                if (pat.inputItem(s) < used.length)
                    used[pat.inputItem(s)] = true;
            for (int o = 0; o < pat.outputCount(); o++)
                if (pat.outputItem(o) < used.length)
                    used[pat.outputItem(o)] = true;
        }
        int[] itemAt = new int[snap.itemCount()], patternAt = new int[snap.patternCount()];
        List<Integer> ids = new ArrayList<>();
        for (int x = 0; x < itemAt.length; x++) {
            itemAt[x] = used[x] && keys.apply(x) != null ? ids.size() : -1;
            if (itemAt[x] >= 0)
                ids.add(x);
        }
        List<Recipe> patterns = new ArrayList<>();
        for (int p = 0; p < patternAt.length; p++) {
            Pattern pat = snap.pattern(p);
            patternAt[p] = pat == null ? -1 : patterns.size();
            if (pat == null)
                continue;
            Map<Long, BigInteger> in = new LinkedHashMap<>();       // (item, kind) → amount
            for (int s = 0; s < pat.inputCount(); s++) {
                int y = pat.inputItem(s) < itemAt.length ? itemAt[pat.inputItem(s)] : -1;
                if (y >= 0)
                    in.merge((long) y << 8 | pat.inputKind(s).ordinal(), pat.inputAmount(s).bigValue(), BigInteger::add);
            }
            List<In> ins = new ArrayList<>();
            in.forEach((k, v) -> ins.add(new In((int) (k >> 8), text(v), (int) (k & 0xFF))));
            List<Out> outs = new ArrayList<>();
            for (int o = 0; o < pat.outputCount(); o++) {
                int x = pat.outputItem(o), at = x < itemAt.length ? itemAt[x] : -1;
                if (at >= 0)
                    outs.add(new Out(at, text(pat.outputAmount(o).bigValue()), pat.isByproduct(o), pat.isByproduct(o) ? Double.POSITIVE_INFINITY : snap.unitLogCost(p, x)));
            }
            patterns.add(new Recipe(pat.machine >= 0 ? keys.apply(pat.machine) : null, pat.machine < 0 && pat.where != PatternLocation.EXTERNAL_PROCESS, ins, outs));
        }
        List<Item> items = new ArrayList<>();
        for (int x : ids) {
            boolean raw = snap.isRaw(x), mined = snap.isMined(x);
            double cost = snap.logCost(x);
            int best = snap.best(x);
            items.add(new Item(keys.apply(x), snap.level(x), cost, (raw ? RAW : 0) | (mined ? MINED : 0) | (!raw && !mined && cost == Double.POSITIVE_INFINITY ? CANNOT : 0)
                    | (raw && endless.test(keys.apply(x)) ? INFINITE : 0), best >= 0 && best < patternAt.length ? patternAt[best] : -1, snap.scc(x)));
        }
        int count = Math.max(1, Math.max((items.size() + ITEMS_PER_PART - 1) / ITEMS_PER_PART, (patterns.size() + PATTERNS_PER_PART - 1) / PATTERNS_PER_PART));
        List<Part> parts = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            int i0 = Math.min(items.size(), k * ITEMS_PER_PART), p0 = Math.min(patterns.size(), k * PATTERNS_PER_PART);
            parts.add(new Part(snap.version(), count, items.size(), patterns.size(), i0, items.subList(i0, Math.min(items.size(), i0 + ITEMS_PER_PART)), p0,
                    patterns.subList(p0, Math.min(patterns.size(), p0 + PATTERNS_PER_PART))));
        }
        return parts;
    }

    /** Digits up to a long, unit form beyond. */
    private static String text(BigInteger v) {
        return v.signum() <= 0 ? "" : BigAmountFormat.fitsLong(v) ? v.toString() : BigAmountFormat.unitForm(v);
    }
}
