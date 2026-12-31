package com.lumina.ae2_gvt.fusion;

import com.lumina.ae2_gvt.assembly.AssemblyRecipe;
import com.lumina.ae2_gvt.factory.FactoryRecipe;
import com.lumina.ae2_gvt.factory.KindRecipes;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the fusion generator does: much of something out of base materials and a little of the same.
 *
 * @param makes       what goes in and comes out, and the ticks it takes; its energy is not used
 * @param temperature in kelvin; it runs at that or hotter
 * @param power       while it runs the energy burnt comes back so many times
 */
record Reaction(FactoryRecipe makes, int temperature, double power) implements AssemblyRecipe {
    static final KindRecipes<Reaction> ALL = new KindRecipes<>("fusion", (file, makes) -> new Reaction(makes, file.getInt("temperature"), file.getDouble("power")), Reaction::makes);

    @Override
    public String id() {
        return makes.id();
    }

    @Override
    public List<Stack> outputs() {
        return makes.outputs();
    }

    int time() {
        return makes.time();
    }

    @Override
    public long most(Map<Key, Long> have, long limit) {
        return makes.most(have, limit);
    }

    @Override
    public @Nullable Map<Key, Long> take(Map<Key, Long> have, long runs) {
        return makes.take(have, runs);
    }

    @Override
    public boolean takes(Key key) {
        return makes.takes(key);
    }

    @Override
    public Set<Key> uses(Map<Key, Long> have) {
        return makes.uses(have);
    }
}
