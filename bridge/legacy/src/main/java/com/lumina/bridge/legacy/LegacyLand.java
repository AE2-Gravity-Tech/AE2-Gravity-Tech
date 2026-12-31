package com.lumina.bridge.legacy;

import com.lumina.bridge.Pos;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.Ground;
import com.lumina.bridge.content.NaturalSpec;
import com.lumina.bridge.content.OwnWorldSpec;

import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.DimensionManager;
//? if >=1.8 {
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DimensionType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
//?} else {
/*import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.init.Blocks;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.util.Vec3;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManagerHell;
*///?}

/** What the mod adds to the making of the land. */
public final class LegacyLand {
    /** The worlds of the mod's own, by the number they got. */
    private static final Map<Integer, OwnWorldSpec> OWN = new HashMap<>();
    private static final String[] GAMES = {"minecraft:the_nether", "minecraft:overworld", "minecraft:the_end"};
    private static final String OTHER = "dimension:";

    private LegacyLand() {
    }

    // ── worlds by name ──

    public static String name(int number) {
        OwnWorldSpec own = OWN.get(number);
        return own != null ? ModId.ID + ":" + own.id() : number >= -1 && number <= 1 ? GAMES[number + 1] : OTHER + number;
    }

    public static @Nullable WorldServer world(String name) {
        for (Integer number : ids())
            if (name(number).equals(name)) {
                if (DimensionManager.getWorld(number) == null)
                    DimensionManager.initDimension(number);
                return DimensionManager.getWorld(number);
            }
        return null;
    }

    private static List<Integer> ids() {
        List<Integer> out = new ArrayList<>();
        for (Integer number : DimensionManager.getStaticDimensionIDs())
            out.add(number);
        return out;
    }

    // ── here and there in the overworld ──

    /** As newer games spread structures: one in each square of {@code spacing} chunks, and not within {@code separation} of its far edges. */
    static final class Spots implements IWorldGenerator {
        private final NaturalSpec spec;
        private final int spacing, separation, salt;

        Spots(NaturalSpec spec) {
            this.spec = spec;
            try (Reader in = new InputStreamReader(LegacyLand.class.getResourceAsStream("/" + ModId.ID + "/structure_set/" + spec.id() + ".json"), StandardCharsets.UTF_8)) {
                JsonObject placed = new JsonParser().parse(in).getAsJsonObject().getAsJsonObject("placement");
                spacing = placed.get("spacing").getAsInt();
                separation = placed.get("separation").getAsInt();
                salt = placed.get("salt").getAsInt();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        /** Where the one of that square of chunks is. */
        Pos in(long seed, int x, int z) {
            Random random = new Random(x * 341873128712L + z * 132897987541L + seed + salt);
            return Pos.of((x * spacing + random.nextInt(spacing - separation)) * 16 + 16, 0, (z * spacing + random.nextInt(spacing - separation)) * 16 + 16);
        }

        boolean isIn(World world) {
            //? if >=1.8 {
            boolean here = world.provider.getDimension() == 0;
            //?} else {
            /*boolean here = world.provider.dimensionId == 0;
            *///?}
            return here && world.getWorldInfo().getTerrainType() != WorldType.FLAT && world.getWorldInfo().isMapFeaturesEnabled();
        }

        boolean isHere(long seed, int chunkX, int chunkZ) {
            int x = Math.floorDiv(chunkX, spacing), z = Math.floorDiv(chunkZ, spacing);
            Random random = new Random(x * 341873128712L + z * 132897987541L + seed + salt);
            return chunkX == x * spacing + random.nextInt(spacing - separation) && chunkZ == z * spacing + random.nextInt(spacing - separation);
        }

        //? if >=1.8 {
        @Override
        public void generate(Random random, int chunkX, int chunkZ, World world, IChunkGenerator generator, IChunkProvider provider) {
            boolean here = world.provider.getDimension() == 0;
        //?} else {
        /*@Override
        public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider generator, IChunkProvider provider) {
            boolean here = world.provider.dimensionId == 0;
        *///?}
            if (here && world.getWorldInfo().getTerrainType() != WorldType.FLAT && world.getWorldInfo().isMapFeaturesEnabled() && isHere(world.getSeed(), chunkX, chunkZ))
                make(world, chunkX * 16 + 16, chunkZ * 16 + 16, random);
        }

        /** The two chunks to each side of there are made. */
        void make(World world, int x, int z, Random random) {
            //? if >=1.8 {
            int surface = world.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z)).getY() - 1;
            //?} else {
            /*int surface = world.getTopSolidOrLiquidBlock(x, z) - 1;
            *///?}
            spec.maker().at(x, z, surface, 0, random).make(new Ground() {
                @Override
                public int minX() {
                    return x - NaturalSpec.REACH;
                }

                @Override
                public int maxX() {
                    return x + NaturalSpec.REACH;
                }

                @Override
                public int minZ() {
                    return z - NaturalSpec.REACH;
                }

                @Override
                public int maxZ() {
                    return z + NaturalSpec.REACH;
                }

                @Override
                public void put(int bx, int by, int bz, String block) {
                    //? if >=1.8 {
                    world.setBlockState(new BlockPos(bx, by, bz), LegacyStructures.block(block).getDefaultState(), 2);
                    //?} else {
                    /*world.setBlock(bx, by, bz, LegacyStructures.block(block), LegacyStructures.number(block), 2);
                    *///?}
                }

                @Override
                public void dig(int bx, int by, int bz) {
                    //? if >=1.8 {
                    BlockPos at = new BlockPos(bx, by, bz);
                    if (!world.isAirBlock(at) && world.getBlockState(at).getBlock() != Blocks.BEDROCK)
                        world.setBlockState(at, Blocks.AIR.getDefaultState(), 2);
                    //?} else {
                    /*if (!world.isAirBlock(bx, by, bz) && world.getBlock(bx, by, bz) != Blocks.bedrock)
                        world.setBlock(bx, by, bz, Blocks.air, 0, 2);
                    *///?}
                }
            });
        }
    }

