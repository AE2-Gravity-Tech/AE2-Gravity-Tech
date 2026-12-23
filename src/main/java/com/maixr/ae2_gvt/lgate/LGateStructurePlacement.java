package com.maixr.ae2_gvt.lgate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A random-spread placement whose potential chunks are pinned to the four fixed L-Gate sites.
 * Vanilla /locate only understands random-spread (and concentric-rings) placements, so being a
 * RandomSpreadStructurePlacement subclass is what makes locate find our fixed structures.
 */
public final class LGateStructurePlacement extends RandomSpreadStructurePlacement {
    private static final List<ChunkPos> FIXED = fixedChunks();
    private static final DeferredRegister<StructurePlacementType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, AE2GravityTech.MODID);

    public static final MapCodec<LGateStructurePlacement> CODEC = RecordCodecBuilder.mapCodec(instance ->
            placementCodec(instance).and(instance.group(
                    Codec.intRange(0, 4096).fieldOf("spacing").forGetter(RandomSpreadStructurePlacement::spacing),
                    Codec.intRange(0, 4096).fieldOf("separation").forGetter(RandomSpreadStructurePlacement::separation),
                    RandomSpreadType.CODEC.optionalFieldOf("spread_type", RandomSpreadType.LINEAR)
                            .forGetter(RandomSpreadStructurePlacement::spreadType)
            )).apply(instance, LGateStructurePlacement::new));
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<LGateStructurePlacement>> TYPE =
            TYPES.register("l_gate_fixed", () -> (StructurePlacementType<LGateStructurePlacement>) () -> CODEC);

    public LGateStructurePlacement(Vec3i locateOffset, FrequencyReductionMethod frequencyReductionMethod, float frequency, int salt,
                                   Optional<ExclusionZone> exclusionZone, int spacing, int separation, RandomSpreadType spreadType) {
        super(locateOffset, frequencyReductionMethod, frequency, salt, exclusionZone, spacing, separation, spreadType);
    }

    private static List<ChunkPos> fixedChunks() {
        List<ChunkPos> list = new ArrayList<>();
        list.add(new ChunkPos(LGateStructures.CENTRAL_CORE.getX() >> 4, LGateStructures.CENTRAL_CORE.getZ() >> 4));
        for (var core : LGateStructures.RUIN_CORES)
            list.add(new ChunkPos(core.getX() >> 4, core.getZ() >> 4));
        return List.copyOf(list);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    /** Locate reports the actual core position (the four gates all sit at Y=128), not the chunk origin. */
    @Override
    public net.minecraft.core.BlockPos getLocatePos(ChunkPos chunkPos) {
        if ((LGateStructures.CENTRAL_CORE.getX() >> 4) == chunkPos.x && (LGateStructures.CENTRAL_CORE.getZ() >> 4) == chunkPos.z)
            return LGateStructures.CENTRAL_CORE;
        for (var core : LGateStructures.RUIN_CORES) {
            if ((core.getX() >> 4) == chunkPos.x && (core.getZ() >> 4) == chunkPos.z)
                return core;
        }
        return super.getLocatePos(chunkPos);
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int regionX, int regionZ) {
        int cellX = Math.floorDiv(regionX, spacing());
        int cellZ = Math.floorDiv(regionZ, spacing());
        for (ChunkPos pos : FIXED) {
            if (Math.floorDiv(pos.x, spacing()) == cellX && Math.floorDiv(pos.z, spacing()) == cellZ)
                return pos;
        }
        // A harmless sentinel for every other region; only fixed chunks pass isPlacementChunk.
        return new ChunkPos(0, 0);
    }

    @Override
    public StructurePlacementType<?> type() {
        return TYPE.get();
    }
}
