package com.maixr.ae2_gvt.dimension;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.maixr.ae2_gvt.lgate.LGateEvents;
import com.maixr.ae2_gvt.lgate.LGateNetwork;
import com.maixr.ae2_gvt.lgate.LGateStructures;

import com.lumina.ae2_gvt.hole.GravityHole;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Adds 2–3 black holes and 2–3 white holes to every populated L-Cluster chunk (outside the origin). */
public final class LClusterChunks {
    private record Pending(ServerLevel level, ChunkPos pos) {
    }

    private static final Queue<Pending> PENDING = new ConcurrentLinkedQueue<>();
    private static final ResourceLocation SKY_STONE = ResourceLocation.fromNamespaceAndPath("ae2", "sky_stone_block");
    private static final ResourceLocation SMOOTH_SKY_STONE = ResourceLocation.fromNamespaceAndPath("ae2", "smooth_sky_stone_block");

    private LClusterChunks() {
    }

    /** ChunkEvent.Load can run inside a chunk-generation future; defer block writes to the next server tick. */
    public static void populate(ServerLevel level, ChunkPos pos) {
        if (!level.dimension().equals(LGateStructures.L_CLUSTER))
            return;
        PENDING.add(new Pending(level, pos));
    }

    /** Called at the top of the server tick, where synchronous chunk access and block updates are safe. */
    public static void process() {
        if (!LGateEvents.SERVER_TICK)
            return;
        int budget = 8;
        while (budget-- > 0) {
            Pending pending = PENDING.poll();
            if (pending == null)
                return;
            ServerLevel level = pending.level();
            ChunkPos pos = pending.pos();
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk == null)
                continue;
            LGateNetwork net = LGateNetwork.of(level.getServer());
            net.migrateVoidVersion();
            long key = pos.toLong();
            // Chunks from the old island generator are cleaned once, then re-enter the sparse-hole pass.
            if (net.takeLegacyChunk(key))
                clearLegacyIslands(level, chunk, pos);
            if (!net.markChunk(key))
                continue;
            boolean origin = pos.x == 0 && pos.z == 0;
            long seed = level.getSeed() ^ (key * 341873128712L) ^ 0x4C47415445L;
            RandomSource random = RandomSource.create(seed);
            // Formerly 4-6 holes per chunk; 5% chance of one hole is 1% of that frequency.
            if (random.nextFloat() < 0.05f)
                placeHole(level, pos, random, random.nextBoolean() ? GravityHole.BLACK_HOLE.get().defaultBlockState()
                        : GravityHole.WHITE_HOLE.get().defaultBlockState(), origin);
        }
    }

    /** One-time removal of terrain/holes from chunks generated before the L-Cluster became void. */
    private static void clearLegacyIslands(ServerLevel level, LevelChunk chunk, ChunkPos pos) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = pos.getMinBlockX() + x, wz = pos.getMinBlockZ() + z;
                for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) {
                    if (pos.x == 0 && pos.z == 0 && y >= 112 && y <= 145)
                        continue; // keep the central gate and its platform
                    p.set(wx, y, wz);
                    BlockState state = chunk.getBlockState(p);
                    if (state.isAir())
                        continue;
                    ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                    if (state.is(GravityHole.BLACK_HOLE.get()) || state.is(GravityHole.WHITE_HOLE.get())
                            || SKY_STONE.equals(id) || SMOOTH_SKY_STONE.equals(id))
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    private static void placeHole(ServerLevel level, ChunkPos pos, RandomSource random, BlockState state, boolean origin) {
        int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ();
        for (int attempt = 0; attempt < 24; attempt++) {
            // The origin chunk keeps its 6 holes above or below the central gate's cleared shell.
            int y = origin ? (random.nextBoolean() ? 30 + random.nextInt(60) : 150 + random.nextInt(60))
                    : 24 + random.nextInt(200);
            BlockPos at = new BlockPos(minX + random.nextInt(16), y, minZ + random.nextInt(16));
            if (level.isOutsideBuildHeight(at) || !level.getBlockState(at).isAir())
                continue;
            level.setBlock(at, state, 2);
            return;
        }
    }
}