    static final Map<String, Spots> SPOTS = new HashMap<>();

    /** One of them there, whatever the chances. */
    public static void make(String id, World world, int x, int z) {
        SPOTS.get(id.substring(id.indexOf(':') + 1)).make(world, x, z, new Random(x));
    }

    /** The nearest first. */
    static List<Pos> spots(String id, WorldServer world, Pos from, int chunks) {
        Spots of = SPOTS.get(id.substring(id.indexOf(':') + 1));
        List<Pos> out = new ArrayList<>();
        if (of == null || !of.isIn(world))
            return out;
        int cellX = Math.floorDiv(from.x() >> 4, of.spacing), cellZ = Math.floorDiv(from.z() >> 4, of.spacing), cells = chunks / of.spacing + 1;
        for (int x = cellX - cells; x <= cellX + cells; x++)
            for (int z = cellZ - cells; z <= cellZ + cells; z++) {
                Pos at = of.in(world.getSeed(), x, z);
                if (far(at, from) <= (long) chunks * chunks * 256)
                    out.add(at);
            }
        out.sort(java.util.Comparator.comparingLong(each -> far(each, from)));
        return out;
    }

    private static long far(Pos a, Pos b) {
        long dx = a.x() - b.x(), dz = a.z() - b.z();
        return dx * dx + dz * dz;
    }

    static void add(NaturalSpec spec) {
        Spots spots = new Spots(spec);
        SPOTS.put(spec.id(), spots);
        GameRegistry.registerWorldGenerator(spots, 0);
    }

    // ── a world of its own ──

    /** Under its number, or the next that no other mod has. */
    static void add(OwnWorldSpec spec) {
        int number = spec.number();
        while (DimensionManager.isDimensionRegistered(number))
            number++;
        OWN.put(number, spec);
        //? if >=1.8 {
        DimensionManager.registerDimension(number, DimensionType.register(ModId.ID + "_" + spec.id(), "_" + spec.id(), number, Own.class, false));
        //?} else {
        /*DimensionManager.registerProviderType(number, Own.class, false);
        DimensionManager.registerDimension(number, number);
        *///?}
    }

    /** Made by the game; which it is, its number says. */
    public static final class Own extends WorldProvider {
        /** How bright the darkest is, as newer games' ambient light. */
        private static final float DARKEST = 0.35f, MIDNIGHT = 0.5f;

        private OwnWorldSpec spec() {
            //? if >=1.8 {
            return OWN.get(getDimension());
            //?} else {
            /*return OWN.get(dimensionId);
            *///?}
        }

        //? if >=1.8 {
        @Override
        protected void init() {
            hasSkyLight = false;
            biomeProvider = new BiomeProviderSingle(Biomes.VOID);
        }

        @Override
        public DimensionType getDimensionType() {
            return DimensionManager.getProviderType(getDimension());
        }

        @Override
        public IChunkGenerator createChunkGenerator() {
            return new Land(world, spec());
        }

        @Override
        public Vec3d getFogColor(float turn, float partial) {
            return Vec3d.ZERO;
        }
        //?} else {
        /*@Override
        protected void registerWorldChunkManager() {
            hasNoSky = true;
            worldChunkMgr = new WorldChunkManagerHell(BiomeGenBase.sky, 0);
        }

        @Override
        public String getDimensionName() {
            return ModId.ID + "_" + spec().id();
        }

        @Override
        public IChunkProvider createChunkGenerator() {
            return new Land(worldObj, spec());
        }

        @Override
        public Vec3 getFogColor(float turn, float partial) {
            return Vec3.createVectorHelper(0, 0, 0);
        }
        *///?}

        @Override
        protected void generateLightBrightnessTable() {
            for (int i = 0; i < lightBrightnessTable.length; i++) {
                float dark = 1 - i / 15f;
                lightBrightnessTable[i] = (1 - dark) / (dark * 3 + 1) * (1 - DARKEST) + DARKEST;
            }
        }

