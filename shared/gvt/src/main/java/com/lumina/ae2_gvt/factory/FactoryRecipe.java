package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.assembly.AssemblyRecipe;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.Contents;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a gravity factory does: things in, in any slots; things out.
 *
 * @param catalysts have to be there and are not used up; one of each is enough for any number of runs
 * @param time      in ticks
 * @param energy    FE of a run; {@code gravitons} and {@code antigravitons} as that, out of the ME network when it is done
 */
public record FactoryRecipe(String id, List<Part> inputs, List<Part> catalysts, List<Stack> outputs, int time, long energy, long gravitons, long antigravitons) implements AssemblyRecipe {
    /** So many of an item, or of any of a group. */
    public static final class Part {
        final String name;
        final long count;
        private @Nullable Key exact;
        /** the fluids that serve; null for items */
        private @Nullable List<Key> fluids;
        private final String[] names;
        /** asked often, of a few things; the groups are the same as long as the recipes are */
        private final Map<Key, Boolean> known = new HashMap<>();

        Part(String name, long count) {
            this.name = name;
            this.count = count;
            names = name.split("\\|");
        }

        public boolean is(Key key) {
            if (exact != null || fluids != null)
                return exact != null ? exact.equals(key) : fluids.contains(key);
            return known.computeIfAbsent(key, k -> {
                for (String each : names)
                    if (Hub.items.matches(k, each))
                        return true;
                return false;
            });
        }

        /** Of just this one. */
        private Part(Key key, long count) {
            this(key.id(), count);
            exact = key;
        }

        public long count() {
            return count;
        }

        /** All that it may be. */
        public List<Key> options() {
            if (exact != null || fluids != null)
                return exact != null ? List.of(exact) : fluids;
            java.util.Set<Key> out = new LinkedHashSet<>();
            for (String each : names)
                out.addAll(Hub.items.all(each));
            return List.copyOf(out);
        }

        private static List<Part> read(Iterable<Data> list) {
            List<Part> out = new ArrayList<>();
            for (Data in : list) {
                Part part = new Part(in.contains("tag") ? "#" + in.getString("tag") : in.getString(in.contains("fluid") ? "fluid" : "item"), Math.max(1, in.getLong("count")));
                if (in.contains("fluid"))
                    part.fluids = Hub.items.fluids(part.name);
                out.add(part);
            }
            return out;
        }
    }

    /** Gravitons, as AE2 writes what is no item. */
    private static @Nullable Key matter(Data in) {
        return Hub.items.named(GravityTech.ID + ":" + in.getString("id"));
    }

    /** Null when it makes something that is not in this game. */
    public static @Nullable FactoryRecipe read(Data in) {
        List<Stack> outputs = new ArrayList<>();
        for (Data out : in.getList("results")) {
            boolean matter = out.contains("#");
            List<Key> fluids = out.getBoolean("fluid") ? Hub.items.fluids(out.getString("id")) : List.of();
            Key key = !fluids.isEmpty() ? fluids.get(0) : matter ? matter(out) : Hub.items.named(out.getString("id"));
            if (key == null)
                return null;
            outputs.add(new Stack(key, Math.max(1, out.getLong(matter ? "#" : "count"))));
        }
        List<Part> inputs = Part.read(in.getList("ingredients"));
        for (Data matter : in.getList("keys")) {
            Key key = matter.contains("key") ? Hub.items.read(matter.getData("key")) : matter(matter);
            if (key == null)
                return null;
            inputs.add(new Part(key, Math.max(1, matter.getLong("#"))));
        }
        return outputs.isEmpty() || inputs.isEmpty() ? null : new FactoryRecipe(in.getString("id"), inputs, Part.read(in.getList("catalysts")), outputs,
                Math.max(1, in.getInt("time")), in.getLong("energy"), in.getLong("gravitons"), in.getLong("antigravitons"));
    }

    /** What so many runs use up of these; null when they are not enough. Each part takes of the first things that serve. */
    @Override
    public @Nullable Map<Key, Long> take(Map<Key, Long> have, long runs) {
        Map<Key, Long> left = new LinkedHashMap<>(have), used = new LinkedHashMap<>();
        for (Part catalyst : catalysts) {
            Key there = null;
            for (Map.Entry<Key, Long> each : left.entrySet())
                if (there == null && each.getValue() > 0 && catalyst.is(each.getKey()))
                    there = each.getKey();
            if (there == null)
                return null;
            left.merge(there, -1L, Long::sum);
        }
        for (Part part : inputs) {
            if (runs > Long.MAX_VALUE / part.count)
                return null;
            long need = part.count * runs;
            for (Map.Entry<Key, Long> each : left.entrySet()) {
                if (need == 0)
                    break;
                long n = each.getValue() <= 0 || !part.is(each.getKey()) ? 0 : Math.min(need, each.getValue());
                if (n > 0) {
                    each.setValue(each.getValue() - n);
                    used.merge(each.getKey(), n, Long::sum);
                    need -= n;
                }
            }
            if (need > 0)
                return null;
        }
        return used;
    }

