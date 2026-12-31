package com.lumina.bridge.modern;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AECableType;
import appeng.parts.AEBasePart;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.PartSpec;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.World;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
//? if >=26.1 {
/*import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
*///?} else {
import appeng.api.parts.IPartModel;
import appeng.parts.PartModel;
import net.minecraft.resources.ResourceLocation;
//?}
//? if >=1.21 && <26.1 {
import net.minecraft.core.HolderLookup;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
//?}
//? if <1.21 {
/*import net.minecraft.world.InteractionHand;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A {@link PartSpec} on a cable: passes on what AE2 asks of its part. On the player's computer there is no machine. */
public final class MachinePart extends AEBasePart implements Standing, IGridTickable {
    private static final String TAG = "machine";
    private final PartSpec spec;
    private @Nullable Machine machine;
    private Data saved = new Data();
    private boolean running;
    private int ticks;

    MachinePart(IPartItem<?> item, PartSpec spec) {
        super(item);
        this.spec = spec;
        getMainNode().setFlags(GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(1).addService(IGridTickable.class, this);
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

    // ── in the world ──

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        //? if >=1.21 {
        return new TickingRequest(1, 1, false);
        //?} else {
        /*return new TickingRequest(1, 1, false, false);
        *///?}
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
    public void addAdditionalDrops(List<ItemStack> drops, boolean wrenched) {
        super.addAdditionalDrops(drops, wrenched);
        machine().broken((key, amount) -> {
            AEItemKey item = key.handle(AEItemKey.class);
            for (long left = amount; item != null && left > 0; left -= key.stackLimit())
                drops.add(item.toStack((int) Math.min(left, key.stackLimit())));
        });
    }

    private boolean use(Player player) {
        return !(player instanceof ServerPlayer who) || machine().used(new ModernPlayer(who), Positions.of(getSide()));
    }

    //? if >=1.21 {
    @Override
    public boolean onUseWithoutItem(Player player, Vec3 at) {
        return use(player);
    }
    //?} else {
    /*@Override
    public boolean onPartActivate(Player player, InteractionHand hand, Vec3 at) {
        return use(player);
    }
    *///?}

    // ── saving ──

    private CompoundTag written() {
        if (machine == null)
            return Nbt.toNbt(saved);
        Data out = new Data();
        machine.save(out);
        return Nbt.toNbt(out);
    }

    private void read(CompoundTag tag) {
        Data in = Nbt.fromNbt(tag);
        if (machine == null)
            saved = in;
        else
            machine.load(in);
    }

    //? if >=26.1 {
    /*@Override
    public void readFromNBT(ValueInput in) {
        super.readFromNBT(in);
        read(in.read(TAG, CompoundTag.CODEC).orElseGet(CompoundTag::new));
    }

    @Override
    public void writeToNBT(ValueOutput out) {
        super.writeToNBT(out);
        out.store(TAG, CompoundTag.CODEC, written());
    }
    *///?} elif >=1.21 {
    @Override
    public void readFromNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.readFromNBT(tag, registries);
        read(tag.getCompound(TAG));
    }

    @Override
    public void writeToNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeToNBT(tag, registries);
        tag.put(TAG, written());
    }
    //?} else {
    /*@Override
    public void readFromNBT(CompoundTag tag) {
        super.readFromNBT(tag);
        read(tag.getCompound(TAG));
    }

    @Override
    public void writeToNBT(CompoundTag tag) {
        super.writeToNBT(tag);
        tag.put(TAG, written());
    }
    *///?}

    // ── how it looks: as AE2's interface on a cable ──

    @Override
    public void getBoxes(IPartCollisionHelper boxes) {
        boxes.addBox(2, 2, 14, 14, 14, 16);
        boxes.addBox(5, 5, 12, 11, 11, 14);
    }

    @Override
    public float getCableConnectionLength(AECableType cable) {
        return 4;
    }

    //? if <26.1 {
    static ResourceLocation picture(PartSpec spec) {
        return ModernScreens.id("part/" + spec.id() + "_base");
    }

    private static ResourceLocation light(String state) {
        //? if >=1.21 {
        return ResourceLocation.fromNamespaceAndPath("ae2", "part/interface_" + state);
        //?} else {
        /*return new ResourceLocation("ae2", "part/interface_" + state);
        *///?}
    }

    @Override
    public IPartModel getStaticModels() {
        return new PartModel(picture(spec), light(isPowered() && isActive() ? "has_channel" : isPowered() ? "on" : "off"));
    }
    //?}

    // ── hoppers and pipes ──

    //? if >=26.1 {
    /*@Nullable ResourceHandler<ItemResource> items() {
        var slots = isClientSide() ? null : machine().slots(side());
        return slots == null ? null : new SlotHandler(slots);
    }

    @Nullable ResourceHandler<FluidResource> fluids() {
        var tanks = isClientSide() ? null : machine().tanks(side());
        return tanks == null ? null : new TankHandler(tanks);
    }
    *///?} else {
    @Nullable IItemHandler items() {
        var slots = isClientSide() ? null : machine().slots(side());
        return slots == null ? null : new SlotHandler(slots);
    }

    @Nullable IFluidHandler fluids() {
        var tanks = isClientSide() ? null : machine().tanks(side());
        return tanks == null ? null : new TankHandler(tanks);
    }
    //?}

    //? if <1.21 {
    /*@Override
    public <T> LazyOptional<T> getCapability(Capability<T> what) {
        if (what == ForgeCapabilities.ITEM_HANDLER && items() != null)
            return LazyOptional.of(this::items).cast();
        if (what == ForgeCapabilities.FLUID_HANDLER && fluids() != null)
            return LazyOptional.of(this::fluids).cast();
        return super.getCapability(what);
    }
    *///?}

    // ── ME network: the part's own place in it ──

    @Override
    public NetworkNode node(NetworkNode.Spec spec) {
        return new Ae2Node((ServerLevel) getLevel(), pos(), spec, getMainNode());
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
        return Worlds.of((ServerLevel) getLevel());
    }

    @Override
    public Pos pos() {
        return Positions.of(getBlockEntity().getBlockPos());
    }

    @Override
    public Face front() {
        return side();
    }

    @Override
    public Face side() {
        return Positions.of(getSide());
    }

    @Override
    public void changed() {
        if (getHost() != null)
            getHost().markForSave();
    }

    @Override
    public boolean isNear(Player player) {
        return getHost() != null && getHost().getPart(getSide()) == this && getLevel() == player.level()
                && getBlockEntity().getBlockPos().distToCenterSqr(player.position()) <= 64;
    }

    @Override
    public Component title() {
        return getPartItem().asItem().getDefaultInstance().getHoverName();
    }

    /** The one on that side of a cable; null for none. */
    static @Nullable Machine at(ServerLevel level, Pos pos, Direction side) {
        return appeng.api.parts.PartHelper.getPart(level, Positions.toMc(pos), side) instanceof MachinePart part ? part.machine() : null;
    }
}
