package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BiFunction;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Face;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.look.Looks;
import com.lumina.bridge.port.World;

import net.minecraft.block.BlockSlab;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
//? if >=1.8 {
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import com.lumina.bridge.Positions;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
//?} else {
/*import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.world.IWorldAccess;
import net.minecraft.world.WorldSavedData;
*///?}

/** Blocks as structures see them, with the newest version's names for AE2's. */
public final class LegacyStructures implements Structures {
    static final LegacyStructures INSTANCE = new LegacyStructures();

    /** AE2's slabs: the newest version's names and this one's. The smooth quartz slab came later; the plain one is the nearest. */
    private static final Map<String, String> NAMES = new HashMap<>(), HERE = new HashMap<>();
    private static final String SMOOTH = "ae2:smooth_quartz_slab", PLAIN = "ae2:quartz_slab";

    static {
        //? if >=1.8 {
        for (String slab : new String[]{"sky_stone_brick_slab", "quartz_slab", "smooth_sky_stone_slab", "fluix_slab"})
            HERE.put("ae2:" + slab, "appliedenergistics2:" + slab);
        for (String block : new String[]{"fluix_block", "sky_stone_block", "smooth_sky_stone_block"})
            HERE.put("ae2:" + block, "appliedenergistics2:" + block);
        //?} else {
        /*HERE.put("ae2:sky_stone_block", "appliedenergistics2:tile.BlockSkyStone");
        HERE.put("ae2:fluix_block", "appliedenergistics2:tile.BlockFluix");
        HERE.put("ae2:sky_stone_brick_slab", "appliedenergistics2:tile.SkyStoneBrickSlabBlock");
        HERE.put(PLAIN, "appliedenergistics2:tile.QuartzSlabBlock");
        HERE.put("ae2:smooth_sky_stone_slab", "appliedenergistics2:tile.SkyStoneBlockSlabBlock");
        HERE.put("ae2:fluix_slab", "appliedenergistics2:tile.FluixSlabBlock");
        *///?}
        HERE.forEach((newest, here) -> NAMES.put(here, newest));
    }

    private record Watch(String name, BiFunction<World, Runnable, Watcher> each) {
    }

    private final class Watched {
        final WorldServer world;
        final List<Watcher> watchers = new ArrayList<>();
        /** What came from other threads waits for the tick. */
        final Queue<Pos> changed = new ConcurrentLinkedQueue<>();
        final Queue<int[]> chunks = new ConcurrentLinkedQueue<>();
        final Thread server = Thread.currentThread();

        Watched(WorldServer world) {
            this.world = world;
        }

        void changed(Pos pos) {
            if (Thread.currentThread() != server) {
                changed.add(pos);
                return;
            }
            Block now = at(world, pos);
            if (now != null)
                for (Watcher watcher : watchers)
                    watcher.changed(pos, now);
        }
    }

    private final List<Watch> watches = new ArrayList<>();
    private final Map<net.minecraft.world.World, Watched> worlds = new IdentityHashMap<>();
    //? if >=1.8 {
    private final Map<IBlockState, Block> known = new IdentityHashMap<>();
    //?} else {
    /*// by the block and its number
    private final Map<net.minecraft.block.Block, Block[]> known = new IdentityHashMap<>();
    *///?}

    private LegacyStructures() {
    }

    // ── the game's events ──