        @Override
        @SideOnly(Side.CLIENT)
        public net.minecraftforge.client.IRenderHandler getSkyRenderer() {
            if (super.getSkyRenderer() == null)
                setSkyRenderer(SceneRenderer.sky(spec().sky()));
            return super.getSkyRenderer();
        }

        @Override
        public float calculateCelestialAngle(long time, float partial) {
            return MIDNIGHT;
        }

        @Override
        public boolean isSurfaceWorld() {
            return false;
        }

        @Override
        public boolean canRespawnHere() {
            return false;
        }
    }

    private static final class Land implements
            //? if >=1.8 {
            IChunkGenerator {
            //?} else {
            /*IChunkProvider {
            *///?}
        private final World world;
        private final OwnWorldSpec spec;
        private final Consumer<Ground> land;

        Land(World world, OwnWorldSpec spec) {
            this.world = world;
            this.spec = spec;
            land = spec.land().of(world.getSeed());
        }

        /** What is put in one chunk. */
        private abstract static class Piece implements Ground {
            private final int x, z;

            Piece(int chunkX, int chunkZ) {
                x = chunkX * 16;
                z = chunkZ * 16;
            }

            @Override
            public int minX() {
                return x;
            }

            @Override
            public int maxX() {
                return x + 15;
            }

            @Override
            public int minZ() {
                return z;
            }

            @Override
            public int maxZ() {
                return z + 15;
            }

            @Override
            public void dig(int bx, int by, int bz) {
                throw new UnsupportedOperationException();
            }
        }

        //? if >=1.8 {
        @Override
        public Chunk generateChunk(int chunkX, int chunkZ) {
            ChunkPrimer made = new ChunkPrimer();
            Map<String, IBlockState> known = new HashMap<>();
            land.accept(new Piece(chunkX, chunkZ) {
                @Override
                public void put(int x, int y, int z, String block) {
                    made.setBlockState(x & 15, y, z & 15, known.computeIfAbsent(block, b -> LegacyStructures.block(b).getDefaultState()));
                }
            });
            Chunk chunk = new Chunk(world, made, chunkX, chunkZ);
            java.util.Arrays.fill(chunk.getBiomeArray(), (byte) Biome.getIdForBiome(Biomes.VOID));
            chunk.generateSkylightMap();
            return chunk;
        }

        @Override
        public void populate(int chunkX, int chunkZ) {
        }

        @Override
        public boolean generateStructures(Chunk chunk, int chunkX, int chunkZ) {
            return false;
        }

        @Override
        public List<Biome.SpawnListEntry> getPossibleCreatures(EnumCreatureType type, BlockPos pos) {
            return Collections.emptyList();
        }

        @Override
        public @Nullable BlockPos getNearestStructurePos(World in, String name, BlockPos pos, boolean unexplored) {
            return null;
        }

        @Override
        public void recreateStructures(Chunk chunk, int chunkX, int chunkZ) {
        }

        @Override
        public boolean isInsideStructure(World in, String name, BlockPos pos) {
            return false;
        }
        //?} else {
        /*@Override
        public Chunk provideChunk(int chunkX, int chunkZ) {
            int height = spec.height();
            Block[] blocks = new Block[16 * 16 * height];
            byte[] numbers = new byte[blocks.length];
            land.accept(new Piece(chunkX, chunkZ) {
                @Override
                public void put(int x, int y, int z, String block) {
                    int at = ((x & 15) * 16 + (z & 15)) * height + y;
                    blocks[at] = LegacyStructures.block(block);
                    numbers[at] = (byte) LegacyStructures.number(block);
                }
            });
            Chunk chunk = new Chunk(world, blocks, numbers, chunkX, chunkZ);
            java.util.Arrays.fill(chunk.getBiomeArray(), (byte) BiomeGenBase.sky.biomeID);
            chunk.generateSkylightMap();
            return chunk;
        }

        @Override
        public Chunk loadChunk(int chunkX, int chunkZ) {
            return provideChunk(chunkX, chunkZ);
        }

        @Override
        public boolean chunkExists(int chunkX, int chunkZ) {
            return true;
        }

        @Override
        public void populate(IChunkProvider in, int chunkX, int chunkZ) {
        }

        @Override
        public boolean saveChunks(boolean all, IProgressUpdate shown) {
            return true;
        }

        @Override
        public boolean unloadQueuedChunks() {
            return false;
        }

        @Override
        public boolean canSave() {
            return true;
        }

        @Override
        public String makeString() {
            return spec.id();
        }

        @Override
        public List<?> getPossibleCreatures(EnumCreatureType type, int x, int y, int z) {
            return Collections.emptyList();
        }

        @Override
        public @Nullable ChunkPosition func_147416_a(World in, String name, int x, int y, int z) {
            return null;
        }

        @Override
        public int getLoadedChunkCount() {
            return 0;
        }

        @Override
        public void recreateStructures(int chunkX, int chunkZ) {
        }

        @Override
        public void saveExtraData() {
        }
        *///?}
    }
}
