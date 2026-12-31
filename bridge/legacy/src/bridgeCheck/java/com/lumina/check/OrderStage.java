package com.lumina.check;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.legacy.Worlds;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.IGridHost;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.storage.ITerminalHost;
import appeng.container.implementations.ContainerCraftConfirm;
import appeng.container.implementations.ContainerCraftingStatus;
import appeng.container.implementations.CraftingCPUStatus;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEInventory;
import appeng.api.storage.data.IAEItemStack;
import appeng.tile.misc.TileInterface;
import appeng.tile.storage.TileDrive;
//? if >=1.8 {
import appeng.api.networking.IGrid;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.util.AEPartLocation;
import appeng.me.helpers.MachineSource;
import appeng.me.helpers.PlayerSource;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.items.IItemHandler;
//?} else {
/*import appeng.api.networking.IGrid;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.security.PlayerSource;
import net.minecraft.inventory.IInventory;
import net.minecraftforge.common.util.ForgeDirection;
*///?}

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.util.FakePlayerFactory;

/** {@link OrderCheck}'s network, of the older AE2's blocks: an ME interface has the patterns there. */
final class OrderStage implements OrderCheck.Stage {
    private static final Map<String, String> NAMES = new HashMap<>();

    static {
        //? if >=1.8 {
        NAMES.put("oak_log", "log");
        NAMES.put("oak_planks", "planks");
        NAMES.put("battery", "appliedenergistics2:energy_cell");
        NAMES.put("energy", "appliedenergistics2:creative_energy_cell");
        NAMES.put("drive", "appliedenergistics2:drive");
        NAMES.put("provider", "appliedenergistics2:interface");
        NAMES.put("assembler", "appliedenergistics2:molecular_assembler");
        NAMES.put("cell", "appliedenergistics2:storage_cell_64k");
        NAMES.put("terminal", "appliedenergistics2:chest");
        NAMES.put("pattern", "appliedenergistics2:encoded_pattern");
        NAMES.put("cpu", "appliedenergistics2:crafting_storage_1k");
        NAMES.put("wrench", "appliedenergistics2:certus_quartz_wrench");
        //?} else {
        /*NAMES.put("oak_log", "log");
        NAMES.put("oak_planks", "planks");
        NAMES.put("battery", "appliedenergistics2:tile.BlockEnergyCell");
        NAMES.put("energy", "appliedenergistics2:tile.BlockCreativeEnergyCell");
        NAMES.put("drive", "appliedenergistics2:tile.BlockDrive");
        NAMES.put("provider", "appliedenergistics2:tile.BlockInterface");
        NAMES.put("assembler", "appliedenergistics2:tile.BlockMolecularAssembler");
        NAMES.put("cell", "appliedenergistics2:item.ItemBasicStorageCell.64k");
        NAMES.put("terminal", "appliedenergistics2:tile.BlockChest");
        NAMES.put("pattern", "appliedenergistics2:item.ItemEncodedPattern");
        NAMES.put("cpu", "appliedenergistics2:tile.BlockCraftingStorage");
        NAMES.put("wrench", "appliedenergistics2:item.ToolCertusQuartzWrench");
        *///?}
    }

    private final WorldServer world;
    private ContainerCraftConfirm confirm;
    private ContainerCraftingStatus status;

    OrderStage(WorldServer world) {
        this.world = world;
    }

    private static ItemStack stack(String name, int count) {
        ItemStack stack = GameCheck.stack(NAMES.getOrDefault(name, name), 0);
        //? if >=1.11 {
        stack.setCount(count);
        //?} else {
        /*stack.stackSize = count;
        *///?}
        return stack;
    }

    @Override
    public Key item(String name) {
        if (name.equals("singularity"))
            return Keys.of(appeng.api.AEApi.instance().definitions().materials().singularity().maybeStack(1).get());
        return Keys.of(stack(name, 1));
    }

    private static Key pattern(boolean crafting, ItemStack out, ItemStack... in) {
        NBTTagList from = new NBTTagList(), to = new NBTTagList();
        for (int i = 0; i < 9; i++)
            from.appendTag(i < in.length && in[i] != null ? in[i].writeToNBT(new NBTTagCompound()) : new NBTTagCompound());
        to.appendTag(out.writeToNBT(new NBTTagCompound()));
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("in", from);
        tag.setTag("out", to);
        tag.setBoolean("crafting", crafting);
        tag.setBoolean("substitute", false);
        ItemStack pattern = stack("pattern", 1);
        pattern.setTagCompound(tag);
        return Keys.of(pattern);
    }

