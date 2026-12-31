package com.lumina.bridge.legacy;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Face;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.PartSpec;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.FluidTanks;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.port.World;
import com.lumina.bridge.screen.ScreenSpec;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPartCollisionHelper;
import appeng.parts.PartBasicState;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
//? if >=1.8 {
import javax.annotation.Nonnull;

import appeng.api.parts.IPartModel;
import appeng.api.util.AECableType;
import appeng.parts.PartModel;

import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.items.CapabilityItemHandler;
//?} else {
/*import appeng.api.parts.IPartRenderHelper;
import appeng.client.texture.CableBusTextures;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.util.IIcon;
import net.minecraft.util.Vec3;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;
*///?}

/** A {@link PartSpec} on a cable: passes on what AE2 asks of its part. On the player's computer there is no machine. */
//? if >=1.8 {
public final class MachinePart extends PartBasicState implements Standing, IGridTickable {
//?} else {
/*public final class MachinePart extends PartBasicState implements Standing, IGridTickable, ISidedInventory, IFluidHandler {
*///?}
    private static final String TAG = "machine";
    private final PartSpec spec;
    private @Nullable Machine machine;
    private Data saved = new Data();
    private boolean running;
    private int ticks;

    MachinePart(ItemStack item, PartSpec spec) {
        super(item);
        this.spec = spec;
    }

    @Override
    public Machine machine() {
        if (machine == null) {
            machine = spec.machine().apply(this);
            machine.load(saved);
            saved = new Data();
        }
        return machine;
    }

    private boolean isServer() {
        return getHost() != null && getHost().getTile() != null && level() instanceof WorldServer;
    }

    private net.minecraft.world.World level() {
        //? if >=1.8 {
        return getHost().getTile().getWorld();
        //?} else {
        /*return getHost().getTile().getWorldObj();
        *///?}
    }

