package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.assembly.AssemblyRecipe;
import com.lumina.ae2_gvt.assembly.AssemblyRecipes;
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
import java.util.function.BiFunction;
import java.util.function.Function;

/** All recipes of a machine with assemblies, from the data files of its kind. Server thread only. */
public final class KindRecipes<R extends AssemblyRecipe> implements AssemblyRecipes {
    private static Platform platform;

    private final String kind;
    private final BiFunction<Data, FactoryRecipe, R> read;
    private final Function<R, FactoryRecipe> makes;
    private List<Data> readFrom;
    /** Those with more kinds of materials first, then those that take more of them. */
    private Map<String, R> byId = Map.of();

    /**
     * @param kind  as in the files
     * @param read  one of its own out of a file, and what goes in and comes out as already read from there
     * @param makes that again
     */
    public KindRecipes(String kind, BiFunction<Data, FactoryRecipe, R> read, Function<R, FactoryRecipe> makes) {
        this.kind = kind;
        this.read = read;
        this.makes = makes;
    }

    public static void start(Platform platform) {
        KindRecipes.platform = platform;
    }

    private synchronized Map<String, R> read() {
        List<Data> now = platform.recipes(kind);
        if (now != readFrom) {
            List<R> all = new ArrayList<>();
            for (Data each : now) {
                FactoryRecipe recipe = FactoryRecipe.read(each);
                if (recipe != null)
                    all.add(read.apply(each, recipe));
            }
            all.sort(Comparator.<R>comparingInt(r -> -makes.apply(r).inputs().size()).thenComparingLong(r -> -makes.apply(r).materials()).thenComparing(AssemblyRecipe::id));
            Map<String, R> found = new LinkedHashMap<>();
            all.forEach(r -> found.put(r.id(), r));
            byId = found;
            readFrom = now;
        }
        return byId;
    }

    @Override
    public Object version() {
        return read();
    }

    @Override
    public @Nullable R find(String id) {
        return read().get(id);
    }

    @Override
    public @Nullable Match match(List<Stack> outputs, Map<Key, Long> sent, @Nullable Contents network) {
        for (R r : read().values()) {
            long runs = makes.apply(r).runsFor(outputs);
            Map<Key, Long> used = runs <= 0 ? null : makes.apply(r).uses(sent, runs, null);
            if (used != null)
                return new Match(r, runs, used);
        }
        return null;
    }

    @Override
    public List<R> all() {
        return new ArrayList<>(read().values());
    }

    @Override
    public List<R> covered(Map<Key, Long> have) {
        return read().values().stream().filter(r -> r.take(have, 1) != null).toList();
    }
}
