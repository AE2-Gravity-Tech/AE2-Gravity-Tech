package com.lumina.ae2_gvt.fusion;

import com.lumina.ae2_gvt.assembly.AssemblyRecipe;
import com.lumina.ae2_gvt.assembly.AssemblyRecipes;
import com.lumina.ae2_gvt.factory.FactoryRecipe;
import com.lumina.bridge.Platform;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.Contents;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** All of them, from the data files of the kind "fusion". Server thread only. */
public final class Reactions implements AssemblyRecipes {
    static final Reactions ALL = new Reactions();
    private static Platform platform;

    private List<Data> readFrom;
    /** Those with more kinds of materials first. */
    private Map<String, Reaction> byId = Map.of();

    private Reactions() {
    }

    public static void start(Platform platform) {
        Reactions.platform = platform;
    }

    private Map<String, Reaction> read() {
        List<Data> now = platform.recipes("fusion");
        if (now != readFrom) {
            List<Reaction> all = new ArrayList<>();
            for (Data each : now) {
                FactoryRecipe makes = FactoryRecipe.read(each);
                if (makes != null)
                    all.add(new Reaction(makes, each.getInt("temperature"), each.getDouble("power")));
            }
            all.sort(Comparator.<Reaction>comparingInt(r -> -r.makes().inputs().size()).thenComparingLong(r -> -r.makes().materials()).thenComparing(Reaction::id));
            Map<String, Reaction> read = new LinkedHashMap<>();
            all.forEach(r -> read.put(r.id(), r));
            byId = read;
            readFrom = now;
        }
        return byId;
    }

    @Override
    public Object version() {
        return read();
    }

    @Override
    public @Nullable Reaction find(String id) {
        return read().get(id);
    }

    @Override
    public @Nullable Match match(List<Stack> outputs, Map<Key, Long> sent, @Nullable Contents network) {
        for (Reaction r : read().values()) {
            long runs = r.makes().runsFor(outputs);
            Map<Key, Long> used = runs <= 0 ? null : r.makes().uses(sent, runs, null);
            if (used != null)
                return new Match(r, runs, used);
        }
        return null;
    }

    @Override
    public List<? extends AssemblyRecipe> all() {
        return new ArrayList<>(read().values());
    }

    @Override
    public List<? extends AssemblyRecipe> covered(Map<Key, Long> have) {
        return read().values().stream().filter(r -> r.take(have, 1) != null).toList();
    }
}
