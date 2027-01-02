package com.lumina.bridge.modern;

import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.look.Looks;
import com.lumina.bridge.port.World;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
//? if >=26.1 {
/*import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedDataType;
*///?} elif >=1.21 {
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
//? if >=1.21 {
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
//?} else {
/*import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BiFunction;

/** Blocks as structures see them. The names are this version's own. */
public final class ModernStructures implements Structures {
    static final ModernStructures INSTANCE = new ModernStructures();

    private record Watch(String name, BiFunction<World, Runnable, Watcher> each) {
    }

    /** What came from other threads, which chunks do and some mods, waits for the tick. */
    private static final class Watched {
        final List<Watcher> watchers = new ArrayList<>();
        final Queue<Long> changed = new ConcurrentLinkedQueue<>(), chunks = new ConcurrentLinkedQueue<>();
    }

    private final List<Watch> watches = new ArrayList<>();
    private final Map<ServerLevel, Watched> levels = new ConcurrentHashMap<>();
    /** One for each state there is, server thread only. */
    private final Map<BlockState, Block> known = new IdentityHashMap<>();

    private ModernStructures() {
    }

    // ── the game's events ──

    void start() {
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> arrived(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> arrived(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> arrived(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((LevelEvent.Load e) -> opened(e.getLevel()));
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> closed(e.getLevel()));
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> tick(e.getLevel()));
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> loaded(e.getLevel(), e.getChunk().getPos()));
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> arrived(e.getEntity()));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> arrived(e.getEntity()));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> arrived(e.getEntity()));
        MinecraftForge.EVENT_BUS.addListener((LevelEvent.Load e) -> opened(e.getLevel()));
        MinecraftForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> closed(e.getLevel()));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END)
                tick(e.level);
        });
        MinecraftForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> loaded(e.getLevel(), e.getChunk().getPos()));
        *///?}
    }

    private void opened(Object level) {
        if (!(level instanceof ServerLevel server))
            return;
        Watched watched = new Watched();
        for (Watch watch : watches) {
            Saved saved = Saved.of(server, watch.name);
            Watcher watcher = watch.each.apply(Worlds.of(server), saved::setDirty);
            if (saved.read != null)
                watcher.load(saved.read);
            saved.watcher = watcher;
            watched.watchers.add(watcher);
        }
        levels.put(server, watched);
    }

    private void closed(Object level) {
        Watched watched = level instanceof ServerLevel server ? levels.remove(server) : null;
        if (watched != null)
            watched.watchers.forEach(Watcher::closed);
    }

    private void loaded(Object level, ChunkPos chunk) {
        Watched watched = level instanceof ServerLevel server ? levels.get(server) : null;
        if (watched != null)
            //? if >=26.1 {
            /*watched.chunks.add(chunk.pack());
            *///?} else {
            watched.chunks.add(chunk.toLong());
            //?}
    }

    private void tick(Object level) {
        Watched watched = level instanceof ServerLevel server ? levels.get(server) : null;
        if (watched == null)
            return;
        Long next;
        while ((next = watched.changed.poll()) != null) {
            Pos pos = new Pos(next);
            Block now = at((ServerLevel) level, pos);
            if (now != null)
                for (Watcher watcher : watched.watchers)
                    watcher.changed(pos, now);
        }
        while ((next = watched.chunks.poll()) != null)
            for (Watcher watcher : watched.watchers)
                watcher.loaded((int) (long) next, (int) (next >> 32));
        for (Watcher watcher : watched.watchers)
            watcher.tick();
    }

    /** From every change of a block in a level's chunk. */
    public static void changed(ServerLevel level, BlockPos at, BlockState now) {
        Watched watched = INSTANCE.levels.get(level);
        if (watched == null)
            return;
        if (!level.getServer().isSameThread()) {
            watched.changed.add(at.asLong());
            return;
        }
        Pos pos = Positions.of(at);
        Block block = INSTANCE.block(now);
        for (Watcher watcher : watched.watchers)
            watcher.changed(pos, block);
    }

    // ── what players see ──

    private void arrived(Player player) {
        if (!(player instanceof ServerPlayer to))
            return;
        ModernLooks.send(to, ModernLooks.Told.NONE);
        Watched watched = levels.get((ServerLevel) to.level());
        if (watched != null)
            for (Watcher watcher : watched.watchers)
                watcher.shown().forEach((at, shown) -> ModernLooks.send(to, new ModernLooks.Told(at, shown)));
    }

    @Override
    public void show(World world, Pos structure, @Nullable Data shown) {
        for (ServerPlayer player : level(world).players())
            ModernLooks.send(player, new ModernLooks.Told(structure, shown));
    }

    @Override
    public void tell(World world, Pos at, Data what) {
        show(world, at, new Data().put(ModernLooks.SCENE, what));
    }

    @Override
    public void looks(Looks looks) {
        ModernLooks.ROOM.set(looks);
    }

    // ── Structures ──

    @Override
    public void watch(String name, BiFunction<World, Runnable, Watcher> each) {
        watches.add(new Watch(name, each));
    }

    private static ServerLevel level(World world) {
        return ((ModernWorld) world).level();
    }

    @Override
    public @Nullable Block at(World world, Pos pos) {
        return at(level(world), pos);
    }

    private @Nullable Block at(ServerLevel level, Pos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x() >> 4, pos.z() >> 4);
        return chunk == null ? null : block(chunk.getBlockState(Positions.toMc(pos)));
    }

    private static com.lumina.bridge.@Nullable Face front(BlockState state) {
        if (state.getBlock() instanceof Ours && state.hasProperty(SpecBlock.LOOKS))
            return Positions.of(state.getValue(SpecBlock.LOOKS));
        return state.getBlock() instanceof Ours && state.hasProperty(SpecBlock.FACING) ? Positions.of(state.getValue(SpecBlock.FACING)) : null;
    }

    @Override
    public boolean isSolid(World world, Pos pos) {
        BlockState state = level(world).getBlockState(Positions.toMc(pos));
        return state.isSolid() && state.getFluidState().isEmpty();
    }

    @Override
    public @Nullable String erase(World world, Pos pos) {
        ServerLevel level = level(world);
        BlockPos at = Positions.toMc(pos);
        BlockState was = level.getBlockState(at);
        if (was.isAir())
            return null;
        if (was.hasBlockEntity() && level.getBlockEntity(at) instanceof net.minecraft.world.Clearable contents)
            contents.clearContent();
        if (level.getBlockEntity(at) instanceof MachineEntity machine)
            machine.vanish();
        level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
        return BuiltInRegistries.BLOCK.getKey(was.getBlock()).toString();
    }

    @Override
    public boolean isOpen(World world, Pos pos) {
        return net.minecraft.world.level.block.BuddingAmethystBlock.canClusterGrowAtState(level(world).getBlockState(Positions.toMc(pos)));
    }

    private Block block(BlockState state) {
        return known.computeIfAbsent(state, ModernStructures::seen);
    }

    /** As structures see it; from any thread. */
    public static Block seen(BlockState s) {
        return new Block(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(),
                front(s),
                s.getBlock() instanceof Ours.Stairs ? s.getValue(net.minecraft.world.level.block.StairBlock.HALF)
                        == net.minecraft.world.level.block.state.properties.Half.TOP ? Half.UPPER : Half.LOWER
                        : !s.hasProperty(SlabBlock.TYPE) || s.getValue(SlabBlock.TYPE) == SlabType.DOUBLE ? Half.WHOLE
                        : s.getValue(SlabBlock.TYPE) == SlabType.TOP ? Half.UPPER : Half.LOWER);
    }

    @Override
    public boolean isLoaded(World world, int chunkX, int chunkZ) {
        return level(world).getChunkSource().getChunkNow(chunkX, chunkZ) != null;
    }

    @Override
    public void load(World world, int chunkX, int chunkZ) {
        level(world).getChunk(chunkX, chunkZ);
    }

    /** As it stands by itself; null when there is no such block here. */
    public static @Nullable BlockState state(Block block) {
        //? if >=26.1 {
        /*Identifier id = Identifier.tryParse(block.id());
        *///?} else {
        ResourceLocation id = ResourceLocation.tryParse(block.id());
        //?}
        if (id == null || !BuiltInRegistries.BLOCK.containsKey(id))
            return null;
        //? if >=26.1 {
        /*BlockState state = BuiltInRegistries.BLOCK.getValue(id).defaultBlockState();
        *///?} else {
        BlockState state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        //?}
        if (block.front() != null && state.hasProperty(SpecBlock.FACING))
            state = state.setValue(SpecBlock.FACING, Positions.toMc(block.front()));
        if (block.front() != null && state.getBlock() instanceof Ours && state.hasProperty(SpecBlock.LOOKS))
            state = state.setValue(SpecBlock.LOOKS, Positions.toMc(block.front()));
        if (block.half() == Half.UPPER && state.getBlock() instanceof Ours.Stairs)
            state = state.setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
        if (block.half() != Half.WHOLE && state.hasProperty(SlabBlock.TYPE))
            state = state.setValue(SlabBlock.TYPE, block.half() == Half.UPPER ? SlabType.TOP : SlabType.BOTTOM);
        return state;
    }

    @Override
    public boolean place(World world, Pos pos, Block block) {
        BlockState state = pos.y() < lowest(world) || pos.y() >= highest(world) ? null : state(block);
        if (state == null)
            return false;
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED))
            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED,
                    level(world).getFluidState(Positions.toMc(pos)).getType() == net.minecraft.world.level.material.Fluids.WATER);
        // the blocks beside it are told only of a machine and of stairs, which turn by them: thousands of plain ones go in at once
        level(world).setBlock(Positions.toMc(pos), state, state.hasBlockEntity() || state.getBlock() instanceof Ours.Stairs ? net.minecraft.world.level.block.Block.UPDATE_ALL
                : net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        if (state.getBlock() instanceof SpecBlock ours)
            ours.raise(level(world), Positions.toMc(pos));
        return true;
    }

    @Override
    public String named(String id) {
        return id;
    }

    @Override
    public com.lumina.bridge.key.@Nullable Key item(String id) {
        return new ModernItems().named(id);
    }

    @Override
    public int lowest(World world) {
        //? if >=26.1 {
        /*return level(world).getMinY();
        *///?} else {
        return level(world).getMinBuildHeight();
        //?}
    }

    @Override
    public int highest(World world) {
        return lowest(world) + level(world).getHeight();
    }

    // ── saving ──

    private static final class Saved extends SavedData {
        /** As it was, until there is a watcher. */
        private final @Nullable Data read;
        private @Nullable Watcher watcher;

        private Saved(@Nullable Data read) {
            this.read = read;
        }

        private CompoundTag written() {
            Data out = new Data();
            if (watcher != null)
                watcher.save(out);
            return Nbt.toNbt(watcher == null && read != null ? read : out);
        }

        //? if >=26.1 {
        /*static Saved of(ServerLevel level, String name) {
            return level.getDataStorage().computeIfAbsent(new SavedDataType<>(Identifier.fromNamespaceAndPath(ModId.ID, name), () -> new Saved(null),
                    CompoundTag.CODEC.xmap(tag -> new Saved(Nbt.fromNbt(tag)), Saved::written)));
        }
        *///?} elif >=1.21 {
        static Saved of(ServerLevel level, String name) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(() -> new Saved(null), (tag, registries) -> new Saved(Nbt.fromNbt(tag))),
                    ModId.ID + "_" + name);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            return tag.merge(written());
        }
        //?} else {
        /*static Saved of(ServerLevel level, String name) {
            return level.getDataStorage().computeIfAbsent(tag -> new Saved(Nbt.fromNbt(tag)), () -> new Saved(null), ModId.ID + "_" + name);
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            return tag.merge(written());
        }
        *///?}
    }
}
