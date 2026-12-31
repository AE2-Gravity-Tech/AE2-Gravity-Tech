package com.lumina.ae2_gvt.elevator;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.assembly.AssemblyRecipe;
import com.lumina.ae2_gvt.assembly.AssemblyRecipes;
import com.lumina.ae2_gvt.elevator.Minerals.Mineral;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Platform;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.Contents;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** What the space elevator does: a file of the kind "space_mining" for each kind of probe, times the {@link Minerals} it is good for. Server thread only. */
public final class Mining implements AssemblyRecipes {
    static final Mining ALL = new Mining();
    private static final int PROBES = 16, ROCKS = 64;
    private static Platform platform;

    private List<Data> readFrom;
    private List<Mineral> minerals = List.of();
    private Map<String, Run> byId = Map.of();

    private Mining() {
    }

    static void start(Platform platform) {
        Mining.platform = platform;
        com.lumina.bridge.recipe.Synced.add("mining", Mining::tell, Mining::told);
    }

    /**
     * One kind of probe on one mineral: so many probes, and rock of what it grows in, for the mineral and more of the rock.
     *
     * @param breaks  the chance of each probe; the others come back
     * @param circuit 0 when that probe finds nothing else in that rock
     */
    record Run(String id, Key probe, int probes, int rocks, double breaks, int level, int amount, int rockAmount, int time, long energy, Mineral mineral, int circuit) implements AssemblyRecipe {
        /** The probes that come back are extra: how many is not known before. */
        @Override
        public List<Stack> outputs() {
            Stack found = new Stack(mineral.block(), amount);
            return rockAmount > 0 ? List.of(found, new Stack(mineral.rock(), rockAmount)) : List.of(found);
        }

        List<Stack> made(Random random) {
            List<Stack> out = new ArrayList<>(outputs());
            int whole = 0;
            for (int i = 0; i < probes; i++)
                if (random.nextDouble() >= breaks)
                    whole++;
            if (whole > 0)
                out.add(new Stack(probe, whole));
            return out;
        }

        /** The runs that make just these, 0 if none do; the rock may be left out. */
        private long runsFor(Map<Key, Long> wanted) {
            Long found = wanted.get(mineral.block()), rock = wanted.get(mineral.rock());
            if (found == null || found % amount != 0 || wanted.size() > (rock == null ? 1 : 2))
                return 0;
            long runs = found / amount;
            return rock == null || rockAmount > 0 && rock % rockAmount == 0 && rock / rockAmount == runs ? runs : 0;
        }

        @Override
        public long most(Map<Key, Long> have, long limit) {
            return Math.max(0, Math.min(limit, Math.min(have.getOrDefault(probe, 0L) / probes, have.getOrDefault(mineral.rock(), 0L) / rocks)));
        }

        @Override
        public @Nullable Map<Key, Long> take(Map<Key, Long> have, long runs) {
            if (runs > most(have, runs))
                return null;
            Map<Key, Long> used = new LinkedHashMap<>();
            used.put(probe, probes * runs);
            used.put(mineral.rock(), rocks * runs);
            return used;
        }

        @Override
        public boolean takes(Key key) {
            return key.equals(probe) || key.equals(mineral.rock());
        }

        @Override
        public Set<Key> uses(Map<Key, Long> have) {
            return most(have, 1) > 0 ? Set.of(probe, mineral.rock()) : Set.of();
        }
    }

    /** One of them as a server tells its players: only it knows the ores of its world. */
    public record Known(String id, Stack probe, Stack rock, List<Stack> made, double breaks, int time, long energy, int circuit) {
    }

    private static volatile List<Known> told = List.of();

    public static List<Known> known() {
        return told;
    }

    private static Data write(Stack of) {
        return new Data().put("key", Hub.items.write(of.key())).putLong("n", of.amount());
    }

    private static @Nullable Stack stack(Data in) {
        Key key = Hub.items.read(in.getData("key"));
        return key == null ? null : new Stack(key, in.getLong("n"));
    }