    @Override
    public Key recipe(String made, int count, String... grid) {
        ItemStack[] in = new ItemStack[9];
        for (int i = 0; i < grid.length; i++)
            in[i] = grid[i] == null ? null : stack(grid[i], 1);
        return pattern(true, stack(made, count), in);
    }

    @Override
    public Key forMachine(String in, int howMany, String out, int made) {
        return pattern(false, stack(out, made), stack(in, howMany));
    }

    private TileEntity tile(Pos pos) {
        //? if >=1.8 {
        return world.getTileEntity(new BlockPos(pos.x(), pos.y(), pos.z()));
        //?} else {
        /*return world.getTileEntity(pos.x(), pos.y(), pos.z());
        *///?}
    }

    @Override
    public void cell(Pos pos) {
        //? if >=1.8 {
        IItemHandler cells = ((TileDrive) tile(pos)).getInternalInventory();
        if (!cells.insertItem(0, stack("cell", 1), false).isEmpty())
            throw new AssertionError("the drive takes no cell");
        //?} else {
        /*((IInventory) tile(pos)).setInventorySlotContents(0, stack("cell", 1));
        *///?}
    }

    @Override
    public void cell(Pos pos, int slot, Key cell) {
        //? if >=1.8 {
        ((net.minecraftforge.items.IItemHandlerModifiable) ((TileDrive) tile(pos)).getInternalInventory()).setStackInSlot(slot, cell == null ? ItemStack.EMPTY : cell.handle(Keys.ItemHandle.class).toStack(1));
        //?} else {
        /*((IInventory) tile(pos)).setInventorySlotContents(slot, cell == null ? null : cell.handle(Keys.ItemHandle.class).toStack(1));
        *///?}
    }

    @Override
    public boolean inDrive(Pos pos, int slot) {
        //? if >=1.8 {
        return !((TileDrive) tile(pos)).getInternalInventory().getStackInSlot(slot).isEmpty();
        //?} else {
        /*return ((IInventory) tile(pos)).getStackInSlot(slot) != null;
        *///?}
    }

    @Override
    public com.lumina.bridge.content.Wearer wearer(Pos at, Key... worn) {
        EntityPlayerMP player = player();
        player.setPosition(at.x() + 0.5, at.y(), at.z() + 0.5);
        for (int i = 0; i < 4; i++) {
            ItemStack stack = i < worn.length ? worn[i].handle(Keys.ItemHandle.class).toStack(1) : null;
            //? if >=1.8 {
            player.inventory.armorInventory.set(3 - i, stack == null ? ItemStack.EMPTY : stack);
            //?} else {
            /*player.inventory.armorInventory[3 - i] = stack;
            *///?}
        }
        return com.lumina.bridge.legacy.Wearers.of(player);
    }

    @Override
    public void wearerTick() {
        player().ticksExisted++;
        com.lumina.bridge.legacy.Wearers.tick(player());
    }

    @Override
    public float strike(String how, float amount) {
        //? if >=1.8 {
        net.minecraft.util.DamageSource by = how.equals("fire") ? net.minecraft.util.DamageSource.ON_FIRE : net.minecraft.util.DamageSource.MAGIC;
        //?} else {
        /*net.minecraft.util.DamageSource by = how.equals("fire") ? net.minecraft.util.DamageSource.onFire : net.minecraft.util.DamageSource.magic;
        *///?}
        return how.equals("fall") ? com.lumina.bridge.legacy.Wearers.lands(player()) ? 0 : amount : com.lumina.bridge.legacy.Wearers.hurt(player(), by, amount);
    }

    @Override
    public void patterns(Pos provider, List<Key> patterns) {
        TileInterface tile = (TileInterface) tile(provider);
        for (int i = 0; i < patterns.size(); i++) {
            ItemStack pattern = patterns.get(i).handle(Keys.ItemHandle.class).toStack(1);
            //? if >=1.8 {
            if (!tile.getInventoryByName("patterns").insertItem(i, pattern, false).isEmpty())
                throw new AssertionError("the interface takes no pattern");
            //?} else {
            /*IInventory slots = tile.getInventoryByName("patterns");
            slots.setInventorySlotContents(i, pattern);
            *///?}
        }
    }