    // ── in the world ──

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(1, 1, false, false);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int since) {
        if (!running) {
            running = true;
            machine().started();
        }
        int every = machine().every();
        if (every > 0 && ++ticks % every == 0)
            machine().tick();
        return TickRateModulation.SAME;
    }

    @Override
    public void removeFromWorld() {
        if (running) {
            running = false;
            machine().stopped();
        }
        super.removeFromWorld();
    }

    @Override
    public void getDrops(List<ItemStack> drops, boolean wrenched) {
        super.getDrops(drops, wrenched);
        machine().broken((key, amount) -> {
            for (long left = amount; key.handle(Keys.ItemHandle.class) != null && left > 0; left -= key.stackLimit())
                drops.add(Stacks.of(key, (int) Math.min(left, key.stackLimit())));
        });
    }

    private boolean use(EntityPlayer player) {
        return !player.isSneaking() && (!(player instanceof EntityPlayerMP who) || machine().used(new LegacyPlayer(who), side()));
    }

    // ── saving ──

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        Data in = Nbt.fromNbt(tag.getCompoundTag(TAG));
        if (machine == null)
            saved = in;
        else
            machine.load(in);
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        Data out = saved;
        if (machine != null)
            machine.save(out = new Data());
        tag.setTag(TAG, Nbt.toNbt(out));
    }

    // ── how it looks: as AE2's interface on a cable ──

    @Override
    public void getBoxes(IPartCollisionHelper boxes) {
        boxes.addBox(2, 2, 14, 14, 14, 16);
        boxes.addBox(5, 5, 12, 11, 11, 14);
    }

    //? if >=1.8 {
    @Override
    public boolean onPartActivate(EntityPlayer player, EnumHand hand, Vec3d at) {
        return use(player);
    }

    @Override
    public float getCableConnectionLength(AECableType cable) {
        return 4;
    }

    private static ResourceLocation picture(PartSpec spec) {
        return new ResourceLocation(ModId.ID, "part/" + spec.id() + "_base");
    }

    static void models(PartSpec spec) {
        appeng.api.AEApi.instance().registries().partModels().registerModels(picture(spec));
    }

    @Nonnull
    @Override
    public IPartModel getStaticModels() {
        return new PartModel(picture(spec), new ResourceLocation("appliedenergistics2", "part/interface_" + (isPowered() && isActive() ? "has_channel" : isPowered() ? "on" : "off")));
    }

    // ── hoppers and pipes ──

    private @Nullable ItemSlots slots() {
        return isServer() ? machine().slots(side()) : null;
    }

    private @Nullable FluidTanks tanks() {
        return isServer() ? machine().tanks(side()) : null;
    }

    @Override
    public boolean hasCapability(Capability<?> what) {
        return what == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && slots() != null || what == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY && tanks() != null
                || super.hasCapability(what);
    }

    @Override
    public <T> T getCapability(Capability<T> what) {
        if (what == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && slots() != null)
            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(new SlotHandler(slots()));
        if (what == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY && tanks() != null)
            return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(new TankHandler(tanks()));
        return super.getCapability(what);
    }
    //?} else {
    /*@Override
    public boolean onPartActivate(EntityPlayer player, Vec3 at) {
        return use(player);
    }

    @Override
    public int cableConnectionRenderTo() {
        return 4;
    }

    // front and back
    static final IIcon[] PICTURES = new IIcon[2];

    private static void boxes(IPartRenderHelper to, IIcon side, Runnable draw) {
        to.setTexture(side, side, PICTURES[1], PICTURES[0], side, side);
        draw.run();
    }

    @Override
    public IIcon getBreakingTexture() {
        return PICTURES[0];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderInventory(IPartRenderHelper to, RenderBlocks renderer) {
        boxes(to, CableBusTextures.PartMonitorSides.getIcon(), () -> {
            to.setBounds(2, 2, 14, 14, 14, 16);
            to.renderInventoryBox(renderer);
            to.setBounds(5, 5, 12, 11, 11, 14);
            to.renderInventoryBox(renderer);
        });
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderStatic(int x, int y, int z, IPartRenderHelper to, RenderBlocks renderer) {
        setRenderCache(to.useSimplifiedRendering(x, y, z, this, getRenderCache()));
        boxes(to, CableBusTextures.PartMonitorSides.getIcon(), () -> {
            to.setBounds(2, 2, 14, 14, 14, 16);
            to.renderBlock(x, y, z, renderer);
            to.setBounds(5, 5, 12, 11, 11, 13);
            to.renderBlock(x, y, z, renderer);
        });
        boxes(to, CableBusTextures.PartMonitorSidesStatus.getIcon(), () -> {
            to.setBounds(5, 5, 13, 11, 11, 14);
            to.renderBlock(x, y, z, renderer);
        });
        renderLights(x, y, z, to, renderer);
    }

    // ── hoppers and pipes: the cable asks its parts as if they were the block ──

    private @Nullable ItemSlots slots() {
        return isServer() ? machine().slots(side()) : null;
    }

    private @Nullable TankHandler tanks() {
        FluidTanks tanks = isServer() ? machine().tanks(side()) : null;
        return tanks == null ? null : new TankHandler(tanks);
    }

    @Override
    public int getSizeInventory() {
        ItemSlots slots = slots();
        return slots == null ? 0 : slots.size();
    }

    @Override
    public int[] getAccessibleSlotsFromSide(int side) {
        int[] out = new int[getSizeInventory()];
        for (int i = 0; i < out.length; i++)
            out[i] = i;
        return out;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        ItemSlots slots = slots();
        return slots == null || slots.key(slot) == null ? null : Stacks.of(slots.key(slot), slots.count(slot));
    }

    @Override
    public ItemStack decrStackSize(int slot, int amount) {
        ItemSlots slots = slots();
        com.lumina.bridge.key.Key key = slots == null ? null : slots.key(slot);
        int out = key == null ? 0 : slots.extract(slot, amount, false);
        return out == 0 ? null : Stacks.of(key, out);
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int slot) {
        return null;
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        ItemSlots slots = slots();
        if (slots == null)
            return;
        slots.extract(slot, slots.count(slot), false);
        if (!Stacks.isEmpty(stack))
            slots.insert(slot, Keys.of(stack), stack.stackSize, false);
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        ItemSlots slots = slots();
        return slots != null && !Stacks.isEmpty(stack) && slots.insert(slot, Keys.of(stack), 1, true) > 0;
    }

    @Override
    public boolean canInsertItem(int slot, ItemStack stack, int side) {
        return isItemValidForSlot(slot, stack);
    }

    @Override
    public boolean canExtractItem(int slot, ItemStack stack, int side) {
        return getStackInSlot(slot) != null;
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public String getInventoryName() {
        return getItemStack().getUnlocalizedName();
    }

    @Override
    public boolean hasCustomInventoryName() {
        return false;
    }

    @Override
    public void markDirty() {
        changed();
    }

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return false;       // it has a screen of its own
    }

    @Override
    public void openInventory() {
    }

    @Override
    public void closeInventory() {
    }

    @Override
    public int fill(ForgeDirection from, FluidStack stack, boolean really) {
        return tanks() == null ? 0 : tanks().fill(stack, really);
    }

    @Override
    public FluidStack drain(ForgeDirection from, FluidStack stack, boolean really) {
        return tanks() == null ? null : tanks().drain(stack, really);
    }

    @Override
    public FluidStack drain(ForgeDirection from, int most, boolean really) {
        return tanks() == null ? null : tanks().drain(most, really);
    }

    @Override
    public boolean canFill(ForgeDirection from, Fluid fluid) {
        return true;
    }

    @Override
    public boolean canDrain(ForgeDirection from, Fluid fluid) {
        return true;
    }

    @Override
    public FluidTankInfo[] getTankInfo(ForgeDirection from) {
        return tanks() == null ? new FluidTankInfo[0] : tanks().info();
    }
    *///?}

    // ── ME network: the part's own place in it ──

    @Override
    public NetworkNode node(NetworkNode.Spec spec) {
        return new Ae2Node((WorldServer) level(), pos(), spec, getProxy().getNode());
    }

    /** None on a cable has patterns yet. */
    @Override
    public com.lumina.bridge.network.ProviderNode provider(NetworkNode.Spec spec, com.lumina.bridge.network.PatternHolder holder) {
        throw new UnsupportedOperationException();
    }

    @Override
    public HostNode host(NetworkNode.Spec spec, NetworkHost host) {
        throw new UnsupportedOperationException("the engine comes with a block");
    }

    // ── Site ──

    @Override
    public World world() {
        return Worlds.of((WorldServer) level());
    }

    @Override
    public Pos pos() {
        TileEntity tile = getHost().getTile();
        //? if >=1.8 {
        return com.lumina.bridge.Positions.of(tile.getPos());
        //?} else {
        /*return Pos.of(tile.xCoord, tile.yCoord, tile.zCoord);
        *///?}
    }

    @Override
    public Face front() {
        return side();
    }

    @Override
    public Face side() {
        return Face.values()[getSide().ordinal()];
    }

    @Override
    public void changed() {
        if (getHost() != null)
            getHost().markForSave();
    }

    @Override
    public boolean isNear(EntityPlayer player) {
        if (!isServer() || getHost().getPart(getSide()) != this || player.isDead || level() != player.getEntityWorld())
            return false;
        Pos at = pos();
        return player.getDistanceSq(at.x() + 0.5, at.y() + 0.5, at.z() + 0.5) <= 64;
    }

    @Override
    public void open(EntityPlayerMP player, ScreenSpec screen) {
        LegacyScreens.open(player, screen, this, getSide().ordinal() + 1);
    }

    /** The one on that side of a cable; null for none. */
    static @Nullable MachinePart at(net.minecraft.world.World world, int x, int y, int z, int side) {
        //? if >=1.8 {
        return world.getTileEntity(new net.minecraft.util.math.BlockPos(x, y, z)) instanceof appeng.api.parts.IPartHost host
                && host.getPart(appeng.api.util.AEPartLocation.fromOrdinal(side)) instanceof MachinePart part ? part : null;
        //?} else {
        /*return world.getTileEntity(x, y, z) instanceof appeng.api.parts.IPartHost host
                && host.getPart(ForgeDirection.getOrientation(side)) instanceof MachinePart part ? part : null;
        *///?}
    }
}
