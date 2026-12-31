package com.lumina.bridge.modern;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import com.lumina.bridge.Place;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ContainerStorage;
import com.lumina.bridge.port.MachineStorage;
import com.lumina.bridge.port.PlayerActions;
import com.lumina.bridge.port.World;
import com.lumina.bridge.port.WorldActions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
//? if >=26.1 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** One {@link ServerLevel} as the engine sees it. */
final class ModernWorld implements World {
    /** The block state properties machines show that they run with. */
    private static final Set<String> RUNNING = Set.of("lit", "active", "working", "running");

    private final ServerLevel level;
    private final MachineStorage storage;
    private final WorldActions actions;
    private final ModernLife life;

    ModernWorld(ServerLevel level) {
        this.level = level;
        this.life = new ModernLife(level);
        this.storage = new ContainerStorage(new ModernContainers(this));
        this.actions = new PlayerActions(this, new ModernHands(this), new ModernCells(this));
    }

    @Override
    public String name() {
        //? if >=26.1 {
        /*return level.dimension().identifier().toString();
        *///?} else {
        return level.dimension().location().toString();
        //?}
    }

    ServerLevel level() {
        return level;
    }

    @Override
    public MachineStorage storage() {
        return storage;
    }

    @Override
    public WorldActions actions() {
        return actions;
    }

    @Override
    public com.lumina.bridge.content.Life life() {
        return life;
    }

    @Override
    public boolean isLoaded(Pos pos) {
        return level().isLoaded(Positions.toMc(pos));
    }

    @Override
    public long getGameTime() {
        return level().getGameTime();
    }

    @Override
    public int signalAt(Pos pos) {
        BlockPos at = Positions.toMc(pos);
        BlockState state = level().getBlockState(at);
        int near = level().getBestNeighborSignal(at);
        if (!state.hasAnalogOutputSignal())
            return near;
        //? if >=26.1 {
        /*return Math.max(near, state.getAnalogOutputSignal(level(), at, net.minecraft.core.Direction.NORTH));
        *///?} else {
        return Math.max(near, state.getAnalogOutputSignal(level(), at));
        //?}
    }

    @Override
    public boolean isWorking(Pos pos) {
        BlockState state = level().getBlockState(Positions.toMc(pos));
        for (Property<?> p : state.getProperties())
            if (p instanceof BooleanProperty on && RUNNING.contains(p.getName()) && state.getValue(on))
                return true;
        return false;
    }

    @Override
    public boolean hasTag(Key key, String tag) {
        //? if >=26.1 {
        /*var id = Identifier.tryParse(tag);
        *///?} else {
        var id = ResourceLocation.tryParse(tag);
        //?}
        if (id == null)
            return false;
        AEItemKey item = key.handle(AEItemKey.class);
        if (item != null)
            return item.toStack(1).is(TagKey.create(Registries.ITEM, id));
        AEFluidKey fluid = key.handle(AEFluidKey.class);
        return fluid != null && fluid.getFluid().defaultFluidState().is(TagKey.create(Registries.FLUID, id));
    }

    @Override
    public @Nullable String blockVariety(Pos pos) {
        Item item = level().getBlockState(Positions.toMc(pos)).getBlock().asItem();
        return item == Items.AIR ? null : BuiltInRegistries.ITEM.getKey(item).toString();
    }

    @Override
    public com.lumina.bridge.network.@Nullable Channels channels(Pos pos) {
        return OwnController.channels(level(), pos);
    }

    @Override
    public @Nullable Key blockItem(Pos pos) {
        Item item = level().getBlockState(Positions.toMc(pos)).getBlock().asItem();
        return item == Items.AIR ? null : com.lumina.bridge.key.Keys.of(appeng.api.stacks.AEItemKey.of(item));
    }

    @Override
    public String blockId(Pos pos) {
        return BuiltInRegistries.BLOCK.getKey(level().getBlockState(Positions.toMc(pos)).getBlock()).toString();
    }

    @Override
    public @Nullable Machine machine(Pos pos) {
        return isLoaded(pos) && level().getBlockEntity(Positions.toMc(pos)) instanceof MachineEntity entity ? entity.machine() : null;
    }

    @Override
    public @Nullable Machine machine(Pos pos, com.lumina.bridge.@Nullable Face side) {
        return side == null ? machine(pos) : isLoaded(pos) ? MachinePart.at(level(), pos, Positions.toMc(side)) : null;
    }

    @Override
    public Place place(Pos pos) {
        return Positions.of(GlobalPos.of(level().dimension(), Positions.toMc(pos)));
    }
}
