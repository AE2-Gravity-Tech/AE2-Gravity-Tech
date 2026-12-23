package com.maixr.ae2_gvt.dimension;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registry entry for the independent {@code ae2_gvt:l_cluster} dimension generator. */
public final class LClusterDimension {
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, AE2GravityTech.MODID);

    static {
        GENERATORS.register("l_cluster", () -> LClusterGenerator.CODEC);
    }

    private LClusterDimension() {
    }

    public static void register(IEventBus modEventBus) {
        GENERATORS.register(modEventBus);
    }
}