    @Override
    public HostNode host(Pos pos, NetworkHost host) {
        return Worlds.host(Worlds.of(world), pos, host);
    }

    private IGrid grid(Pos pos) {
        //? if >=1.8 {
        return ((IGridHost) tile(pos)).getGridNode(AEPartLocation.UP).getGrid();
        //?} else {
        /*return ((IGridHost) tile(pos)).getGridNode(ForgeDirection.UP).getGrid();
        *///?}
    }

    private IMEInventory<IAEItemStack> storage(Pos pos) {
        IStorageGrid storage = grid(pos).getCache(IStorageGrid.class);
        //? if >=1.8 {
        return storage.getInventory(AEApi.instance().storage().<IAEItemStack, IItemStorageChannel>getStorageChannel(IItemStorageChannel.class));
        //?} else {
        /*return storage.getItemInventory();
        *///?}
    }

    private static IAEItemStack stack(Key key, long amount) {
        ItemStack one = key.handle(Keys.ItemHandle.class).toStack(1);
        //? if >=1.8 {
        IAEItemStack s = AEApi.instance().storage().<IAEItemStack, IItemStorageChannel>getStorageChannel(IItemStorageChannel.class).createStack(one);
        //?} else {
        /*IAEItemStack s = AEApi.instance().storage().createItemStack(one);
        *///?}
        s.setStackSize(amount);
        return s;
    }

    @Override
    public long stored(Pos pos, Key key) {
        IAEItemStack out = storage(pos).extractItems(stack(key, Integer.MAX_VALUE), Actionable.SIMULATE, new MachineSource((IActionHost) tile(pos)));
        return out == null ? 0 : out.getStackSize();
    }

    @Override
    public long store(Pos pos, Key key, long amount) {
        IAEItemStack rest = storage(pos).injectItems(stack(key, amount), Actionable.MODULATE, new MachineSource((IActionHost) tile(pos)));
        return amount - (rest == null ? 0 : rest.getStackSize());
    }

    @Override
    public boolean isOnline(Pos pos) {
        //? if >=1.8 {
        return tile(pos) instanceof IGridHost && ((IGridHost) tile(pos)).getGridNode(AEPartLocation.UP) != null
                && ((IGridHost) tile(pos)).getGridNode(AEPartLocation.UP).isActive();
        //?} else {
        /*return tile(pos) instanceof IGridHost && ((IGridHost) tile(pos)).getGridNode(ForgeDirection.UP) != null
                && ((IGridHost) tile(pos)).getGridNode(ForgeDirection.UP).isActive();
        *///?}
    }

    @Override
    public void load(Pos pos, int blocks) {
        ForgeChunkManager.Ticket ticket = null;
        int left = 0;
        for (int x = pos.x() - blocks >> 4; x <= pos.x() + blocks >> 4; x++)
            for (int z = pos.z() - blocks >> 4; z <= pos.z() + blocks >> 4; z++) {
                if (left == 0) {
                    ticket = ForgeChunkManager.requestTicket(GameCheck.self, world, ForgeChunkManager.Type.NORMAL);
                    left = ticket.getChunkListDepth();
                }
                left--;
                //? if >=1.8 {
                ForgeChunkManager.forceChunk(ticket, new net.minecraft.util.math.ChunkPos(x, z));
                //?} else {
                /*ForgeChunkManager.forceChunk(ticket, new net.minecraft.world.ChunkCoordIntPair(x, z));
                *///?}
            }
    }

