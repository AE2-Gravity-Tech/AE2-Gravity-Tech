package com.maixr.ae2_gvt.lgate;

import java.util.List;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.maixr.ae2_gvt.hole.HoleVariant;
import com.maixr.ae2_gvt.hole.StellarHoleStructures;
import com.maixr.ae2_gvt.hole.StellarHoles;

import appeng.core.definitions.AEBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Places the three fixed ruins in the Shattered Starfield and the central gate in the L-Cluster. */
public final class LGateStructures {
    public static final ResourceKey<Level> STARFIELD = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "shattered_starfield"));
    public static final ResourceKey<Level> L_CLUSTER = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "l_cluster"));
    public static final BlockPos CENTRAL_CORE = new BlockPos(0, 128, 0);
    /** Three fixed ruins within 10,000 blocks of the origin (0,0). */
    public static final List<BlockPos> RUIN_CORES = List.of(
            new BlockPos(5200, 128, 1800),
            new BlockPos(-6400, 128, 2600),
            new BlockPos(2400, 128, -7200));

    private LGateStructures() {
    }

    public static boolean isCentral(BlockPos core) {
        return CENTRAL_CORE.equals(core);
    }

    public static Vec3 arrival(BlockPos core) {
        // The platform sits at coreY-2, so its top surface (and the player's feet) is at coreY-1.
        return new Vec3(core.getX() + 0.5, core.getY() - 1.0, core.getZ() + 4.0);
    }

    /** Called from the server tick; builds at most one ruin per tick to avoid a startup stall. */
    public static void ensureStructures(MinecraftServer server) {
        LGateNetwork net = LGateNetwork.of(server);
        ServerLevel cluster = server.getLevel(L_CLUSTER);
        if (cluster != null && !net.centralBuilt()) {
            buildCentral(cluster);
            net.markCentralBuilt();
        }
        ServerLevel starfield = server.getLevel(STARFIELD);
        if (starfield != null) {
            if (!net.ruinPlatformCleaned()) {
                // One-time cleanup for worlds generated before the sky-stone ruin discs were dropped.
                cleanupOldRuinPlatforms(starfield);
                net.markRuinPlatformCleaned();
            }
            if (net.ruinsBuilt() < RUIN_CORES.size()) {
                buildRuin(starfield, net.ruinsBuilt());
                net.setRuinsBuilt(net.ruinsBuilt() + 1);
            }
        }
    }

    /** Removes only the old AE2 sky-stone / smooth sky-stone discs around the fixed ruins. */
    private static void cleanupOldRuinPlatforms(ServerLevel level) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos core : RUIN_CORES) {
            level.getChunk(core);
            for (int dx = -9; dx <= 9; dx++)
                for (int dz = -9; dz <= 9; dz++) {
                    if (dx * dx + dz * dz > 81)
                        continue;
                    for (int dy = -3; dy <= -2; dy++) {
                        BlockPos at = core.offset(dx, dy, dz);
                        BlockState state = level.getBlockState(at);
                        if (state.is(AEBlocks.SKY_STONE_BLOCK.block()) || state.is(AEBlocks.SMOOTH_SKY_STONE_BLOCK.block()))
                            level.setBlock(at, air, 2);
                    }
                }
        }
    }

    public static void buildCentral(ServerLevel level) {
        BlockPos core = CENTRAL_CORE;
        prepareArea(level, core, 9, 21, 22);
        platform(level, core, 10, 0);
        placeCore(level, core);
        LGateTemplate.placeFull(level, core);
        if (level.getBlockEntity(core) instanceof LGateBlockEntity gate)
            gate.markCentral();
    }

    public static void buildRuin(ServerLevel level, int index) {
        BlockPos core = RUIN_CORES.get(index);
        prepareArea(level, core, 9, 21, 22);
        // Ruins use only their NBT framework; the old sky-stone safety disc is deliberately not generated.
        placeCore(level, core);
        LGateTemplate.placeRuin(level, core, index);
    }

    public static void placeCore(Level level, BlockPos core) {
        level.setBlock(core, StellarHoles.createCoreState(HoleVariant.L_GATE), 2);
        StellarHoleStructures.placeParts(level, core, HoleVariant.L_GATE);
    }

    public static void placeCoreIfMissing(ServerLevel level, BlockPos core) {
        if (!level.getBlockState(core).is(StellarHoles.L_GATES.get()))
            placeCore(level, core);
        StellarHoleStructures.placeParts(level, core, HoleVariant.L_GATE);
        LGateTemplate.placeFull(level, core);
        if (level.getBlockEntity(core) instanceof LGateBlockEntity gate)
            gate.markCentral();
    }

    /** The central gate must always be complete so a return trip can never trap a player. */
    public static void ensureCentralComplete(ServerLevel level) {
        BlockPos core = CENTRAL_CORE;
        level.getChunk(core);
        if (!level.getBlockState(core).is(StellarHoles.L_GATES.get()))
            placeCore(level, core);
        StellarHoleStructures.placeParts(level, core, HoleVariant.L_GATE);
        if (!LGateTemplate.isComplete(level, core))
            LGateTemplate.placeFull(level, core);
        if (level.getBlockEntity(core) instanceof LGateBlockEntity gate)
            gate.markCentral();
    }

    private static void prepareArea(ServerLevel level, BlockPos core, int rx, int ryDown, int ryUp) {
        level.getChunk(core);
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = core.getX() - rx; x <= core.getX() + rx; x++)
            for (int z = core.getZ() - rx; z <= core.getZ() + rx; z++)
                for (int y = core.getY() - ryDown; y <= core.getY() + ryUp; y++) {
                    BlockPos at = new BlockPos(x, y, z);
                    if (level.isOutsideBuildHeight(at))
                        continue;
                    BlockState state = level.getBlockState(at);
                    if (!state.isAir() && !state.is(Blocks.BEDROCK))
                        level.setBlock(at, air, 2);
                }
    }

    private static void platform(ServerLevel level, BlockPos core, int radius, int seed) {
        BlockState rock = AEBlocks.SKY_STONE_BLOCK.block().defaultBlockState();
        BlockState smooth = AEBlocks.SMOOTH_SKY_STONE_BLOCK.block().defaultBlockState();
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 > radius * radius)
                    continue;
                // The ruined platforms have some broken outer cells, but the arrival spot stays solid.
                boolean outer = d2 > (radius - 3) * (radius - 3);
                int hash = (dx * 31 + dz * 17 + seed * 97) & 0x7fffffff;
                if (seed >= 0 && outer && hash % 3 == 0 && !(Math.abs(dx) <= 1 && dz >= 3 && dz <= 7))
                    continue;
                level.setBlock(new BlockPos(core.getX() + dx, core.getY() - 2, core.getZ() + dz), rock, 2);
                level.setBlock(new BlockPos(core.getX() + dx, core.getY() - 3, core.getZ() + dz), smooth, 2);
            }
    }

    /** Nearest fixed ruin that still has its gate core (when its chunk is loaded). */
    public static BlockPos nearestRuin(ServerLevel level, BlockPos from) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos core : RUIN_CORES) {
            var chunk = level.getChunkSource().getChunkNow(core.getX() >> 4, core.getZ() >> 4);
            if (chunk != null && !chunk.getBlockState(core).is(StellarHoles.L_GATES.get()))
                continue;
            double distance = core.distSqr(from);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = core;
            }
        }
        return best;
    }

    public static boolean isRuinCore(BlockPos pos) {
        for (BlockPos core : RUIN_CORES)
            if (core.equals(pos))
                return true;
        return false;
    }
}
