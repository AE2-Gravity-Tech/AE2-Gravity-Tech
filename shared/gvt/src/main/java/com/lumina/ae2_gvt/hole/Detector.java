package com.lumina.ae2_gvt.hole;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.bridge.Platform;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.ItemSpec;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Tool;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The gravity wave detector: in a hand it points at the nearest black hole that fell from the sky and is still there. */
public final class Detector implements Tool, Structures.Watcher {
    private static final String ID = "gravity_wave_detector", HOLE = GravityTech.ID + ":black_hole", AT = "at", WORLD = "world";
    private static final int LOOK_TICKS = 40;
    private static Platform platform;
    /** For each world, the places whose hole is no more. */
    private static final Map<String, Detector> SEEN = new HashMap<>();

    private final Set<Pos> gone = new HashSet<>();
    private final Runnable dirty;
    private final @Nullable World world;

    private Detector(@Nullable World world, Runnable dirty) {
        this.world = world;
        this.dirty = dirty;
        if (world != null)
            SEEN.put(world.name(), this);
    }

    public static void register(Registrar registrar) {
        registrar.item(new ItemSpec(ID, GravityTech.ID, 1, new Detector(null, () -> { })));
    }

    public static void start(Platform with) {
        platform = with;
        with.structures().watch("holes_gone", Detector::new);
    }

    /** Null when there is none within reach. */
    public static @Nullable Pos nearest(World world, Pos from) {
        Detector seen = SEEN.get(world.name());
        for (Pos each : platform.natural(HOLE, world, from, Settings.DETECTOR_CHUNKS.number()))
            if (seen == null || seen.isThere(each))
                return each;
        return null;
    }

    /** One in a chunk that is not loaded is believed to be there unless it was seen to be gone. */
    private boolean isThere(Pos spot) {
        Structures structures = platform.structures();
        if (!structures.isLoaded(world, spot.x() >> 4, spot.z() >> 4))
            return !gone.contains(spot);
        boolean there = false;
        for (int y = structures.lowest(world); y < structures.highest(world) && !there; y++) {
            Structures.Block block = structures.at(world, Pos.of(spot.x(), y, spot.z()));
            there = block != null && block.id().equals(HOLE);
        }
        if (there ? gone.remove(spot) : gone.add(spot))
            dirty.run();
        return there;
    }

    // ── in a hand ──

    @Override
    public boolean usedOn(Player player, Held held, World world, Click click) {
        return false;
    }

    @Override
    public void held(Player player, Held held, World world, Pos at) {
        if (world.getGameTime() % LOOK_TICKS >= 10)
            return;
        Pos found = nearest(world, at);
        Data now = held.data();
        boolean same = found == null ? !now.contains(AT) : now.contains(AT) && now.getLong(AT) == found.packed() && world.name().equals(now.getString(WORLD));
        if (!same)
            held.remember(found == null ? new Data() : new Data().putLong(AT, found.packed()).putString(WORLD, world.name()));
    }

    @Override
    public boolean isNeedle() {
        return true;
    }

    @Override
    public @Nullable Pos pointsAt(Data data, String world) {
        return data.contains(AT) && world.equals(data.getString(WORLD)) ? new Pos(data.getLong(AT)) : null;
    }

    // ── kept with the world ──

    @Override
    public void load(Data saved) {
        for (Data each : saved.getList("gone"))
            gone.add(new Pos(each.getLong("pos")));
    }

    @Override
    public void save(Data out) {
        DataList list = new DataList();
        gone.forEach(each -> list.add(new Data().putLong("pos", each.packed())));
        out.put("gone", list);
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
        SEEN.remove(world.name(), this);
    }
}