    void start() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(this);
        //? if <1.8
        //FMLCommonHandler.instance().bus().register(this);
    }

    private static net.minecraft.world.World of(WorldEvent event) {
        //? if >=1.8 {
        return event.getWorld();
        //?} else {
        /*return event.world;
        *///?}
    }

    @SubscribeEvent
    public void opened(WorldEvent.Load event) {
        if (!(of(event) instanceof WorldServer world) || worlds.containsKey(world))
            return;
        Watched watched = new Watched(world);
        for (Watch watch : watches) {
            Saved saved = Saved.of(world, ModId.ID + "_" + watch.name);
            Watcher watcher = watch.each.apply(Worlds.of(world), saved::markDirty);
            if (saved.read != null)
                watcher.load(saved.read);
            saved.watcher = watcher;
            watched.watchers.add(watcher);
        }
        worlds.put(world, watched);
        //? if >=1.8 {
        world.addEventListener(new Changes(watched));
        //?} else {
        /*world.addWorldAccess(new Changes(watched));
        *///?}
    }

    @SubscribeEvent
    public void closed(WorldEvent.Unload event) {
        Watched watched = worlds.remove(of(event));
        if (watched != null)
            watched.watchers.forEach(Watcher::closed);
    }

    @SubscribeEvent
    public void loaded(ChunkEvent.Load event) {
        Watched watched = worlds.get(of(event));
        if (watched != null)
            //? if >=1.8 {
            watched.chunks.add(new int[]{event.getChunk().x, event.getChunk().z});
            //?} else {
            /*watched.chunks.add(new int[]{event.getChunk().xPosition, event.getChunk().zPosition});
            *///?}
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        Watched watched = event.phase == TickEvent.Phase.END ? worlds.get(event.world) : null;
        if (watched == null)
            return;
        for (Pos pos; (pos = watched.changed.poll()) != null; )
            watched.changed(pos);
        for (int[] chunk; (chunk = watched.chunks.poll()) != null; )
            for (Watcher watcher : watched.watchers)
                watcher.loaded(chunk[0], chunk[1]);
        for (Watcher watcher : watched.watchers)
            watcher.tick();
    }

    // ── what players see ──

    @SubscribeEvent
    public void joined(PlayerEvent.PlayerLoggedInEvent event) {
        LegacyScreens.sync((EntityPlayerMP) event.player);
        arrived(event.player);
    }

    @SubscribeEvent
    public void moved(PlayerEvent.PlayerChangedDimensionEvent event) {
        arrived(event.player);
    }

    @SubscribeEvent
    public void respawned(PlayerEvent.PlayerRespawnEvent event) {
        arrived(event.player);
    }

    private void arrived(EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP to))
            return;
        LegacyScreens.send(to, new LegacyLooks.Told(null, null));
        //? if >=1.8 {
        Watched watched = worlds.get(to.world);
        //?} else {
        /*Watched watched = worlds.get(to.worldObj);
        *///?}
        if (watched != null)
            for (Watcher watcher : watched.watchers)
                watcher.shown().forEach((at, shown) -> LegacyScreens.send(to, new LegacyLooks.Told(at, shown)));
    }

    @Override
    public void show(World world, Pos structure, @Nullable Data shown) {
        for (Object player : world(world).playerEntities)
            if (player instanceof EntityPlayerMP to)
                LegacyScreens.send(to, new LegacyLooks.Told(structure, shown));
    }

    @Override
    public void tell(World world, Pos at, Data what) {
        show(world, at, new Data().put(LegacyLooks.SCENE, what));
    }

    @Override
    public void looks(Looks looks) {
        LegacyLooks.ROOM.set(looks);
    }

    // ── Structures ──

    @Override
    public void watch(String name, BiFunction<World, Runnable, Watcher> each) {
        watches.add(new Watch(name, each));
    }

    private static WorldServer world(World world) {
        return ((LegacyWorld) world).world;
    }

    static String id(net.minecraft.block.Block block) {
        //? if >=1.8 {
        String here = String.valueOf(net.minecraft.block.Block.REGISTRY.getNameForObject(block));
        //?} else {
        /*String here = String.valueOf(net.minecraft.block.Block.blockRegistry.getNameForObject(block));
        *///?}
        return NAMES.getOrDefault(here, here);
    }

    /** By the newest version's name. */
    static net.minecraft.block.Block block(String newest) {
        //? if >=1.8 {
        return net.minecraft.block.Block.REGISTRY.getObject(new ResourceLocation(HERE.getOrDefault(newest, newest)));
        //?} else {
        /*return (net.minecraft.block.Block) net.minecraft.block.Block.blockRegistry.getObject(newest.equals(SMOOTH_STONE) ? HERE.get(STONE) : HERE.getOrDefault(newest, newest));
        *///?}
    }

    //? if <1.8 {
    /*private static final String STONE = "ae2:sky_stone_block", SMOOTH_STONE = "ae2:smooth_sky_stone_block";

    // there both are one block
    static int number(String newest) {
        return newest.equals(SMOOTH_STONE) ? 1 : 0;
    }
    *///?}

    @Override
    public void load(World world, int chunkX, int chunkZ) {
        //? if >=1.8 {
        world(world).getChunkProvider().provideChunk(chunkX, chunkZ);
        //?} else {
        /*world(world).theChunkProviderServer.loadChunk(chunkX, chunkZ);
        *///?}
    }

    @Override
    public @Nullable Block at(World world, Pos pos) {
        return at(world(world), pos);
    }

    @Override
    public boolean isSolid(World in, Pos pos) {
        //? if >=1.8 {
        IBlockState state = world(in).getBlockState(Positions.toMc(pos));
        return state.isOpaqueCube();
        //?} else {
        /*return world(in).getBlock(pos.x(), pos.y(), pos.z()).isOpaqueCube();
        *///?}
    }

    @Override
    public @Nullable String erase(World in, Pos pos) {
        WorldServer world = world(in);
        if (!isLoaded(world, pos.x() >> 4, pos.z() >> 4))
            load(in, pos.x() >> 4, pos.z() >> 4);
        Block was = at(world, pos);
        //? if >=1.8 {
        net.minecraft.tileentity.TileEntity tile = world.getTileEntity(Positions.toMc(pos));
        if (was == null || world.isAirBlock(Positions.toMc(pos)))
            return null;
        //?} else {
        /*net.minecraft.tileentity.TileEntity tile = world.getTileEntity(pos.x(), pos.y(), pos.z());
        if (was == null || world.isAirBlock(pos.x(), pos.y(), pos.z()))
            return null;
        *///?}
        if (tile instanceof net.minecraft.inventory.IInventory inventory)
            for (int i = 0; i < inventory.getSizeInventory(); i++)
                inventory.setInventorySlotContents(i, Stacks.EMPTY);
        if (tile instanceof MachineTile machine)
            machine.vanish();
        //? if >=1.8 {
        world.setBlockState(Positions.toMc(pos), net.minecraft.init.Blocks.AIR.getDefaultState(), 2);
        //?} else {
        /*world.setBlock(pos.x(), pos.y(), pos.z(), net.minecraft.init.Blocks.air, 0, 2);
        *///?}
        return was.id();
    }

    @Override
    public boolean isOpen(World in, Pos pos) {
        WorldServer world = world(in);
        //? if >=1.8 {
        IBlockState state = world.getBlockState(Positions.toMc(pos));
        return state.getBlock().isAir(state, world, Positions.toMc(pos)) || state.getBlock() == net.minecraft.init.Blocks.WATER && state.getBlock().getMetaFromState(state) == 0;
        //?} else {
        /*net.minecraft.block.Block block = world.getBlock(pos.x(), pos.y(), pos.z());
        return block.isAir(world, pos.x(), pos.y(), pos.z()) || block == net.minecraft.init.Blocks.water && world.getBlockMetadata(pos.x(), pos.y(), pos.z()) == 0;
        *///?}
    }

    private static @Nullable Face front(net.minecraft.block.Block block, int number) {
        if (block instanceof Ours.Stairs)
            return Ours.leads(number);
        return !(block instanceof SpecBlock ours) ? null : ours.points() ? Face.values()[number % 6] : ours.turns() ? SpecBlock.front(number) : null;
    }

    private @Nullable Block at(WorldServer world, Pos pos) {
        if (pos.y() < 0 || pos.y() >= world.getHeight())
            return isLoaded(world, pos.x() >> 4, pos.z() >> 4) ? Block.AIR : null;
        //? if >=1.8 {
        Chunk chunk = world.getChunkProvider().getLoadedChunk(pos.x() >> 4, pos.z() >> 4);
        return chunk == null ? null : known.computeIfAbsent(chunk.getBlockState(Positions.toMc(pos)), LegacyStructures::seen);
        //?} else {
        /*if (!isLoaded(world, pos.x() >> 4, pos.z() >> 4))
            return null;
        net.minecraft.block.Block block = world.getBlock(pos.x(), pos.y(), pos.z());
        int number = world.getBlockMetadata(pos.x(), pos.y(), pos.z());
        Block[] numbers = known.computeIfAbsent(block, b -> new Block[16]);
        if (numbers[number & 15] == null)
            numbers[number & 15] = seen(block, number);
        return numbers[number & 15];
        *///?}
    }

    /** As structures see it; from any thread. */
    //? if >=1.8 {
    static Block seen(IBlockState state) {
        net.minecraft.block.Block block = state.getBlock();
        return new Block(id(block), front(block, block.getMetaFromState(state)), block instanceof Ours.Stairs ? (block.getMetaFromState(state) & 4) != 0 ? Half.UPPER : Half.LOWER
                : !(block instanceof BlockSlab slab) || slab.isDouble() ? Half.WHOLE
                : state.getValue(BlockSlab.HALF) == BlockSlab.EnumBlockHalf.TOP ? Half.UPPER : Half.LOWER);
    }
    //?} else {
    /*static Block seen(net.minecraft.block.Block block, int number) {
        return new Block(id(block), front(block, number), block instanceof Ours.Stairs ? (number & 4) != 0 ? Half.UPPER : Half.LOWER : !(block instanceof BlockSlab) || block.isOpaqueCube() ? Half.WHOLE
                : (number & 8) != 0 ? Half.UPPER : Half.LOWER);
    }
    *///?}

    @Override
    public boolean isLoaded(World world, int chunkX, int chunkZ) {
        return isLoaded(world(world), chunkX, chunkZ);
    }

    private static boolean isLoaded(WorldServer world, int chunkX, int chunkZ) {
        //? if >=1.8 {
        return world.getChunkProvider().getLoadedChunk(chunkX, chunkZ) != null;
        //?} else {
        /*return world.getChunkProvider().chunkExists(chunkX, chunkZ);
        *///?}
    }

    @Override
    public boolean place(World in, Pos pos, Block wanted) {
        WorldServer world = world(in);
        String here = HERE.getOrDefault(wanted.id(), wanted.id());
        if (pos.y() < 0 || pos.y() >= world.getHeight())
            return false;
        // the blocks beside it are told only of a machine: thousands of plain ones go in at once
        //? if >=1.8 {
        ResourceLocation id = new ResourceLocation(here);
        if (!net.minecraft.block.Block.REGISTRY.containsKey(id))
            return false;
        net.minecraft.block.Block block = net.minecraft.block.Block.REGISTRY.getObject(id);
        IBlockState state = block.getDefaultState();
        if (wanted.front() != null && block instanceof SpecBlock ours && ours.turns())
            state = state.withProperty(SpecBlock.FACING, Positions.toMc(wanted.front()));
        if (wanted.front() != null && block instanceof SpecBlock ours && ours.points())
            state = state.withProperty(SpecBlock.POINTS, Positions.toMc(wanted.front()));
        if (block instanceof Ours.Stairs)
            state = block.getStateFromMeta(Ours.number(wanted.front(), wanted.half() == Half.UPPER));
        if (wanted.half() != Half.WHOLE && block instanceof BlockSlab)
            state = state.withProperty(BlockSlab.HALF, wanted.half() == Half.UPPER ? BlockSlab.EnumBlockHalf.TOP : BlockSlab.EnumBlockHalf.BOTTOM);
        world.setBlockState(Positions.toMc(pos), state, block.hasTileEntity(state) ? 3 : 2);
        if (block instanceof SpecBlock ours)
            ours.raise(world, Positions.toMc(pos));
        //?} else {
        /*if (!net.minecraft.block.Block.blockRegistry.containsKey(here))
            return false;
        net.minecraft.block.Block block = (net.minecraft.block.Block) net.minecraft.block.Block.blockRegistry.getObject(here);
        int number = wanted.front() != null && block instanceof SpecBlock ours && (ours.turns() || ours.points()) ? wanted.front().ordinal()
                : block instanceof Ours.Stairs ? Ours.number(wanted.front(), wanted.half() == Half.UPPER) : wanted.half() == Half.UPPER && block instanceof BlockSlab ? 8 : 0;
        world.setBlock(pos.x(), pos.y(), pos.z(), block, number, block.hasTileEntity(number) ? 3 : 2);
        if (block instanceof SpecBlock ours)
            ours.raise(world, pos.x(), pos.y(), pos.z());
        *///?}
        // the game itself says nothing of a chunk that no player has been near yet
        if (worlds.containsKey(world))
            worlds.get(world).changed(pos);
        return true;
    }

    @Override
    public String named(String id) {
        return id.equals(SMOOTH) ? PLAIN : id;
    }

    @Override
    public com.lumina.bridge.key.@Nullable Key item(String id) {
        return LegacyItems.INSTANCE.named(HERE.getOrDefault(id, id));
    }

    /** Its picture on the sheet of them all; null when there is no such block. */
    @SideOnly(Side.CLIENT)
    static float @Nullable [] picture(Block of) {
        String here = HERE.getOrDefault(of.id(), of.id());
        //? if >=1.8 {
        net.minecraft.block.Block block = net.minecraft.block.Block.REGISTRY.getObject(new ResourceLocation(here));
        if (block == net.minecraft.init.Blocks.AIR)
            return null;
        net.minecraft.client.renderer.texture.TextureAtlasSprite picture = net.minecraft.client.Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes().getTexture(block.getDefaultState());
        //?} else {
        /*net.minecraft.block.Block block = (net.minecraft.block.Block) net.minecraft.block.Block.blockRegistry.getObject(here);
        net.minecraft.util.IIcon picture = block == null ? null : block.getIcon(2, 0);
        if ((block instanceof SpecBlock || block instanceof OwnController) && net.minecraft.item.Item.getItemFromBlock(block) != null) {      // one with a model
            com.gtnewhorizon.gtnhlib.client.model.ItemContext as = new com.gtnewhorizon.gtnhlib.client.model.ItemContext();
            as.set(new net.minecraft.item.ItemStack(block), new java.util.Random());
            as.quadFacing = com.gtnewhorizon.gtnhlib.client.renderer.cel.model.quad.properties.ModelQuadFacing.NEG_Z;
            com.gtnewhorizon.gtnhlib.client.model.baked.BakedModel model = com.gtnewhorizon.gtnhlib.client.model.loading.ModelRegistry.getBakedModel(as);
            picture = model.getParticle(as);
            for (com.gtnewhorizon.gtnhlib.client.renderer.cel.model.quad.ModelQuadView quad : model.getQuads(as))
                if (quad.celeritas$getSprite() instanceof net.minecraft.util.IIcon drawn) {
                    picture = drawn;
                    break;
                }
        }
        if (picture == null)
            return null;
        *///?}
        return new float[]{picture.getMinU(), picture.getMinV(), picture.getMaxU(), picture.getMaxV()};
    }

    @Override
    public int lowest(World world) {
        return 0;
    }

    @Override
    public int highest(World world) {
        return world(world).getHeight();
    }

    // ── saving ──

    /** Made by the game, by its name. */
    public static final class Saved extends WorldSavedData {
        private @Nullable Data read;
        private @Nullable Watcher watcher;

        public Saved(String name) {
            super(name);
        }

        static Saved of(WorldServer world, String name) {
            //? if >=1.8 {
            Saved saved = (Saved) world.getPerWorldStorage().getOrLoadData(Saved.class, name);
            //?} else {
            /*Saved saved = (Saved) world.perWorldStorage.loadData(Saved.class, name);
            *///?}
            if (saved == null) {
                saved = new Saved(name);
                //? if >=1.8 {
                world.getPerWorldStorage().setData(name, saved);
                //?} else {
                /*world.perWorldStorage.setData(name, saved);
                *///?}
            }
            return saved;
        }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            read = Nbt.fromNbt(tag.getCompoundTag("saved"));
        }

        private NBTTagCompound written() {
            Data out = new Data();
            if (watcher != null)
                watcher.save(out);
            return Nbt.toNbt(watcher == null && read != null ? read : out);
        }

        //? if >=1.8 {
        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            tag.setTag("saved", written());
            return tag;
        }
        //?} else {
        /*@Override
        public void writeToNBT(NBTTagCompound tag) {
            tag.setTag("saved", written());
        }
        *///?}
    }

    // ── changes: these versions tell of every block that players have to see anew ──

    //? if >=1.8 {
    private static final class Changes implements IWorldEventListener {
        private final Watched watched;

        Changes(Watched watched) {
            this.watched = watched;
        }

        @Override
        public void notifyBlockUpdate(net.minecraft.world.World world, BlockPos pos, IBlockState was, IBlockState now, int flags) {
            watched.changed(Positions.of(pos));
        }

        @Override
        public void notifyLightSet(BlockPos pos) {
        }

        @Override
        public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
        }

        @Override
        public void playSoundToAllNearExcept(@Nullable EntityPlayer player, SoundEvent sound, SoundCategory category, double x, double y, double z, float volume, float pitch) {
        }

        @Override
        public void playRecord(SoundEvent sound, BlockPos pos) {
        }

        @Override
        public void spawnParticle(int id, boolean always, double x, double y, double z, double dx, double dy, double dz, int... with) {
        }

        @Override
        public void spawnParticle(int id, boolean always, boolean few, double x, double y, double z, double dx, double dy, double dz, int... with) {
        }

        @Override
        public void onEntityAdded(Entity entity) {
        }

        @Override
        public void onEntityRemoved(Entity entity) {
        }

        @Override
        public void broadcastSound(int id, BlockPos pos, int data) {
        }

        @Override
        public void playEvent(EntityPlayer player, int type, BlockPos pos, int data) {
        }

        @Override
        public void sendBlockBreakProgress(int breaker, BlockPos pos, int progress) {
        }
    }
    //?} else {
    /*private static final class Changes implements IWorldAccess {
        private final Watched watched;

        Changes(Watched watched) {
            this.watched = watched;
        }

        @Override
        public void markBlockForUpdate(int x, int y, int z) {
            watched.changed(Pos.of(x, y, z));
        }

        @Override
        public void markBlockForRenderUpdate(int x, int y, int z) {
        }

        @Override
        public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
        }

        @Override
        public void playSound(String sound, double x, double y, double z, float volume, float pitch) {
        }

        @Override
        public void playSoundToNearExcept(EntityPlayer player, String sound, double x, double y, double z, float volume, float pitch) {
        }

        @Override
        public void spawnParticle(String particle, double x, double y, double z, double dx, double dy, double dz) {
        }

        @Override
        public void onEntityCreate(Entity entity) {
        }

        @Override
        public void onEntityDestroy(Entity entity) {
        }

        @Override
        public void playRecord(String record, int x, int y, int z) {
        }

        @Override
        public void broadcastSound(int id, int x, int y, int z, int data) {
        }

        @Override
        public void playAuxSFX(EntityPlayer player, int type, int x, int y, int z, int data) {
        }

        @Override
        public void destroyBlockPartially(int breaker, int x, int y, int z, int progress) {
        }

        @Override
        public void onStaticEntitiesChanged() {
        }
    }
    *///?}
}
