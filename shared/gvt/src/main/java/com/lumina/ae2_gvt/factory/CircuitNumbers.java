package com.lumina.ae2_gvt.factory;

import com.lumina.bridge.Pos;
import com.lumina.bridge.port.World;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** The circuits the factories' recipes were given, kept with the world: a stock assembly does not turn to another recipe when mods are added. */
final class CircuitNumbers implements Structures.Watcher {
    private static final String HOME = "minecraft:overworld";
    private static @Nullable CircuitNumbers here;

    private final Runnable dirty;
    /** Of recipes that are gone too: they may come back. */
    private final Map<String, Integer> numbers = new HashMap<>();

    private CircuitNumbers(World world, Runnable dirty) {
        this.dirty = dirty;
        if (world.name().equals(HOME))
            here = this;
    }

    static void start(Structures structures) {
        structures.watch("factory_circuits", CircuitNumbers::new);
    }

    /** What they are kept in; null while no world is there. */
    static @Nullable Object home() {
        return here;
    }

    static Map<String, Integer> of(java.util.List<FactoryRecipe> recipes) {
        if (here == null)
            return Circuits.number(recipes, new HashMap<>());
        Map<String, Integer> before = new HashMap<>(here.numbers), out = Circuits.number(recipes, here.numbers);
        if (!before.equals(here.numbers))
            here.dirty.run();
        return out;
    }

    @Override
    public void load(Data saved) {
        for (Data each : saved.getList("numbers"))
            numbers.put(each.getString("id"), each.getInt("number"));
    }

    @Override
    public void save(Data out) {
        DataList list = new DataList();
        new java.util.TreeMap<>(numbers).forEach((id, number) -> list.add(new Data().putString("id", id).putInt("number", number)));
        out.put("numbers", list);
    }

    @Override
    public void changed(Pos pos, Structures.Block now) {
    }

    @Override
    public void loaded(int chunkX, int chunkZ) {
    }

    @Override
    public void tick() {
    }

    @Override
    public void closed() {
        if (here == this)
            here = null;
    }
}
