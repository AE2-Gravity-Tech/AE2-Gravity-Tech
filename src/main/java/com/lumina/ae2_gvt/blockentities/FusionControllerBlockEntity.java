package com.lumina.ae2_gvt.blockentities;

import java.math.BigInteger;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import appeng.api.config.Actionable;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import appeng.core.definitions.AEItems;
import appeng.api.config.PowerMultiplier;
import appeng.api.config.PowerUnit;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.util.inv.AppEngInternalInventory;
import com.lumina.ae2_gvt.config.ServerConfig;
import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.blocks.Blocks;
import com.lumina.ae2_gvt.config.Config;
import com.lumina.ae2_gvt.menus.FusionStatus;
import com.lumina.lmb.assembly.AssemblyBlockEntity;
import com.lumina.lmb.assembly.AssemblyContent;
import com.lumina.lmb.assembly.AssemblyOrder;
import com.lumina.lmb.assembly.PatternAssemblyBlockEntity;
import com.lumina.lmb.assembly.StockAssemblyBlockEntity;
import com.lumina.ae2_gvt.blocks.FusionController;
import com.lumina.ae2_gvt.hub.HexagramHub;
import com.lumina.ae2_gvt.storage.BlackHoleCell;
import com.lumina.ae2_gvt.recipes.FusionRecipe;
import com.lumina.ae2_gvt.recipes.FusionPower;
import com.lumina.ae2_gvt.recipes.FusionReactions;
import com.lumina.ae2_gvt.structure.FusionStructure;
import com.lumina.lmb.assembly.Work;
import com.lumina.lmb.api.Multiblocks;
import com.lumina.lmb.core.Instance;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The fusion controller: an ME device, reached only through structure ports in the tower's foot plate (the
 * same port as the twin-star hub's: it links their nodes to its own while formed); a cable can't connect
 * to the controller itself. In a tower without a port, a pattern or stock assembly joins it to the network.
 * It takes its power from the network. It holds no materials or products: it works on the orders in the
 * tower's pattern assemblies, then on what its stock assemblies are marked with, and both stay there.
 * <p>
 * Energy burnt heats the plasma, which loses heat in proportion to its temperature, so it settles where
 * the two balance. The player sets the cap on what is burnt per tick; reactions ({@link FusionRecipe})
 * have a minimum temperature and only run at or above it, and while one runs the chamber gives several
 * times the energy burnt back to the network, up to the limit in {@link FusionPower}.
 * <p>
 * The chamber ({@link FusionStructure}) is a structure of the multiblock lib; once a second the
 * controller asks whether it stands. {@link #chamber} is its low corner while formed.
 */
public class FusionControllerBlockEntity extends AENetworkedBlockEntity implements IUpgradeableObject {
    /** Acceleration cards: each one more step of the reaction a tick. */
    public static final int MAX_SPEED_CARDS = 4;
    private final IUpgradeInventory upgrades = UpgradeInventories.forMachine(Blocks.FUSION_CONTROLLER.get(), MAX_SPEED_CARDS, this::saveChanges);
    /** Reactions in the run going on, or the next one while it is too cold for it. */
    private long runs = 1;
    /** Long max FE/t: no cap in practice. A chamber settles at 1,500 K + 0.0005 K per FE/t - 1,000,000 K at about 2e9 FE/t, far past the hottest colour (80,000 K at ~157M FE/t). */
    public static final long MAX_CAP = Long.MAX_VALUE;
    /** FE held from the energy ports: a second of the cap, and never less than this. */
    private static final long MIN_FE_BUFFER = 1_000_000;
    private static final long FE_BUFFER_TICKS = 20;
    /** The energy ports of formed chambers. */
    private static final Map<GlobalPos, FusionControllerBlockEntity> ENERGY_PORTS = new ConcurrentHashMap<>();

    /** Search ceiling. Each recipe checks its own input and output products for overflow. */
    private static final long MAX_RUNS = Long.MAX_VALUE >>> 24;
    /** How often the chamber is checked, in ticks. */
    private static final int CHECK_INTERVAL = 20;

    private double temperature = FusionPower.ambient();
    /**
     * Just loaded, the network is not up yet and gives no energy for a few seconds; the plasma does not cool in that time, or a
     * chamber at millions of kelvin would be near ambient again when the world is back (not saved).
     */
    private int loadGrace = 200;
    private long energyCap = 0;
    private @Nullable BlockPos chamber;

    /** A link to each structure port of the formed chamber, or to the assembly that is its port. */
    private final Map<BlockPos, IGridConnection> links = new HashMap<>();
    private final IActionSource source = IActionSource.ofMachine(this);
    private long burning, giving;
    /** FE come in through the energy ports, burnt before the network's power. */
    private long storedFe;
    /** What a reaction gives back, kept for the energy ports to be drawn from; what does not fit goes to the network. */
    private long outFe;
    private Set<BlockPos> energyPorts = Set.of();
    private final IEnergyStorage feInput = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int taken = (int) Math.min(Math.max(amount, 0), Math.max(0, feCapacity() - storedFe));
            if (!simulate && taken > 0) {
                storedFe += taken;
                setChanged();
            }
            return taken;
        }

        /** Cables and pipes draw the energy the reactions gave back (not what was put in). */
        @Override
        public int extractEnergy(int amount, boolean simulate) {
            int taken = (int) Math.min(Math.max(amount, 0), outFe);
            if (!simulate && taken > 0) {
                outFe -= taken;
                setChanged();
            }
            return taken;
        }

        /** What can be drawn: the energy given back. */
        @Override
        public int getEnergyStored() {
            return (int) Math.min(outFe, Integer.MAX_VALUE);
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(outCapacity(), Integer.MAX_VALUE);
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };
    private @Nullable RecipeHolder<FusionRecipe> reaction;
    /** The pattern and stock assemblies in the tower, and the order of one of them that {@link #reaction} is for. */
    private Set<Long> assemblies = Set.of();
    private @Nullable AssemblyOrder work;
    private int progress;
    /** What {@link #runs} of the reaction use up and make, for the screen. */
    private List<GenericStack> products = List.of();
    /** What controllers held when they still had slots: it goes back into the network. */
    private final Map<AEKey, Long> leftovers = new LinkedHashMap<>();
    /** Test only ({@code /gvt fusion free}): all the energy the cap lets it burn, for nothing; not saved. */
    private boolean free;

    public FusionControllerBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntities.FUSION_CONTROLLER.get(), pos, state);
        getMainNode().setExposedOnSides(EnumSet.noneOf(Direction.class));
        getMainNode().setVisualRepresentation(Blocks.FUSION_CONTROLLER.get());
    }

    public static void tick(Level level, BlockPos pos, BlockState state, FusionControllerBlockEntity be) {
        boolean check = (level.getGameTime() + pos.asLong()) % CHECK_INTERVAL == 0;
        if (!level.isClientSide() && check) {
            be.checkChamber((ServerLevel) level, pos, state);
            state = be.getBlockState();
        }
        boolean formed = state.getValue(FusionController.FORMED);
        if (!level.isClientSide()) {
            be.burn(formed);
            if (formed)
                be.react(level);
            be.giveBack();
            be.deliver();
            if (check) {
                be.saveChanges();
                be.markForUpdate();     // what is really burnt: clients follow it
            }
        }
        double goal = formed ? FusionPower.ambient() + be.burning * FusionPower.kelvinPerFe() : FusionPower.ambient();
        if (be.loadGrace > 0) {
            be.loadGrace--;
            if (goal < be.temperature)
                return;
        }
        be.temperature += (goal - be.temperature) * ServerConfig.of(ServerConfig.FUSION_HEATING_RATE);
        // the approach alone never arrives, and a target set to exactly what a reaction needs has to
        if (Math.abs(goal - be.temperature) < 1)
            be.temperature = goal;
    }

    /** What the energy ports can hold of what a reaction gave back: a second of it (at least a million), never above the config. */
    private long outCapacity() {
        long second = giving > Long.MAX_VALUE / FE_BUFFER_TICKS ? Long.MAX_VALUE : giving * FE_BUFFER_TICKS;
        return Math.min(Config.FUSION_OUTPUT_BUFFER.get(), Math.max(MIN_FE_BUFFER, second));
    }

    private long feCapacity() {
        long second = energyCap > MAX_CAP / FE_BUFFER_TICKS ? MAX_CAP : energyCap * FE_BUFFER_TICKS;
        return Math.max(MIN_FE_BUFFER, second);
    }

    /** The controller of the chamber the energy port at pos is built into, or null. */
    public static FusionControllerBlockEntity controllerOf(Level level, BlockPos pos) {
        return ENERGY_PORTS.get(GlobalPos.of(level.dimension(), pos));
    }

    /** What FE cables on the energy port at pos reach; null when it is not part of a formed chamber. */
    public static IEnergyStorage energyInput(Level level, BlockPos pos) {
        FusionControllerBlockEntity controller = ENERGY_PORTS.get(GlobalPos.of(level.dimension(), pos));
        return controller == null ? null : controller.feInput;
    }

    /** Burns FE from the energy ports, then the FE in the network's storage, then the network's power, up to the cap. */
    private void burn(boolean formed) {
        burning = 0;
        if (!formed) {
            giving = 0;
        } else if (free) {
            burning = energyCap;
        } else {
            burning = Math.min(energyCap, storedFe);
            storedFe -= burning;
            // then the FE the network holds in its storage (disks): the network's power is spent last, since the disks are of no use without it
            if (burning < energyCap)
                burning += Math.max(0, fromNetwork(com.lumina.ae2_gvt.storage.FeEnergy.key(), energyCap - burning));
            if (burning < energyCap && online() && getMainNode().getGrid() != null) {
                double wanted = PowerUnit.FE.convertTo(PowerUnit.AE, energyCap - burning);
                double got = getMainNode().getGrid().getEnergyService().extractAEPower(wanted, Actionable.MODULATE, PowerMultiplier.CONFIG);
                burning = Math.min(energyCap, burning + (long) PowerUnit.AE.convertTo(PowerUnit.FE, got));
            }
        }
    }

    /** The first order in the tower's assemblies to work on; one it is hot enough for if {@code now}, else one it is still too cold for. */
    private @Nullable AssemblyOrder nextWork(Level level, boolean now) {
        for (long pos : assemblies) {
            BlockPos at = BlockPos.of(pos);
            if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof PatternAssemblyBlockEntity assembly) || assembly.activeGrid() == null)
                continue;
            for (AssemblyOrder order : assembly.orders()) {
                var holder = order.ready() <= 0 ? null : FusionReactions.of(order, level);
                if (holder == null)
                    continue;
                boolean hot = temperature >= holder.value().temperature();
                if (now ? hot && order.claim(this, level.getGameTime()) : !hot)
                    return order;
            }
        }
        // nothing ordered: what the stock assemblies are marked with
        for (long pos : assemblies) {
            BlockPos at = BlockPos.of(pos);
            if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof StockAssemblyBlockEntity stock))
                continue;
            AssemblyOrder order = now
                    ? stock.next(level, FusionReactions.INSTANCE, r -> FusionReactions.hotEnough(r, temperature), MAX_RUNS, this)
                    : stock.waiting(level, FusionReactions.INSTANCE, r -> !FusionReactions.hotEnough(r, temperature));
            if (order != null)
                return order;
        }
        return null;
    }

    /**
     * What to react next: the orders in the pattern assemblies, then what the stock assemblies are marked with. One the plasma is
     * too cold for holds up nothing that could run; with none that can, it is the one to heat up for.
     */
    private void choose(Level level) {
        if (progress == 0 || work == null || !work.goesOn() || FusionReactions.of(work, level) == null || !work.claim(this, level.getGameTime())) {
            progress = 0;       // cancelled, or the assembly is gone: nothing was used up yet
            work = nextWork(level, true);
            if (work == null)
                work = nextWork(level, false);
        }
        reaction = work == null ? null : FusionReactions.of(work, level);
    }

    private void react(Level level) {
        choose(level);
        giving = 0;
        if (reaction == null)
            return;
        FusionRecipe r = reaction.value();
        if (progress == 0) {
            runs = Math.max(1, runsNow());
            products = r.outputs().stream().map(out -> new GenericStack(out.what(), out.amount() * runs)).toList();
        }
        if (temperature < r.temperature())
            return;
        giving = FusionPower.given(burning, runs, r.power(), r.temperature());
        // one step a tick, one more for each acceleration card
        if (progress < r.time() - 1) {
            progress = Math.min(r.time() - 1, progress + 1 + upgrades.getInstalledUpgrades(AEItems.SPEED_CARD));
            return;
        }
        long n = Math.min(runs, runsNow());
        if (n <= 0)
            return;
        // its materials are in the assembly, and what it makes goes back there
        work.done(n, r.outputs());
        progress = 0;
    }

    /** How many reactions can go together now. */
    private long runsNow() {
        return Math.min(MAX_RUNS, work.ready());
    }

    /** On the network by a port or assembly that has a channel: AE2 lets the network through one that has none. */
    private boolean online() {
        IGridNode own = getMainNode().getNode();
        return own != null && own.isActive() && links.values().stream().anyMatch(link -> link.getOtherSide(own).meetsChannelRequirements());
    }

    private long intoNetwork(AEKey key, long amount, Actionable mode) {
        if (!online() || getMainNode().getGrid() == null)
            return 0;
        return getMainNode().getGrid().getStorageService().getInventory().insert(key, amount, mode, source);
    }

    private long fromNetwork(AEKey key, long amount) {
        if (!online() || getMainNode().getGrid() == null)
            return 0;
        return getMainNode().getGrid().getStorageService().getInventory().extract(key, amount, Actionable.MODULATE, source);
    }

    /** The energy a reaction gives goes to the network's power first, then to the energy ports if the chamber has any, and what they cannot hold (all of it with no port) into the network's storage. */
    private void giveBack() {
        if (giving <= 0)
            return;
        long left = giving;
        // the network's power first, as far as it has room: a network that is full, or one that swallows without end (a creative
        // energy cell: its maximum is what it holds) takes nothing and the energy goes to the energy ports
        if (online() && getMainNode().getGrid() != null) {
            var energy = getMainNode().getGrid().getEnergyService();
            double room = energy.getMaxStoredPower() - energy.getStoredPower();
            if (room > 0) {
                double offered = Math.min(PowerUnit.FE.convertTo(PowerUnit.AE, left), room);
                double refused = energy.injectPower(offered, Actionable.MODULATE);
                left -= Math.min(left, (long) PowerUnit.AE.convertTo(PowerUnit.FE, offered - refused));
            }
        }
        if (left <= 0)
            return;
        // with an energy port, its buffer first, for the cables that draw it; what it cannot hold (and all of it with no port) goes into the
        // network's storage, as FE the network holds
        if (!energyPorts.isEmpty()) {
            long kept = Math.min(left, Math.max(0, outCapacity() - outFe));
            outFe += kept;
            left -= kept;
        }
        if (left > 0)
            intoNetwork(com.lumina.ae2_gvt.storage.FeEnergy.key(), left, Actionable.MODULATE);
    }

    private void deliver() {
        for (var all = leftovers.entrySet().iterator(); all.hasNext(); ) {
            var entry = all.next();
            long inserted = intoNetwork(entry.getKey(), entry.getValue(), Actionable.MODULATE);
            if (inserted <= 0)
                continue;
            if (inserted >= entry.getValue())
                all.remove();
            else
                entry.setValue(entry.getValue() - inserted);
            saveChanges();
        }
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return upgrades;
    }

    private void checkChamber(ServerLevel level, BlockPos pos, BlockState state) {
        Instance<BlockState> structure = Multiblocks.at(level, pos);
        boolean standing = structure != null && structure.isFormed();
        linkEnergyPorts(level, standing ? structure.members(FusionStructure.ENERGY_PORT_KIND) : Set.of());
        Set<Long> built = new HashSet<>();
        if (standing) {
            built.addAll(structure.members(AssemblyContent.PATTERN_KIND));
            built.addAll(structure.members(AssemblyContent.STOCK_KIND));
        }
        Set<Long> ports = standing ? structure.members(HexagramHub.PORT_KIND) : Set.of();
        linkPorts(level, ports.isEmpty() ? assemblyAsPort(level, built) : ports);
        assemblies = built;
        BlockPos found = null;
        if (standing) {
            int[] bounds = structure.placement().bounds();
            found = new BlockPos(bounds[0], bounds[1], bounds[2]);
        }
        if (Objects.equals(found, chamber) && state.getValue(FusionController.FORMED) == (found != null)) {
            return;
        }
        if (chamber != null && !chamber.equals(found))
            FusionStructure.resetOldFrames(level, chamber);
        chamber = found;
        level.setBlock(pos, state.setValue(FusionController.FORMED, found != null), Block.UPDATE_ALL);
        saveChanges();
        markForUpdate();
    }

    private void linkEnergyPorts(Level level, Set<Long> members) {
        Set<BlockPos> ports = new HashSet<>();
        for (long p : members)
            ports.add(BlockPos.of(p));
        if (ports.equals(energyPorts))
            return;
        for (BlockPos p : energyPorts) {
            if (!ports.contains(p)) {
                ENERGY_PORTS.remove(GlobalPos.of(level.dimension(), p));
                level.invalidateCapabilities(p);
            }
        }
        for (BlockPos p : ports) {
            if (!energyPorts.contains(p)) {
                ENERGY_PORTS.put(GlobalPos.of(level.dimension(), p), this);
                level.invalidateCapabilities(p);
            }
        }
        energyPorts = ports;
    }

    /**
     * The assembly that is the way to the network in a tower without a structure port: one that is on it. Only one, for two may be
     * on different networks, which a link to both would join. The one linked now stays while it works.
     */
    private Set<Long> assemblyAsPort(Level level, Set<Long> assemblies) {
        Long found = null;
        for (long p : assemblies) {
            BlockPos at = BlockPos.of(p);
            if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof AssemblyBlockEntity assembly))
                continue;
            // the link itself makes the network start again, and nothing on it is active until it has
            if (links.containsKey(at) && (assembly.activeGrid() != null || !assembly.getMainNode().hasGridBooted()))
                return Set.of(p);
            if (assembly.activeGrid() == null)
                continue;
            if (found == null || p < found)
                found = p;
        }
        return found == null ? Set.of() : Set.of(found);
    }

    /** A link to each port (or the assembly that is one) of the formed chamber, none otherwise; as the hub does it. */
    private void linkPorts(Level level, Set<Long> members) {
        Set<BlockPos> ports = new HashSet<>();
        for (long p : members)
            ports.add(BlockPos.of(p));
        for (Iterator<Map.Entry<BlockPos, IGridConnection>> it = links.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, IGridConnection> e = it.next();
            IGridConnection link = e.getValue();
            boolean alive = link.a().getConnections().contains(link);
            if (!ports.contains(e.getKey()) || !alive) {
                if (alive)
                    link.destroy();
                it.remove();
            }
        }
        IGridNode own = getMainNode().getNode();
        if (own == null)
            return;
        for (BlockPos p : ports) {
            if (links.containsKey(p) || !level.isLoaded(p) || !(level.getBlockEntity(p) instanceof AENetworkedBlockEntity joined))
                continue;
            IGridNode other = joined.getMainNode().getNode();
            if (other == null)
                continue;
            try {
                links.put(p, GridHelper.createConnection(own, other));
            } catch (RuntimeException e) {
                // already joined (a cable between the same nodes): nothing to add
                AE2GravityTech.LOGGER.debug("fusion controller at {}: no link to port {}: {}", worldPosition, p, e.getMessage());
            }
        }
    }

    @Override
    public void setRemoved() {
        if (level != null) {
            for (BlockPos p : energyPorts)
                ENERGY_PORTS.remove(GlobalPos.of(level.dimension(), p));
            energyPorts = Set.of();
        }
        for (Map.Entry<BlockPos, IGridConnection> e : links.entrySet())
            if (e.getValue().a().getConnections().contains(e.getValue()))
                e.getValue().destroy();
        links.clear();
        super.setRemoved();
    }

    public void dropContents() {
        if (!(level instanceof ServerLevel server))
            return;
        for (ItemStack stack : upgrades)
            if (!stack.isEmpty())
                Block.popResource(server, worldPosition, stack.copy());
        upgrades.clear();

        // Bound the loose drops. Keep each oversized stack together.
        FusionDrops drops = new FusionDrops();
        Map<AEKey, BigInteger> recovery = new LinkedHashMap<>();
        leftovers.forEach((key, amount) -> {
            if (key instanceof AEItemKey item) {
                int size = item.toStack().getMaxStackSize();
                if (drops.reserve(amount, size)) {
                    for (long left = amount; left > 0; left -= size)
                        Block.popResource(server, worldPosition, item.toStack((int) Math.min(left, size)));
                    return;
                }
            }
            recovery.put(key, BigInteger.valueOf(amount));
        });
        if (!recovery.isEmpty())
            Block.popResource(server, worldPosition, BlackHoleCell.recover(server.getServer(), recovery));
        leftovers.clear();
    }

    /** Low corner of the formed chamber, or null. */
    public @Nullable BlockPos chamber() {
        return chamber;
    }

    public double temperature() {
        return temperature;
    }

    public double equilibrium() {
        return FusionPower.ambient() + energyCap * FusionPower.kelvinPerFe();
    }

    /** The controller nearest to {@code pos} within {@code reach} blocks, or null. */
    public static @Nullable FusionControllerBlockEntity nearest(Level level, BlockPos pos, int reach) {
        FusionControllerBlockEntity best = null;
        int chunks = (reach >> 4) + 1;
        for (int x = -chunks; x <= chunks; x++)
            for (int z = -chunks; z <= chunks; z++)
                for (BlockEntity be : level.getChunk((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z).getBlockEntities().values())
                    if (be instanceof FusionControllerBlockEntity c && c.worldPosition.closerThan(pos, reach)
                            && (best == null || c.worldPosition.distSqr(pos) < best.worldPosition.distSqr(pos)))
                        best = c;
        return best;
    }

    /** Test only: turns free energy on or off; true when on. */
    public boolean toggleFree() {
        free = !free;
        return free;
    }

    /** Test only: how it is doing, in a line. */
    public Component describe() {
        Component doing = reaction == null ? Component.translatable("message.ae2_gvt.fusion.no_reaction")
                : temperature < reaction.value().temperature()
                ? Component.translatable("message.ae2_gvt.fusion.reaction_cold", reaction.id().toString(), progress, reaction.value().time(), reaction.value().temperature())
                : Component.translatable("message.ae2_gvt.fusion.reaction", reaction.id().toString(), progress, reaction.value().time());
        return Component.translatable("message.ae2_gvt.fusion.info",
                Component.translatable(formed() ? "message.ae2_gvt.fusion.formed" : "message.ae2_gvt.fusion.not_formed"),
                Component.translatable(online() ? "message.ae2_gvt.fusion.online" : "message.ae2_gvt.fusion.offline"),
                (long) temperature, energyCap, burning, giving, doing);
    }

    /** For the screen. */
    public FusionStatus status() {
        if (!formed())
            return FusionStatus.NONE;
        if (reaction == null)
            return new FusionStatus(waitingFor(), 0, burning, giving);
        int need = reaction.value().temperature();
        return new FusionStatus(temperature >= need ? FusionStatus.State.RUNNING : equilibrium() >= need ? FusionStatus.State.HEATING : FusionStatus.State.TOO_COLD,
                need, burning, giving);
    }

    /** The reactions going on, or waiting for the heat, all of them together. */
    public List<Work> works() {
        return !formed() || reaction == null ? List.of()
                : List.of(new Work(products));
    }

    /** Why there is no reaction. */
    private FusionStatus.State waitingFor() {
        boolean connected = false;
        for (long p : assemblies) {
            BlockPos at = BlockPos.of(p);
            if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof AssemblyBlockEntity assembly) || assembly.activeGrid() == null)
                continue;
            connected = true;
            for (AssemblyOrder order : assembly.orders()) {
                var holder = FusionReactions.of(order, level);
                if (holder != null && holder.value().outputs().stream().anyMatch(out -> order.undelivered(out.what()) > 0))
                    return FusionStatus.State.FULL;
            }
        }
        return connected ? FusionStatus.State.IDLE : FusionStatus.State.UNCONNECTED;
    }

    public long energyCap() {
        return energyCap;
    }

    public boolean formed() {
        return getBlockState().getValue(FusionController.FORMED);
    }

    /** Energy really burnt this tick. */
    /** FE waiting in the input buffer (from the energy ports). */
    public long storedFe() {
        return storedFe;
    }

    /** FE a reaction gave back, waiting for cables to draw it. */
    public long outFe() {
        return outFe;
    }

    public long energyIn() {
        return burning;
    }

    /** Energy given back this tick, while a reaction runs. */
    public long energyOut() {
        return giving;
    }

    public void setEnergyCap(long cap) {
        energyCap = Math.max(0, Math.min(MAX_CAP, cap));
        saveChanges();
        markForUpdate();
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("temperature", temperature);
        tag.putLong("energyCap", energyCap);
        tag.putLong("storedFe", storedFe);
        tag.putLong("outFe", outFe);
        if (chamber != null) {
            tag.putLong("chamber", chamber.asLong());
        }
        ListTag left = new ListTag();
        leftovers.forEach((key, amount) -> left.add(GenericStack.writeTag(registries, new GenericStack(key, amount))));
        tag.put("leftovers", left);
        upgrades.writeToNBT(tag, "upgrades", registries);
    }

    @Override
    public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        temperature = tag.contains("temperature") ? tag.getDouble("temperature") : FusionPower.ambient();
        energyCap = tag.getLong("energyCap");
        storedFe = tag.getLong("storedFe");
        outFe = tag.getLong("outFe");
        chamber = tag.contains("chamber") ? BlockPos.of(tag.getLong("chamber")) : null;
        progress = 0;       // a half-done reaction starts again: its order, materials and all, is saved in the assembly
        reaction = null;
        work = null;
        leftovers.clear();
        // the slots of older versions, and what of them has not gone back yet
        for (String list : new String[] {"leftovers", "inputs", "output_stacks"})
            for (Tag entry : tag.getList(list, Tag.TAG_COMPOUND))
                leftOver(GenericStack.readTag(registries, (CompoundTag) entry));
        // still older ones, with plain item slots and one for a catalyst
        for (String slots : new String[] {"outputs", "catalyst"}) {
            AppEngInternalInventory old = new AppEngInternalInventory(20);
            old.readFromNBT(tag, slots, registries);
            for (ItemStack stack : old)
                leftOver(GenericStack.fromItemStack(stack));
        }
        upgrades.readFromNBT(tag, "upgrades", registries);
    }

    private void leftOver(@Nullable GenericStack stack) {
        if (stack != null && stack.amount() > 0)
            leftovers.merge(stack.what(), stack.amount(), (a, b) -> a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b);
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeDouble(temperature);
        data.writeLong(energyCap);
        data.writeLong(burning);
        data.writeLong(chamber == null ? Long.MIN_VALUE : chamber.asLong());
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        temperature = data.readDouble();
        energyCap = data.readLong();
        burning = data.readLong();
        long low = data.readLong();
        chamber = low == Long.MIN_VALUE ? null : BlockPos.of(low);
        return changed;
    }

}