    @Override
    public void command(String words, Pos at) {
        net.minecraft.command.ICommandSender operator = (net.minecraft.command.ICommandSender) java.lang.reflect.Proxy.newProxyInstance(OrderStage.class.getClassLoader(),
                new Class<?>[]{net.minecraft.command.ICommandSender.class}, (self, method, given) -> {
                    //? if >=1.8 {
                    if (method.getReturnType() == BlockPos.class)
                        return new BlockPos(at.x(), at.y(), at.z());
                    //?} else {
                    /*if (method.getReturnType() == net.minecraft.util.ChunkCoordinates.class)
                        return new net.minecraft.util.ChunkCoordinates(at.x(), at.y(), at.z());
                    *///?}
                    return net.minecraft.world.World.class.isAssignableFrom(method.getReturnType()) ? world : method.getReturnType() == boolean.class ? (Object) true
                            : method.getReturnType() == String.class ? "check" : null;
                });
        //? if >=1.8 {
        world.getMinecraftServer().getCommandManager().executeCommand(operator, words);
        //?} else {
        /*net.minecraft.server.MinecraftServer.getServer().getCommandManager().executeCommand(operator, words);
        *///?}
    }

    /** Number 16 of the parts: a glass cable of no colour. */
    @Override
    public void cable(Pos below, Pos pos) {
        //? if >=1.8 {
        AEApi.instance().partHelper().placeBus(GameCheck.stack("appliedenergistics2:part", 16), new BlockPos(below.x(), below.y(), below.z()),
                net.minecraft.util.EnumFacing.UP, FakePlayerFactory.getMinecraft(world), net.minecraft.util.EnumHand.MAIN_HAND, world);
        //?} else {
        /*// it goes where the player looks: from above, down onto the block
        net.minecraftforge.common.util.FakePlayer player = FakePlayerFactory.getMinecraft(world);
        player.setLocationAndAngles(below.x() + 0.5, below.y() + 2, below.z() + 0.5, 0, 90);
        AEApi.instance().partHelper().placeBus(GameCheck.stack("appliedenergistics2:item.ItemMultiPart", 16), below.x(), below.y(), below.z(), 1, player, world);
        *///?}
    }

    private com.lumina.bridge.legacy.TerminalPart part(Pos cable) {
        //? if >=1.8 {
        return (com.lumina.bridge.legacy.TerminalPart) ((appeng.api.parts.IPartHost) tile(cable)).getPart(AEPartLocation.SOUTH);
        //?} else {
        /*return (com.lumina.bridge.legacy.TerminalPart) ((appeng.api.parts.IPartHost) tile(cable)).getPart(ForgeDirection.SOUTH);
        *///?}
    }

    @Override
    public void part(Pos cable, com.lumina.bridge.Face side, String id) {
        ItemStack item = GameCheck.stack(id, 0);
        //? if >=1.8 {
        ((appeng.api.parts.IPartHost) tile(cable)).addPart(item, AEPartLocation.fromOrdinal(side.ordinal()), player(), net.minecraft.util.EnumHand.MAIN_HAND);
        //?} else {
        /*((appeng.api.parts.IPartHost) tile(cable)).addPart(item, ForgeDirection.getOrientation(side.ordinal()), player());
        *///?}
    }

    @Override
    public Key water() {
        return Keys.of(new net.minecraftforge.fluids.FluidStack(net.minecraftforge.fluids.FluidRegistry.WATER, 1));
    }

    private appeng.container.implementations.ContainerPatternTerm open(Pos cable) {
        player().setPosition(cable.x() + 0.5, cable.y(), cable.z() + 2.5);
        return com.lumina.bridge.legacy.LegacyScreens.open(player(), part(cable));
    }

    private static ItemStack blank() {
        //? if >=1.8 {
        return AEApi.instance().definitions().materials().blankPattern().maybeStack(1).get();
        //?} else {
        /*return AEApi.instance().definitions().materials().blankPattern().maybeStack(1).get();
        *///?}
    }

    private void slot(Pos cable, int number, ItemStack stack) {
        //? if >=1.8 {
        ((net.minecraftforge.items.IItemHandlerModifiable) part(cable).getInventoryByName("pattern")).setStackInSlot(number, stack == null ? ItemStack.EMPTY : stack);
        //?} else {
        /*part(cable).getInventoryByName("pattern").setInventorySlotContents(number, stack);
        *///?}
    }

