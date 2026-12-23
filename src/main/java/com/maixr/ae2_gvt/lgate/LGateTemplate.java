package com.maixr.ae2_gvt.lgate;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.lumina.ae2_gvt.AE2GravityTech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * The L-Gate framework, loaded from {@code data/ae2_gvt/structure/l_gate.nbt}: a 17x42x17 structure
 * anchored at the {@code l_gates} core. Only block ids matter for validation; the 26 invisible
 * {@code stellar_hole_part} cells and all air cells are ignored. The NBT's saved block states are
 * used as the target states for placement, the lumina-multiblock builder and formation correction.
 */
public final class LGateTemplate {
    private static final String CORE_ID = "ae2_gvt:l_gates";
    private static final String PLACEHOLDER_ID = "ae2_gvt:stellar_hole_part";
    private static final String OLD_CONDUIT_ID = "ae2_gvt:l_gate_conduit";
    private static final String CONDUIT_ID = "ae2_gvt:l_gate_constrainer";
    private static final String RESOURCE = "/data/ae2_gvt/structure/l_gate.nbt";

    public record Cell(int x, int y, int z, String blockId, int palette) {
        public BlockPos offset(BlockPos core) {
            return core.offset(x, y, z);
        }

        public boolean isCore() {
            return x == 0 && y == 0 && z == 0;
        }
    }

    public record Missing(BlockPos pos, String blockId) {
    }

    private static final class PaletteEntry {
        final String name;
        final Map<String, String> properties;
        BlockState resolved;

        PaletteEntry(String name, Map<String, String> properties) {
            this.name = name;
            this.properties = properties;
        }
    }

    private static final List<PaletteEntry> PALETTE = new ArrayList<>();
    /** All non-air, non-placeholder cells, including the core at (0,0,0). */
    public static final List<Cell> REQUIRED;
    /** The 26 invisible cells around the core; generated but never required by validation. */
    public static final List<Cell> PLACEHOLDERS;
    private static final Map<String, Integer> FIRST_PALETTE = new HashMap<>();
    private static final Map<String, Block> BLOCK_CACHE = new HashMap<>();

    static {
        List<Cell> required = new ArrayList<>();
        List<Cell> placeholders = new ArrayList<>();
        try {
            CompoundTag root = readNbt();
            ListTag paletteTag = root.getList("palette", Tag.TAG_COMPOUND);
            ListTag blocksTag = root.getList("blocks", Tag.TAG_COMPOUND);
            ListTag sizeTag = root.getList("size", Tag.TAG_INT);
            int sizeX = sizeTag.size() >= 3 ? sizeTag.getInt(0) : 17;
            int sizeY = sizeTag.size() >= 3 ? sizeTag.getInt(1) : 42;
            int sizeZ = sizeTag.size() >= 3 ? sizeTag.getInt(2) : 17;
            for (int i = 0; i < paletteTag.size(); i++) {
                CompoundTag entry = paletteTag.getCompound(i);
                String name = translate(entry.getString("Name"));
                Map<String, String> props = new LinkedHashMap<>();
                CompoundTag propTag = entry.getCompound("Properties");
                for (String key : propTag.getAllKeys())
                    props.put(key, propTag.getString(key));
                PALETTE.add(new PaletteEntry(name, props));
                FIRST_PALETTE.putIfAbsent(name, i);
            }
            int coreX = 8, coreY = 20, coreZ = 8;
            boolean foundCore = false;
            for (int i = 0; i < blocksTag.size(); i++) {
                CompoundTag blockTag = blocksTag.getCompound(i);
                int state = blockTag.getInt("state");
                ListTag posTag = blockTag.getList("pos", Tag.TAG_INT);
                if (posTag.size() < 3)
                    continue;
                int x = posTag.getInt(0), y = posTag.getInt(1), z = posTag.getInt(2);
                String name = state >= 0 && state < PALETTE.size() ? PALETTE.get(state).name : "minecraft:air";
                if (CORE_ID.equals(name) && !foundCore) {
                    coreX = x;
                    coreY = y;
                    coreZ = z;
                    foundCore = true;
                }
            }
            for (int i = 0; i < blocksTag.size(); i++) {
                CompoundTag blockTag = blocksTag.getCompound(i);
                int state = blockTag.getInt("state");
                if (state < 0 || state >= PALETTE.size())
                    continue;
                PaletteEntry entry = PALETTE.get(state);
                if ("minecraft:air".equals(entry.name) || entry.name == null)
                    continue;
                ListTag posTag = blockTag.getList("pos", Tag.TAG_INT);
                if (posTag.size() < 3)
                    continue;
                int x = posTag.getInt(0) - coreX;
                int y = posTag.getInt(1) - coreY;
                int z = posTag.getInt(2) - coreZ;
                if (PLACEHOLDER_ID.equals(entry.name)) {
                    placeholders.add(new Cell(x, y, z, entry.name, state));
                } else {
                    required.add(new Cell(x, y, z, entry.name, state));
                }
            }
            AE2GravityTech.LOGGER.info("[L-Gate] template loaded: {}x{}x{}, {} required cells (incl. core), {} placeholders",
                    sizeX, sizeY, sizeZ, required.size(), placeholders.size());
        } catch (Throwable t) {
            AE2GravityTech.LOGGER.error("[L-Gate] failed to load l_gate.nbt framework", t);
        }
        REQUIRED = List.copyOf(required);
        PLACEHOLDERS = List.copyOf(placeholders);
    }