    /** The runs, up to {@code limit}, that these are enough for. */
    @Override
    public long most(Map<Key, Long> have, long limit) {
        // each run uses something up, so there are no more of them than things
        long things = 0;
        for (long amount : have.values())
            things = amount > Long.MAX_VALUE - things ? Long.MAX_VALUE : things + amount;
        long low = 0, high = Math.min(limit, things);
        if (high <= 0 || take(have, 1) == null)
            return 0;
        for (low = 1; low < high; ) {
            long middle = low + (high - low + 1) / 2;
            if (take(have, middle) != null)
                low = middle;
            else
                high = middle - 1;
        }
        return low;
    }

    /** Whether it has any use for it. */
    @Override
    public boolean takes(Key key) {
        return inputs.stream().anyMatch(p -> p.is(key)) || catalysts.stream().anyMatch(p -> p.is(key));
    }

    /** The runs that make just what a pattern says; by-products may be left out of it. 0 when it says something else. */
    public long runsFor(List<Stack> wanted) {
        Map<Key, Long> made = new HashMap<>(), asked = new LinkedHashMap<>();
        outputs.forEach(out -> made.merge(out.key(), out.amount(), Long::sum));
        wanted.forEach(out -> asked.merge(out.key(), out.amount(), Long::sum));
        long runs = 0;
        for (Map.Entry<Key, Long> each : asked.entrySet()) {
            long once = made.getOrDefault(each.getKey(), 0L);
            if (once == 0 || each.getValue() % once != 0 || runs != 0 && runs != each.getValue() / once)
                return 0;
            runs = each.getValue() / once;
        }
        return runs;
    }

    /**
     * The runs that make what a pattern says out of just what is sent for it; 0 when it is not this recipe.
     *
     * @param present what may serve as a catalyst that is not sent along; null: all of them are there
     */
    long runs(List<Stack> wanted, Map<Key, Long> sent, @Nullable Map<Key, Long> present) {
        long runs = runsFor(wanted);
        return runs > 0 && uses(sent, runs, present) != null ? runs : 0;
    }

    /** What so many runs use up of what is sent for them; null when that is not just what they need. */
    public @Nullable Map<Key, Long> uses(Map<Key, Long> sent, long runs, @Nullable Map<Key, Long> present) {
        Map<Key, Long> used = (present == null ? without() : this).take(present == null ? sent : with(sent, present), runs);
        if (sent.isEmpty() || used == null)
            return null;
        // nothing may be left over but catalysts, and nothing that is only there may be used up
        for (Map.Entry<Key, Long> each : sent.entrySet())
            if (used.getOrDefault(each.getKey(), 0L) < each.getValue() && catalysts.stream().noneMatch(c -> c.is(each.getKey())))
                return null;
        for (Map.Entry<Key, Long> each : used.entrySet())
            if (each.getValue() > sent.getOrDefault(each.getKey(), 0L))
                return null;
        return used;
    }

    /** Its catalysts that a network has. */
    Map<Key, Long> present(Contents network) {
        Map<Key, Long> out = new LinkedHashMap<>();
        if (!catalysts.isEmpty())
            network.forEach((key, amount) -> {
                if (amount > 0 && catalysts.stream().anyMatch(c -> c.is(key)))
                    out.put(key, 1L);
            });
        return out;
    }

    @Override
    public Set<Key> uses(Map<Key, Long> have) {
        Map<Key, Long> used = take(have, 1);
        Set<Key> out = new LinkedHashSet<>(used == null ? Set.of() : used.keySet());
        for (Key key : have.keySet())
            if (catalysts.stream().anyMatch(c -> c.is(key)))
                out.add(key);
        return out;
    }

    @Override
    public long[] perRun() {
        return new long[]{energy, gravitons, antigravitons};
    }

    @Override
    public int circuit() {
        return FactoryRecipes.circuit(id);
    }

    /** Things that go into a run, however many of each. */
    public long materials() {
        return inputs.stream().mapToLong(part -> part.count).sum();
    }

    /** The same without its catalysts. */
    FactoryRecipe without() {
        return catalysts.isEmpty() ? this : new FactoryRecipe(id, inputs, List.of(), outputs, time, energy, gravitons, antigravitons);
    }

    private Map<Key, Long> with(Map<Key, Long> sent, Map<Key, Long> present) {
        Map<Key, Long> out = new LinkedHashMap<>(sent);
        for (Part catalyst : catalysts)
            for (Key key : present.keySet())
                if (catalyst.is(key))
                    out.merge(key, 1L, Long::sum);
        return out;
    }
}