    /** Where a recipe has no name its product has to do; so it is for AE2's inscriber. */
    @Override
    public boolean hasRecipe(String name) {
        String made = "ae2_gvt:" + name.substring(name.lastIndexOf('/') + 1).replace("_from_block", "").replace("_from_interface", "");
        Key product = com.lumina.ae2_gvt.hub.Hub.items.named(made);
        for (appeng.api.features.IInscriberRecipe recipe : appeng.api.AEApi.instance().registries().inscriber().getRecipes())
            if (Keys.of(recipe.getOutput()).equals(product))
                return true;
        if (name.endsWith("_dust") && !name.contains("alloy"))
            return grinds(com.lumina.ae2_gvt.hub.Hub.items.named(made.replace("_dust", "_crystal")), product);
        //? if >=1.8 {
        return net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.containsKey(new net.minecraft.util.ResourceLocation("ae2_gvt", name));
        //?} else {
        /*for (Object each : net.minecraft.item.crafting.CraftingManager.getInstance().getRecipeList())
            if (((net.minecraft.item.crafting.IRecipe) each).getRecipeOutput() != null && Keys.of(((net.minecraft.item.crafting.IRecipe) each).getRecipeOutput()).equals(product))
                return true;
        return false;
        *///?}
    }

    private static boolean grinds(Key in, Key product) {
        ItemStack stack = in.handle(Keys.ItemHandle.class).toStack(1);
        appeng.api.features.IGrinderRegistry grinder = appeng.api.AEApi.instance().registries().grinder();
        return grinder.getRecipeForInput(stack) != null && Keys.of(grinder.getRecipeForInput(stack).getOutput()).equals(product);
    }

    @Override
    public com.lumina.bridge.network.NetworkPattern.Stack crafted(Key... grid) {
        net.minecraft.inventory.InventoryCrafting laid = new net.minecraft.inventory.InventoryCrafting(new appeng.container.ContainerNull(), 3, 3);
        for (int i = 0; i < grid.length; i++)
            if (grid[i] != null)
                laid.setInventorySlotContents(i, grid[i].handle(Keys.ItemHandle.class).toStack(1));
        //? if >=1.8 {
        ItemStack made = net.minecraft.item.crafting.CraftingManager.findMatchingResult(laid, world);
        return made.isEmpty() ? null : new com.lumina.bridge.network.NetworkPattern.Stack(Keys.of(made), made.getCount());
        //?} else {
        /*ItemStack made = net.minecraft.item.crafting.CraftingManager.getInstance().findMatchingRecipe(laid, world);
        return made == null ? null : new com.lumina.bridge.network.NetworkPattern.Stack(Keys.of(made), made.stackSize);
        *///?}
    }

    @Override
    public java.util.Map<Key, Long> drops(Pos pos, boolean silk) {
        java.util.Map<Key, Long> out = new java.util.HashMap<>();
        //? if >=1.8 {
        BlockPos at = new BlockPos(pos.x(), pos.y(), pos.z());
        net.minecraft.block.state.IBlockState state = world.getBlockState(at);
        if (silk && state.getBlock().canSilkHarvest(world, at, state, player())) {
            out.put(Keys.of(new ItemStack(state.getBlock())), 1L);
            return out;
        }
        net.minecraft.util.NonNullList<ItemStack> all = net.minecraft.util.NonNullList.create();
        state.getBlock().getDrops(all, world, at, state, 0);
        for (ItemStack each : all)
            out.merge(Keys.of(each), (long) each.getCount(), Long::sum);
        //?} else {
        /*net.minecraft.block.Block block = world.getBlock(pos.x(), pos.y(), pos.z());
        int number = world.getBlockMetadata(pos.x(), pos.y(), pos.z());
        if (silk && block.canSilkHarvest(world, player(), pos.x(), pos.y(), pos.z(), number)) {
            out.put(Keys.of(new ItemStack(block)), 1L);
            return out;
        }
        for (ItemStack each : block.getDrops(world, pos.x(), pos.y(), pos.z(), number, 0))
            out.merge(Keys.of(each), (long) each.stackSize, Long::sum);
        *///?}
        return out;
    }

    @Override
    public void randomTick(Pos pos) {
        //? if >=1.8 {
        BlockPos at = new BlockPos(pos.x(), pos.y(), pos.z());
        world.getBlockState(at).getBlock().randomTick(world, at, world.getBlockState(at), world.rand);
        //?} else {
        /*world.getBlock(pos.x(), pos.y(), pos.z()).updateTick(world, pos.x(), pos.y(), pos.z(), world.rand);
        *///?}
    }

