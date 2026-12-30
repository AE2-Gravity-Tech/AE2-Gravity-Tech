package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.assembly.AssemblyRecipes;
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

/** All recipes of the gravity factories, from the data files of the kind "gravity_processing". Server thread only. */
public final class FactoryRecipes {
    private static Platform platform;
    private static List<Data> readFrom;
    private static List<FactoryRecipe> all = List.of();
    private static final Map<String, FactoryRecipe> BY_ID = new LinkedHashMap<>();
    /** By a pattern's outputs: the recipes that make them; looked for once for each. */
    private static final Map<List<Stack>, List<FactoryRecipe>> MAKING = new HashMap<>();

    /** The circuits of those that need one. */
    private static Map<String, Integer> circuits = Map.of();

    /** The same for the assemblies of large factories. */
    static final AssemblyRecipes FOR_ASSEMBLIES = new AssemblyRecipes() {
        @Override
        public Object version() {
            return FactoryRecipes.version();
        }

        @Override
        public @Nullable FactoryRecipe find(String id) {
            return FactoryRecipes.find(id);
        }

        @Override
        public @Nullable Match match(List<Stack> outputs, Map<Key, Long> sent, @Nullable Contents network) {
            for (FactoryRecipe r : making(outputs)) {
                long runs = r.runsFor(outputs);
                Map<Key, Long> used = r.uses(sent, runs, network == null ? null : r.present(network));
                if (used != null)
                    return new Match(r, runs, used);
            }
            return null;
        }

        @Override
        public List<FactoryRecipe> all() {
            return FactoryRecipes.all();
        }

        @Override
        public List<FactoryRecipe> covered(Map<Key, Long> have) {
            return FactoryRecipes.covered(have);
        }
    };

    private FactoryRecipes() {
    }

    public static void start(Platform platform) {
        FactoryRecipes.platform = platform;
    }

    /** Those with more kinds of materials first, then those that take more of them: one is not taken for another that needs only part of it. */
    public static List<FactoryRecipe> all() {
        List<Data> now = platform.recipes("gravity_processing");
        if (now != readFrom) {
            List<FactoryRecipe> read = new ArrayList<>();
            for (Data each : now) {
                FactoryRecipe recipe = FactoryRecipe.read(each);
                if (recipe != null)
                    read.add(recipe);
            }
            read.sort(Comparator.<FactoryRecipe>comparingInt(r -> -(r.inputs().size() + r.catalysts().size())).thenComparingLong(r -> -r.inputs().stream().mapToLong(p -> p.count).sum())
                    .thenComparing(FactoryRecipe::id));
            BY_ID.clear();
            MAKING.clear();
            read.forEach(r -> BY_ID.put(r.id(), r));
            all = read;
            readFrom = now;
            circuits = Circuits.number(read);
        }
        return all;
    }

    /** Changes whenever the recipes do. */
    public static Object version() {
        return all();
    }

    public static @Nullable FactoryRecipe find(String id) {
        all();
        return BY_ID.get(id);
    }

    /** 0 if it needs none. */
    static int circuit(String id) {
        all();
        return circuits.getOrDefault(id, 0);
    }

    /** Those that make what a pattern says. */
    static List<FactoryRecipe> making(List<Stack> outputs) {
        List<FactoryRecipe> recipes = all();
        return MAKING.computeIfAbsent(List.copyOf(outputs), wanted -> recipes.stream().filter(r -> r.runsFor(wanted) > 0).toList());
    }

    /** Those that these are enough for. */
    static List<FactoryRecipe> covered(Map<Key, Long> have) {
        return all().stream().filter(r -> r.take(have, 1) != null).toList();
    }
}