    static Data tell() {
        com.lumina.bridge.data.DataList out = new com.lumina.bridge.data.DataList();
        for (Run run : ALL.read().values()) {
            com.lumina.bridge.data.DataList made = new com.lumina.bridge.data.DataList();
            run.outputs().forEach(each -> made.add(write(each)));
            out.add(new Data().putString("id", run.id).put("probe", write(new Stack(run.probe, run.probes))).put("rock", write(new Stack(run.mineral.rock(), run.rocks))).put("made", made)
                    .putDouble("breaks", run.breaks).putInt("time", run.time).putLong("energy", run.energy).putInt("circuit", run.circuit));
        }
        return new Data().put("runs", out);
    }

    static void told(Data all) {
        List<Known> out = new ArrayList<>();
        for (Data each : all.getList("runs")) {
            List<Stack> made = new ArrayList<>();
            each.getList("made").forEach(in -> made.add(stack(in)));
            Stack probe = stack(each.getData("probe")), rock = stack(each.getData("rock"));
            if (probe != null && rock != null && !made.contains(null))
                out.add(new Known(each.getString("id"), probe, rock, made, each.getDouble("breaks"), each.getInt("time"), each.getLong("energy"), each.getInt("circuit")));
        }
        told = out;
        com.lumina.bridge.recipe.RecipeShelf.told("space_mining");
    }

    private synchronized Map<String, Run> read() {
        List<Data> now = platform.recipes("space_mining");
        if (now != readFrom && !now.isEmpty()) {
            long start = System.nanoTime();
            minerals = Minerals.find(platform);
            Map<String, Run> found = new LinkedHashMap<>();
            for (Data file : now) {
                Key probe = Hub.items.named(file.getString("probe"));
                int level = file.getInt("level");
                Map<Key, Integer> inRock = new HashMap<>();
                minerals.stream().filter(m -> m.level() <= level).forEach(m -> inRock.merge(m.rock(), 1, Integer::sum));
                for (Mineral m : minerals)
                    if (probe != null && m.level() <= level) {
                        String id = file.getString("id") + "/" + m.block().variety().replace(':', '/');
                        found.put(id, new Run(id, probe, file.contains("probes") ? file.getInt("probes") : PROBES, file.contains("rocks") ? file.getInt("rocks") : ROCKS, file.getDouble("break_chance"), level,
                                Math.max(1, file.getInt("amount")), file.getInt("rock_amount"), (int) Math.max(1, file.getInt("time") / Math.pow(Settings.ELEVATOR_SPEEDUP.real(), level - m.level())), file.getLong("energy"), m,
                                inRock.get(m.rock()) > 1 ? m.number() : 0));
                    }
            }
            byId = found;
            readFrom = now;
            platform.log("space elevator: " + minerals.size() + " ores found in " + (System.nanoTime() - start) / 1_000_000 + " ms");
        }
        return byId;
    }

    List<Mineral> minerals() {
        read();
        return minerals;
    }

    @Override
    public Object version() {
        return read();
    }

    @Override
    public @Nullable Run find(String id) {
        return read().get(id);
    }

    @Override
    public @Nullable Match match(List<Stack> outputs, Map<Key, Long> sent, @Nullable Contents network) {
        Map<Key, Long> wanted = new HashMap<>();
        outputs.forEach(out -> wanted.merge(out.key(), out.amount(), Long::sum));
        for (Run run : read().values()) {
            long runs = run.runsFor(wanted);
            // nothing sent may be left over
            if (runs > 0 && runs <= Integer.MAX_VALUE && sent.equals(run.take(sent, runs)))
                return new Match(run, runs, sent);
        }
        return null;
    }

    @Override
    public List<Run> all() {
        return new ArrayList<>(read().values());
    }

    /** The weakest probe first, not to wear out better ones. */
    @Override
    public List<Run> covered(Map<Key, Long> have) {
        return read().values().stream().filter(run -> run.most(have, 1) > 0).sorted(Comparator.comparingInt(Run::level)).toList();
    }
}