    private LGateTemplate() {
    }

    private static CompoundTag readNbt() throws Exception {
        try (InputStream in = LGateTemplate.class.getResourceAsStream(RESOURCE)) {
            if (in == null)
                throw new IllegalStateException("missing resource " + RESOURCE);
            return NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        }
    }

    private static String translate(String name) {
        if (OLD_CONDUIT_ID.equals(name))
            return CONDUIT_ID;
        return name;
    }

    /** The canonical target state for a palette entry, resolved after block registration. */
    private static BlockState resolve(PaletteEntry entry) {
        if (entry.resolved != null)
            return entry.resolved;
        Block block = block(entry.name);
        if (block == null) {
            entry.resolved = Blocks.AIR.defaultBlockState();
            return entry.resolved;
        }
        BlockState state = block.defaultBlockState();
        for (Map.Entry<String, String> e : entry.properties.entrySet()) {
            Property<?> property = block.getStateDefinition().getProperty(e.getKey());
            if (property == null)
                continue;
            Optional<?> value = property.getValue(e.getValue());
            if (value.isPresent())
                state = setProperty(state, property, value.get());
        }
        entry.resolved = state;
        return state;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState setProperty(BlockState state, Property<?> property, Object value) {
        return state.setValue((Property) property, (Comparable) value);
    }

    public static Block block(String id) {
        if (id == null)
            return null;
        return BLOCK_CACHE.computeIfAbsent(id, key -> {
            ResourceLocation rl = ResourceLocation.tryParse(key);
            if (rl == null)
                return null;
            return BuiltInRegistries.BLOCK.get(rl);
        });
    }

    public static BlockState targetState(Cell cell) {
        if (cell == null || cell.palette < 0 || cell.palette >= PALETTE.size())
            return null;
        return resolve(PALETTE.get(cell.palette));
    }

    /** First saved state for a block id, used as the builder/projection suggestion. */
    public static BlockState exampleState(String blockId) {
        Integer index = FIRST_PALETTE.get(translate(blockId));
        if (index != null)
            return resolve(PALETTE.get(index));
        Block block = block(blockId);
        return block == null ? Blocks.AIR.defaultBlockState() : block.defaultBlockState();
    }

    private static boolean matches(BlockState state, String blockId) {
        Block block = block(blockId);
        return block != null && state.is(block);
    }

    public static boolean isComplete(Level level, BlockPos core) {
        if (!level.getBlockState(core).is(block(CORE_ID)))
            return false;
        for (Cell c : REQUIRED) {
            if (c.isCore())
                continue;
            if (!matches(level.getBlockState(c.offset(core)), c.blockId))
                return false;
        }
        return true;
    }

    public static List<Missing> missing(Level level, BlockPos core) {
        List<Missing> missing = new ArrayList<>();
        for (Cell c : REQUIRED) {
            BlockPos at = c.offset(core);
            if (!matches(level.getBlockState(at), c.blockId))
                missing.add(new Missing(at, c.blockId));
        }
        return missing;
    }

    /** Places every required cell except the core. */
    public static void placeFull(Level level, BlockPos core) {
        for (Cell c : REQUIRED) {
            if (c.isCore())
                continue;
            BlockState state = targetState(c);
            if (state != null)
                level.setBlock(c.offset(core), state, 2);
        }
    }

    /** Deterministic ruin: keeps the core and placeholders, drops about a third of the other 390 cells. */
    public static void placeRuin(Level level, BlockPos core, int index) {
        for (Cell c : REQUIRED) {
            if (c.isCore())
                continue;
            if (missingAt(c, index))
                continue;
            BlockState state = targetState(c);
            if (state != null)
                level.setBlock(c.offset(core), state, 2);
        }
    }

    private static boolean missingAt(Cell c, int index) {
        int h = 31 * c.x + 17 * c.y + 13 * c.z + 97 * index;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return (h & 0x7fffffff) % 100 < 34;
    }

    /** Kept for deterministic debugging/tests: number of required cells a ruin leaves standing. */
    public static int standingCells(int index) {
        int standing = 0;
        for (Cell c : REQUIRED) {
            if (c.isCore() || !missingAt(c, index))
                standing++;
        }
        return standing;
    }

    /** Re-applies the saved NBT states to present cells; same-block updates keep block entity data. */
    public static void autoCorrect(Level level, BlockPos core) {
        for (Cell c : REQUIRED) {
            BlockPos at = c.offset(core);
            BlockState current = level.getBlockState(at);
            if (!matches(current, c.blockId))
                continue;
            BlockState target = targetState(c);
            if (target == null || current == target || current.equals(target))
                continue;
            level.setBlock(at, target, 2);
        }
    }

    public static int requiredCount() {
        return REQUIRED.size();
    }

    public static BlockPos cellPos(Cell c, BlockPos core) {
        return c.offset(core);
    }
}
