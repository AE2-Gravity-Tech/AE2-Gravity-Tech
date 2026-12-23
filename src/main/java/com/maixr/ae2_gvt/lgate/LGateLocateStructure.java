package com.maixr.ae2_gvt.lgate;

import java.util.Optional;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.maixr.ae2_gvt.dimension.LClusterGenerator;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.util.RandomSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Marker-only structure for vanilla {@code /locate structure ae2_gvt:l_gate}: the real blocks are
 * still placed by {@link LGateStructures} in the same fixed ruin/central positions. It generates a
 * one-block no-op start at those four fixed chunks so the locate command can find them.
 */
public final class LGateLocateStructure extends Structure {
    public static final MapCodec<LGateLocateStructure> CODEC = simpleCodec(LGateLocateStructure::new);

    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, AE2GravityTech.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, AE2GravityTech.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<LGateLocateStructure>> TYPE =
            TYPES.register("l_gate", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("l_gate_marker", () -> (StructurePieceType) (context, tag) -> new MarkerPiece(tag));

    public LGateLocateStructure(StructureSettings settings) {
        super(settings);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        PIECES.register(modBus);
        LGateStructurePlacement.register(modBus);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        BlockPos core;
        if (context.chunkGenerator() instanceof LClusterGenerator) {
            core = chunk.x == 0 && chunk.z == 0 ? LGateStructures.CENTRAL_CORE : null;
        } else {
            core = null;
            for (BlockPos ruin : LGateStructures.RUIN_CORES) {
                if ((ruin.getX() >> 4) == chunk.x && (ruin.getZ() >> 4) == chunk.z) {
                    core = ruin;
                    break;
                }
            }
        }
        if (core == null)
            return Optional.empty();
        BlockPos at = core;
        return Optional.of(new GenerationStub(at, pieces -> pieces.addPiece(new MarkerPiece(at))));
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }

    /** A no-op piece, present only so the structure start is valid and locatable. */
    public static final class MarkerPiece extends StructurePiece {
        private final BlockPos at;

        MarkerPiece(BlockPos at) {
            super(PIECE.get(), 0, new BoundingBox(at.getX(), at.getY(), at.getZ(), at.getX(), at.getY(), at.getZ()));
            this.at = at;
        }

        MarkerPiece(CompoundTag tag) {
            super(PIECE.get(), tag);
            this.at = NbtUtils.readBlockPos(tag, "at").orElse(BlockPos.ZERO);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.put("at", NbtUtils.writeBlockPos(at));
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox chunkBox, ChunkPos chunk, BlockPos pivot) {
            // The real L-Gate is built by LGateStructures; this marker only makes /locate work.
        }
    }
}
