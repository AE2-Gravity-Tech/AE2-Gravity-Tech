package com.lumina.bridge.modern;

import com.lumina.bridge.Pos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import java.util.ArrayList;
import java.util.HashMap;
import com.lumina.bridge.content.Ground;
import com.lumina.bridge.content.NaturalSpec;
import com.lumina.bridge.content.OwnWorldSpec;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
//? if >=26.4 {
/*import net.minecraft.world.level.levelgen.NoiseColumn;
*///?} else {
import net.minecraft.world.level.NoiseColumn;
//?}

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** What the mod adds to the making of the land: the game's own structures and chunk generators, with the mod's {@link NaturalSpec}s and {@link OwnWorldSpec}s in them. */
final class ModernLand {
    private static final Map<String, BlockState> BLOCKS = new ConcurrentHashMap<>();

    private ModernLand() {
    }

    private static BlockState block(String name) {
        return BLOCKS.computeIfAbsent(name, n -> {
            String[] id = n.split(":");
            //? if >=26.1 {
            /*return BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(id[0], id[1])).defaultBlockState();
            *///?} elif >=1.21 {
            return BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(id[0], id[1])).defaultBlockState();
            //?} else {
            /*return BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation(id[0], id[1])).defaultBlockState();
            *///?}
        });
    }

    private static int lowest(LevelHeightAccessor level) {
        //? if >=26.1 {
        /*return level.getMinY();
        *///?} else {
        return level.getMinBuildHeight();
        //?}
    }

    /** From (x0, z0) to (x1, z1). */
    private abstract static class Piece implements Ground {
        private final int x0, z0, x1, z1;

        Piece(int x0, int z0, int x1, int z1) {
            this.x0 = x0;
            this.z0 = z0;
            this.x1 = x1;
            this.z1 = z1;
        }

        @Override
        public int minX() {
            return x0;
        }

        @Override
        public int maxX() {
            return x1;
        }

        @Override
        public int minZ() {
            return z0;
        }

        @Override
        public int maxZ() {
            return z1;
        }
    }

    // ── here and there in the game's worlds ──

    /** For each world, by the chunk the game would put one in: whether it did. */
    private static final Map<ServerLevel, Map<Long, Boolean>> PLACED = new java.util.WeakHashMap<>();

    /** The nearest first. Each place is looked at once, which makes no more of its chunk than what stands where. */
    static List<Pos> spots(String id, ServerLevel level, Pos from, int chunks) {
        Structure structure = null;
        var registry = level.registryAccess()
                //? if >=26.1 {
                /*.lookupOrThrow(Registries.STRUCTURE);
        for (var each : registry.listElements().toList())
            if (each.key().identifier().toString().equals(id))
                structure = each.value();
        if (structure == null)
            return List.of();
        var holder = registry.wrapAsHolder(structure);
                *///?} else {
                .registryOrThrow(Registries.STRUCTURE);
        for (var each : registry.entrySet())
            if (each.getKey().location().toString().equals(id))
                structure = each.getValue();
        if (structure == null)
            return List.of();
        var holder = registry.wrapAsHolder(structure);
                //?}
        var state = level.getChunkSource().getGeneratorState();
        Map<Long, Boolean> known = PLACED.computeIfAbsent(level, l -> new HashMap<>());
        List<Pos> out = new ArrayList<>();
        for (var placement : state.getPlacementsForStructure(holder)) {
            if (!(placement instanceof net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement spread))
                continue;
            int cellX = Math.floorDiv(from.x() >> 4, spread.spacing()), cellZ = Math.floorDiv(from.z() >> 4, spread.spacing()), cells = chunks / spread.spacing() + 1;
            for (int x = cellX - cells; x <= cellX + cells; x++)
                for (int z = cellZ - cells; z <= cellZ + cells; z++) {
                    ChunkPos chunk = spread.getPotentialStructureChunk(state.getLevelSeed(), x * spread.spacing(), z * spread.spacing());
                    Pos at = Pos.of(chunk.getMiddleBlockX(), 0, chunk.getMiddleBlockZ());
                    if (far(at, from) > (long) chunks * chunks * 256)
                        continue;
                    Structure kind = structure;
                    if (known.computeIfAbsent((long) at.x() << 32 | at.z() & 0xFFFFFFFFL, c -> isPlaced(level, chunk, kind, spread)))
                        out.add(at);
                }
        }
        out.sort(java.util.Comparator.comparingLong(each -> far(each, from)));
        return out;
    }

    private static long far(Pos a, Pos b) {
        long dx = a.x() - b.x(), dz = a.z() - b.z();
        return dx * dx + dz * dz;
    }

    private static boolean isPlaced(ServerLevel level, ChunkPos chunk, Structure structure, net.minecraft.world.level.levelgen.structure.placement.StructurePlacement placement) {
        var structures = level.structureManager();
        //? if >=1.21 {
        var found = structures.checkStructurePresence(chunk, structure, placement, false);
        //?} else {
        /*var found = structures.checkStructurePresence(chunk, structure, false);
        *///?}
        if (found == net.minecraft.world.level.levelgen.structure.StructureCheckResult.START_NOT_PRESENT)
            return false;
        //? if >=1.21 {
        ChunkAccess access = level.getChunk(chunk.getMinBlockX() >> 4, chunk.getMinBlockZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS);
        //?} else {
        /*ChunkAccess access = level.getChunk(chunk.getMinBlockX() >> 4, chunk.getMinBlockZ() >> 4, net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_STARTS);
        *///?}
        //? if >=26.4 {
        /*var start = structures.getStartForStructure(structure, access);
        *///?} else {
        var start = structures.getStartForStructure(net.minecraft.core.SectionPos.bottomOf(access), structure, access);
        //?}
        return start != null && !start.getPieces().isEmpty();
    }

    static final class Spot extends Structure {
        private final Kind kind;

        private Spot(Kind kind, StructureSettings settings) {
            super(settings);
            this.kind = kind;
        }

        @Override
        protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
            int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
            int surface = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
            Data of = new Data().putInt("x", x).putInt("z", z).putInt("surface", surface).putInt("lowest", lowest(context.heightAccessor()))
                    .putLong("seed", context.random().nextLong());
            return Optional.of(new GenerationStub(new BlockPos(x, surface, z), pieces -> pieces.addPiece(new Found(kind, of))));
        }

        @Override
        public StructureType<?> type() {
            return kind.type;
        }
    }

    /** One {@link NaturalSpec}, as the game wants to know it. */
    static final class Kind {
        final NaturalSpec spec;
        final StructureType<Spot> type;
        final StructurePieceType piece = (context, tag) -> new Found(this, tag);

        Kind(NaturalSpec spec) {
            this.spec = spec;
            var codec = Structure.simpleCodec(settings -> new Spot(this, settings));
            type = () -> codec;
        }

        NaturalSpec.Found found(Data of) {
            return spec.maker().at(of.getInt("x"), of.getInt("z"), of.getInt("surface"), of.getInt("lowest"), new Random(of.getLong("seed")));
        }
    }

    static final class Found extends StructurePiece {
        private static final String KEPT = "spot";
        private final Data of;
        private final NaturalSpec.Found found;

        Found(Kind kind, Data of) {
            super(kind.piece, 0, box(kind.found(of).box()));
            this.of = of;
            found = kind.found(of);
        }

        Found(Kind kind, CompoundTag tag) {
            super(kind.piece, tag);
            //? if >=26.1 {
            /*of = Nbt.fromNbt(tag.getCompoundOrEmpty(KEPT));
            *///?} else {
            of = Nbt.fromNbt(tag.getCompound(KEPT));
            //?}
            found = kind.found(of);
        }

        private static BoundingBox box(NaturalSpec.Box box) {
            return new BoundingBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.put(KEPT, Nbt.toNbt(of));
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox part, ChunkPos chunk, BlockPos pivot) {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            found.make(new Piece(part.minX(), part.minZ(), part.maxX(), part.maxZ()) {
                @Override
                public void put(int x, int y, int z, String block) {
                    level.setBlock(at.set(x, y, z), block(block), 2);
                }

                @Override
                public void dig(int x, int y, int z) {
                    BlockState there = level.getBlockState(at.set(x, y, z));
                    if (!there.isAir() && !there.is(Blocks.BEDROCK))
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            });
        }
    }

    // ── a world of its own ──

    static final class Generator extends ChunkGenerator {
        private final Own own;
        private volatile Consumer<Ground> land;

        private Generator(Own own, BiomeSource biomes) {
            super(biomes);
            this.own = own;
        }

        //? if >=1.21 {
        @Override
        protected MapCodec<? extends ChunkGenerator> codec() {
            return own.codec;
        }
        //?} else {
        /*@Override
        protected com.mojang.serialization.Codec<? extends ChunkGenerator> codec() {
            return own.codec;
        }
        *///?}

        private ChunkAccess filled(ChunkAccess chunk, RandomState random) {
            if (land == null)
                land = own.spec.land().of(random.getOrCreateRandomFactory(ModernScreens.id(own.spec.id())).at(0, 0, 0).nextLong());
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            //? if <26.4 {
            Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG), surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
            //?}
            int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
            land.accept(new Piece(x0, z0, x0 + 15, z0 + 15) {
                @Override
                public void put(int x, int y, int z, String block) {
                    BlockState state = block(block);
                    //? if >=26.1 {
                    /*chunk.setBlockState(at.set(x, y, z), state);
                    *///?} else {
                    chunk.setBlockState(at.set(x, y, z), state, false);
                    //?}
                    //? if <26.4 {
                    floor.update(x & 15, y, z & 15, state);
                    surface.update(x & 15, y, z & 15, state);
                    //?}
                }

                @Override
                public void dig(int x, int y, int z) {
                    throw new UnsupportedOperationException();
                }
            });
            return chunk;
        }

        //? if >=26.4 {
        /*@Override
        public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState random, StructureManager structures, WorldGenRegion region,
                                                           java.util.Set<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> biomes) {
            return CompletableFuture.completedFuture(filled(chunk, random));
        }

        @Override
        public void addDebugScreenInfo(java.util.function.BiConsumer<String, String> to, RandomState random, BlockPos pos,
                                       net.minecraft.world.level.levelgen.densityfunction.SamplerContext context) {
        }
        *///?} else {
        //? if >=1.21 {
        @Override
        public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        //?} else {
        /*@Override
        public CompletableFuture<ChunkAccess> fillFromNoise(java.util.concurrent.Executor by, Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        *///?}
            return CompletableFuture.completedFuture(filled(chunk, random));
        }

        //? if >=26.1 {
        /*@Override
        public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures, ChunkAccess chunk) {
        }
        *///?} else {
        @Override
        public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures, ChunkAccess chunk,
                                 GenerationStep.Carving step) {
        }
        //?}

        @Override
        public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
        }

        @Override
        public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
            return 0;
        }

        @Override
        public void addDebugScreenInfo(List<String> to, RandomState random, BlockPos pos) {
        }
        //?}

        @Override
        public void spawnOriginalMobs(WorldGenRegion region) {
        }

        @Override
        public int getGenDepth() {
            return own.spec.height();
        }

        @Override
        public int getSeaLevel() {
            return 0;
        }

        @Override
        public int getMinY() {
            return 0;
        }

        @Override
        public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
            //? if >=26.4 {
            /*return new NoiseColumn(0, 0);
            *///?} else {
            return new NoiseColumn(0, new BlockState[0]);
            //?}
        }
    }

    /** One {@link OwnWorldSpec}, as the game wants to know it. */
    static final class Own {
        final OwnWorldSpec spec;
        //? if >=1.21 {
        final MapCodec<Generator> codec = RecordCodecBuilder.mapCodec(
        //?} else {
        /*final com.mojang.serialization.Codec<Generator> codec = RecordCodecBuilder.create(
        *///?}
                i -> i.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(Generator::getBiomeSource)).apply(i, biomes -> new Generator(this, biomes)));

        Own(OwnWorldSpec spec) {
            this.spec = spec;
        }
    }
}