    @Override
    public void explode(Pos pos, float power) {
        world.createExplosion(null, pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, power, true);
    }

    @Override
    public com.lumina.bridge.port.World other(String name, Pos pos) {
        com.lumina.bridge.port.World other = com.lumina.bridge.legacy.Worlds.of(com.lumina.bridge.legacy.LegacyLand.world(name));
        if (other == null)
            throw new AssertionError("no world " + name);
        net.minecraftforge.common.ForgeChunkManager.Ticket ticket = ForgeChunkManager.requestTicket(GameCheck.self, com.lumina.bridge.legacy.LegacyLand.world(name), ForgeChunkManager.Type.NORMAL);
        //? if >=1.8 {
        ForgeChunkManager.forceChunk(ticket, new net.minecraft.util.math.ChunkPos(pos.x() >> 4, pos.z() >> 4));
        //?} else {
        /*ForgeChunkManager.forceChunk(ticket, new net.minecraft.world.ChunkCoordIntPair(pos.x() >> 4, pos.z() >> 4));
        *///?}
        return other;
    }

    @Override
    public void natural(String id, Pos pos) {
        com.lumina.bridge.legacy.LegacyLand.make(id, world, pos.x(), pos.z());
    }

    /** It is an item here. */
    @Override
    public void holdsMatter(Pos pos) {
    }

    @Override
    public long charge(Pos pos, int energy) {
        //? if >=1.8 {
        return tile(pos).getCapability(net.minecraftforge.energy.CapabilityEnergy.ENERGY, net.minecraft.util.EnumFacing.UP).receiveEnergy(energy, false);
        //?} else {
        /*return ((com.lumina.bridge.legacy.MachineTile) tile(pos)).receiveEnergy(ForgeDirection.UP, energy, false);
        *///?}
    }

    @Override
    public long draw(Pos pos, int energy) {
        //? if >=1.8 {
        return tile(pos).getCapability(net.minecraftforge.energy.CapabilityEnergy.ENERGY, net.minecraft.util.EnumFacing.UP).extractEnergy(energy, false);
        //?} else {
        /*return ((com.lumina.bridge.legacy.MachineTile) tile(pos)).extractEnergy(ForgeDirection.UP, energy, false);
        *///?}
    }

    @Override
    public boolean hand(Pos pos, Key pattern) {
        ItemStack item = pattern.handle(Keys.ItemHandle.class).toStack(1);
        appeng.api.networking.crafting.ICraftingPatternDetails details = ((appeng.api.implementations.ICraftingPatternItem) item.getItem()).getPatternForItem(item, world);
        appeng.api.implementations.tiles.ICraftingMachine machine = (appeng.api.implementations.tiles.ICraftingMachine) tile(pos);
        //? if >=1.8 {
        return machine.acceptsPlans() && machine.pushPattern(details, null, net.minecraft.util.EnumFacing.UP);
        //?} else {
        /*return machine.acceptsPlans() && machine.pushPattern(details, null, ForgeDirection.UP);
        *///?}
    }

    private void click(EntityPlayerMP player, Pos pos) {
        //? if >=1.8 {
        net.minecraftforge.common.ForgeHooks.onRightClickBlock(player, net.minecraft.util.EnumHand.MAIN_HAND, new BlockPos(pos.x(), pos.y(), pos.z()), net.minecraft.util.EnumFacing.UP,
                new net.minecraft.util.math.Vec3d(0.5, 0.5, 0.5));
        //?} else {
        /*net.minecraftforge.event.ForgeEventFactory.onPlayerInteract(player, net.minecraftforge.event.entity.player.PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
                pos.x(), pos.y(), pos.z(), 1, world);
        *///?}
    }

    @Override
    public void copy(Pos from, Pos to) {
        EntityPlayerMP player = player();
        //? if >=1.8 {
        ItemStack card = appeng.api.AEApi.instance().definitions().items().memoryCard().maybeStack(1).get();
        //?} else {
        /*ItemStack card = (ItemStack) appeng.api.AEApi.instance().definitions().items().memoryCard().maybeStack(1).get();
        *///?}
        player.inventory.setInventorySlotContents(player.inventory.currentItem, card);
        player.setSneaking(true);
        click(player, from);
        player.setSneaking(false);
        click(player, to);
        //? if >=1.8 {
        player.inventory.setInventorySlotContents(player.inventory.currentItem, ItemStack.EMPTY);
        //?} else {
        /*player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
        *///?}
    }

