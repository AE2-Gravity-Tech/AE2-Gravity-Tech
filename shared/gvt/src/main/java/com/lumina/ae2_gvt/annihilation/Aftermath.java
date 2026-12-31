package com.lumina.ae2_gvt.annihilation;

import com.lumina.ae2_gvt.rift.Rift;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** What goes on in one world after something blew up: blasts that take many ticks, and blocks that come once it is over. */
public final class Aftermath implements Structures.Watcher {
    /** What all blasts of a world may take of a tick. */
    private static final long SLICE_NANOS = 20_000_000L;
    private static final Map<World, Aftermath> ALL = new WeakHashMap<>();

    private record Coming(Pos at, String block) {
    }

    private final World world;
    private final Runnable dirty;
    private final List<Blast> blasts = new ArrayList<>();
    private List<Coming> coming = new ArrayList<>();

    private Aftermath(World world, Runnable dirty) {
        this.world = world;
        this.dirty = dirty;
        ALL.put(world, this);
    }

    public static void start(Structures structures) {
        structures.watch("aftermath", Aftermath::new);
    }

    public static Aftermath of(World world) {
        return ALL.get(world);
    }

    /** In the next tick, if nothing solid is there. */
    public void placeSoon(Pos at, String block) {
        coming.add(new Coming(at, block));
    }

    void blast(Pos centre) {
        blasts.add(new Blast(world, centre));
        dirty.run();
    }

    public boolean isBlasting() {
        return !blasts.isEmpty();
    }

    @Override
    public void tick() {
        if (!coming.isEmpty()) {
            List<Coming> now = coming;
            coming = new ArrayList<>();
            for (Coming each : now)
                if (Multiblocks.game().isOpen(world, each.at))
                    Multiblocks.game().place(world, each.at, new Structures.Block(each.block, null, Structures.Half.WHOLE));
        }
        if (blasts.isEmpty())
            return;
        long start = System.nanoTime(), share = SLICE_NANOS / blasts.size();
        for (int i = 0; i < blasts.size(); i++)
            if (blasts.get(i).step(start + share * (i + 1)))
                Rift.open(world, blasts.remove(i--).centre());
        dirty.run();
    }

    @Override
    public void load(Data saved) {
        for (Data each : saved.getList("blasts"))
            blasts.add(Blast.read(world, each));
    }

    @Override
    public void save(Data out) {
        DataList all = new DataList();
        blasts.forEach(b -> all.add(b.save()));
        out.put("blasts", all);
    }

    @Override
    public void changed(Pos pos, Structures.Block now) {
    }

    @Override
    public void loaded(int chunkX, int chunkZ) {
    }

    @Override
    public void closed() {
        ALL.remove(world);
    }
}
