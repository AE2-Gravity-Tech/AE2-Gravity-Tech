package com.lumina.ae2_gvt.elevator;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Platform;
import com.lumina.bridge.content.Ore;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the space elevator can mine: the ores of all mods, so that no list of ours has to know them. How rare the normal world makes one says which probe it takes; what a
 * file of the kind "mining_rock" or one of our tags says goes before that.
 */
final class Minerals {
    /** Grades of probes. */
    static final int COMMON = 1, PRECIOUS = 2, RARE = 3;
    /** So many blocks in a chunk make an ore common, or precious. */
    private static final double COMMON_FROM = 100, PRECIOUS_FROM = 10;
    private static final String TAG = GravityTech.ID + ":mining/", STONE = "minecraft:stone";

    /**
     * @param block  what comes back
     * @param level  of the probe it takes
     * @param blocks in a chunk, 0 when that is not known
     * @param number its circuit
     */
    record Mineral(Key block, int level, Key rock, double blocks, int number) {
    }

    /** From a file; level 0 when it leaves that open. */
    private record Written(Key ore, Key rock, int level) {
    }

    private Minerals() {
    }

    /** The commonest first. */
    static List<Mineral> find(Platform platform) {
        World world = platform.world(OreNumbers.HOME);
        if (world == null)
            return List.of();
        List<Written> written = written(platform, world);
        List<Key> more = new ArrayList<>();
        written.forEach(w -> more.add(w.ore));
        List<Ore> ores = new ArrayList<>(platform.ores(TAG + "extra", more, ore -> world.hasTag(ore, TAG + "excluded")));
        ores.sort(Comparator.comparingDouble((Ore ore) -> -ore.blocks()).thenComparing(ore -> ore.block().id()));
        List<Mineral> out = new ArrayList<>();
        for (Ore ore : ores) {
            Written said = null;
            for (Written each : written)
                if (ore.all().contains(each.ore))
                    said = each;        // the last goes over those before
            Key rock = said != null ? said.rock : ore.rock() != null ? ore.rock() : Hub.items.named(STONE);
            int level = said != null && said.level > 0 ? said.level : tagged(world, ore, "rare") ? RARE : tagged(world, ore, "precious") ? PRECIOUS
                    : ore.blocks() >= COMMON_FROM ? COMMON : ore.blocks() >= PRECIOUS_FROM || ore.blocks() == 0 ? PRECIOUS : RARE;
            out.add(new Mineral(said != null ? said.ore : ore.block(), level, rock, ore.blocks(), OreNumbers.of(ore.kind())));
        }
        return out;
    }

    private static boolean tagged(World world, Ore ore, String tag) {
        return ore.all().stream().anyMatch(block -> world.hasTag(block, TAG + tag));
    }

    /** What is not in this game is left out. */
    private static List<Written> written(Platform platform, World world) {
        Map<String, Written> out = new LinkedHashMap<>();
        for (Data file : platform.recipes("mining_rock")) {
            @Nullable Key rock = Hub.items.named(file.getString("rock"));
            for (Data each : file.getList("ores")) {
                Key ore = Hub.items.named(each.getString("item"));
                if (rock != null && ore != null && !world.hasTag(ore, TAG + "excluded"))
                    out.put(ore.variety(), new Written(ore, rock, file.getInt("level")));
            }
        }
        return new ArrayList<>(out.values());
    }
}
