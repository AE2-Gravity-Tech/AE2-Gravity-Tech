package com.lumina.ae2_gvt.elevator;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The circuit of each ore, kept with the world: an ore keeps its own for ever, and those that mods bring later come after, so a stock assembly never turns to
 * another ore by itself.
 */
final class OreNumbers implements Structures.Watcher {
    /** Where they are kept. */
    static final String HOME = "minecraft:overworld";
    private static @Nullable OreNumbers here;

    private final Runnable dirty;
    /** By what mining it gives; the first has number 1. */
    private final List<Key> ores = new ArrayList<>();

    private OreNumbers(World world, Runnable dirty) {
        this.dirty = dirty;
        if (world.name().equals(HOME))
            here = this;
    }

    static void start(Structures structures) {
        structures.watch("ore_numbers", OreNumbers::new);
    }

    static int of(Key kind) {
        if (here == null)
            return 0;
        int at = here.ores.indexOf(kind);
        if (at < 0) {
            at = here.ores.size();
            here.ores.add(kind);
            here.dirty.run();
        }
        return at + 1;
    }

    @Override
    public void load(Data saved) {
        // one whose mod is gone keeps its place
        for (Data each : saved.getList("ores"))
            ores.add(Hub.items.read(each));
    }

    @Override
    public void save(Data out) {
        DataList list = new DataList();
        for (Key ore : ores)
            list.add(ore == null ? new Data() : Hub.items.write(ore));
        out.put("ores", list);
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