    @Override
    public int pocket(Key key, int count) {
        net.minecraft.entity.player.InventoryPlayer slots = player().inventory;
        int had = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack there = slots.getStackInSlot(i);
            //? if >=1.8 {
            if (there.isEmpty() || !Keys.of(there).equals(key))
                continue;
            had += there.getCount();
            slots.setInventorySlotContents(i, ItemStack.EMPTY);
            //?} else {
            /*if (there == null || !Keys.of(there).equals(key))
                continue;
            had += there.stackSize;
            slots.setInventorySlotContents(i, null);
            *///?}
        }
        if (count > 0)
            slots.setInventorySlotContents(20, key.handle(Keys.ItemHandle.class).toStack(count));
        return had;
    }

    @Override
    public void wrench(Pos pos) {
        EntityPlayerMP player = player();
        player.setSneaking(true);
        //? if >=1.8 {
        player.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, stack("wrench", 1));
        net.minecraftforge.common.ForgeHooks.onRightClickBlock(player, net.minecraft.util.EnumHand.MAIN_HAND, new BlockPos(pos.x(), pos.y(), pos.z()), net.minecraft.util.EnumFacing.UP,
                new net.minecraft.util.math.Vec3d(0.5, 0.5, 0.5));
        player.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, ItemStack.EMPTY);
        //?} else {
        /*player.inventory.setInventorySlotContents(player.inventory.currentItem, stack("wrench", 1));
        net.minecraftforge.event.ForgeEventFactory.onPlayerInteract(player, net.minecraftforge.event.entity.player.PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
                pos.x(), pos.y(), pos.z(), 1, world);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
        *///?}
        player.setSneaking(false);
    }

    private boolean marks;

    @Override
    public void marks(boolean on) {
        marks = on;
    }

    @Override
    public Key write(Pos cable, Key machine, com.lumina.bridge.network.NetworkPattern.Stack[] in, com.lumina.bridge.network.NetworkPattern.Stack out) {
        appeng.container.implementations.ContainerPatternTerm open = open(cable);
        ItemStack held = machine == null ? null : machine.handle(Keys.ItemHandle.class).toStack(1);
        //? if >=1.8 {
        player().inventory.setItemStack(held == null ? ItemStack.EMPTY : held);
        //?} else {
        /*player().inventory.setItemStack(held);
        *///?}
        ((com.lumina.bridge.legacy.Talks) open).act(player(), "machine", 0);
        //? if >=1.8 {
        player().inventory.setItemStack(ItemStack.EMPTY);
        net.minecraftforge.items.IItemHandlerModifiable from = (net.minecraftforge.items.IItemHandlerModifiable) part(cable).getInventoryByName("crafting"),
                to = (net.minecraftforge.items.IItemHandlerModifiable) part(cable).getInventoryByName("output");
        for (int i = 0; i < 9; i++)
            from.setStackInSlot(i, i < in.length && in[i] != null ? in[i].key().handle(Keys.ItemHandle.class).toStack((int) in[i].amount()) : ItemStack.EMPTY);
        for (int i = 0; i < 3; i++)
            to.setStackInSlot(i, i == 0 ? out.key().handle(Keys.ItemHandle.class).toStack((int) out.amount()) : ItemStack.EMPTY);
        //?} else {
        /*player().inventory.setItemStack(null);
        appeng.tile.inventory.IAEStackInventory from = part(cable).getAEInventoryByName(appeng.api.storage.StorageName.CRAFTING_INPUT),
                to = part(cable).getAEInventoryByName(appeng.api.storage.StorageName.CRAFTING_OUTPUT);
        for (int i = 0; i < 9; i++)
            from.putAEStackInSlot(i, i < in.length && in[i] != null ? stack(in[i].key(), in[i].amount()) : null);
        for (int i = 0; i < 3; i++)
            to.putAEStackInSlot(i, i == 0 ? stack(out.key(), out.amount()) : null);
        *///?}
        slot(cable, 0, blank());
        open.detectAndSendChanges();
        if (marks)
            ((com.lumina.bridge.legacy.Talks) open).act(player(), "mark", 0);
        open.encode();
        open.detectAndSendChanges();
        //? if >=1.8 {
        ItemStack written = part(cable).getInventoryByName("pattern").getStackInSlot(1);
        Key made = written.isEmpty() ? null : Keys.of(written);
        //?} else {
        /*ItemStack written = part(cable).getInventoryByName("pattern").getStackInSlot(1);
        Key made = written == null ? null : Keys.of(written);
        *///?}
        slot(cable, 1, null);
        slot(cable, 0, null);
        open.detectAndSendChanges();
        player().openContainer = player().inventoryContainer;
        return made;
    }

    @Override
    public void look(Pos cable, Key pattern) {
        appeng.container.implementations.ContainerPatternTerm open = open(cable);
        slot(cable, 1, pattern.handle(Keys.ItemHandle.class).toStack(1));
        open.detectAndSendChanges();
        slot(cable, 1, null);
        open.detectAndSendChanges();
        player().openContainer = player().inventoryContainer;
    }

    @Override
    public com.lumina.bridge.data.Data terminalData(Pos cable) {
        return part(cable).kept();
    }

    @Override
    public void breakBlock(Pos pos) {
        //? if >=1.8 {
        world.destroyBlock(new BlockPos(pos.x(), pos.y(), pos.z()), true);
        //?} else {
        /*world.func_147480_a(pos.x(), pos.y(), pos.z(), true);
        *///?}
    }

    @Override
    public String block(Pos pos) {
        return String.valueOf(tile(pos));
    }

    //? if >=1.8 {
    private EntityPlayerMP player() {
        return FakePlayerFactory.getMinecraft(world);
    }
    //?} else {
    /*private static EntityPlayerMP nobody;

    /^* Forge's has no connection, and still tries to send what it is told. ^/
    private EntityPlayerMP player() {
        if (nobody == null)
            nobody = new net.minecraftforge.common.util.FakePlayer(world, FakePlayerFactory.getMinecraft(world).getGameProfile()) {
                @Override
                public void addChatMessage(net.minecraft.util.IChatComponent said) {
                }
            };
        return nobody;
    }
    *///?}

    private ICraftingGrid crafting(Pos pos) {
        return grid(pos).getCache(ICraftingGrid.class);
    }

    /** As the screen for the amount does when the player goes on. */
    @Override
    public void orderAtTerminal(Pos pos, Key what, int amount) {
        confirm = new ContainerCraftConfirm(player().inventory, (ITerminalHost) tile(pos));
        confirm.setJob(crafting(pos).beginCraftingJob(world, grid(pos), new PlayerSource(player(), (IActionHost) tile(pos)), stack(what, (long) amount), null));
    }

    @Override
    public String planAtTerminal() {
        confirm.detectAndSendChanges();
        if (!confirm.isValidContainer())
            throw new AssertionError("the confirm screen has closed");
        return confirm.bytesUsed <= 0 ? null : confirm.simulation ? "missing" : "complete";
    }

    @Override
    public void startAtTerminal() {
        confirm.startJob();
    }

    @Override
    public String statusScreen(Pos pos) {
        status = new ContainerCraftingStatus(player().inventory, (ITerminalHost) tile(pos));
        status.detectAndSendChanges();
        status.detectAndSendChanges();
        //? if >=1.8 {
        int selected = status.selectedCpuSerial;
        //?} else {
        /*int selected = status.cpuTable.selectedCpuSerial;
        *///?}
        for (CraftingCPUStatus cpu : status.getCPUs())
            if (cpu.getSerial() == selected && cpu.getCrafting() != null)
                //? if >=1.8 {
                return Keys.of(cpu.getCrafting().createItemStack()).id();
                //?} else {
                /*return Keys.of(((IAEItemStack) cpu.getCrafting()).getItemStack()).id();
                *///?}
        return "";
    }

    @Override
    public void cancelInStatusScreen() {
        status.cancelCrafting();
        status.detectAndSendChanges();
    }

    @Override
    public boolean isPlannedByAe2ForMachines(Pos pos, Key what) {
        Object made = crafting(pos).beginCraftingJob(world, grid(pos), new MachineSource((IActionHost) tile(pos)), stack(what, 1L), null);
        return !made.getClass().getName().contains("lumina");
    }
}
