package com.lumina.bridge.modern;

import appeng.api.inventories.InternalInventory;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.networking.pathing.ControllerState;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEItemKey;
import appeng.helpers.patternprovider.PatternContainer;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.port.ItemSlots;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** One of our blocks in an ME network. */
class Ae2Node implements NetworkNode, IActionHost {
    final ServerLevel level;
    final Spec spec;
    final IManagedGridNode node;
    private final Pos pos;

    private static final IGridNodeListener<Ae2Node> LISTENER = new IGridNodeListener<>() {
        @Override
        public void onSaveChanges(Ae2Node owner, IGridNode node) {
            owner.changed();
        }
    };

    Pos at() {
        return pos;
    }

    /** In no network until {@link #join}. */
    Ae2Node(ServerLevel level, Pos pos, Spec spec) {
        this.level = level;
        this.pos = pos;
        this.spec = spec;
        List<GridFlags> flags = new ArrayList<>();
        if (spec.channel())
            flags.add(GridFlags.REQUIRE_CHANNEL);
        if (spec.dense())
            flags.add(GridFlags.DENSE_CAPACITY);
        node = GridHelper.createManagedNode(this, LISTENER).setInWorldNode(spec.cables()).setFlags(flags.toArray(new GridFlags[0])).setIdlePowerUsage(1);
        if (spec.only() != null)
            node.setExposedOnSides(java.util.EnumSet.of(Positions.toMc(spec.only())));
        if (spec.source() != null) {
            node.setIdlePowerUsage(0);
            node.addService(appeng.api.storage.IStorageProvider.class, mounts -> mounts.mount(new CellItem.Added(spec.source().storage(), net.minecraft.network.chat.Component.empty())));
            if (spec.source().endlessPower())
                node.addService(appeng.api.networking.energy.IAEPowerStorage.class, new EndlessPower());
        }
    }

    private static final class EndlessPower implements appeng.api.networking.energy.IAEPowerStorage {
        /** What AE2 is told it holds: it wants a number. */
        private static final double SHOWN = 1e15;

        @Override
        public double injectAEPower(double amount, appeng.api.config.Actionable mode) {
            return amount;      // it takes none
        }

        @Override
        public double extractAEPower(double amount, appeng.api.config.Actionable mode, appeng.api.config.PowerMultiplier multiplier) {
            return amount;
        }

        @Override
        public double getAEMaxPower() {
            return SHOWN;
        }

        @Override
        public double getAECurrentPower() {
            return SHOWN;
        }

        @Override
        public boolean isAEPublicPowerStorage() {
            return true;
        }

        @Override
        public appeng.api.config.AccessRestriction getPowerFlow() {
            return appeng.api.config.AccessRestriction.READ;
        }
    }

    /** For a part of a cable, whose place in the network AE2 makes and takes away itself. */
    Ae2Node(ServerLevel level, Pos pos, Spec spec, IManagedGridNode node) {
        this.level = level;
        this.pos = pos;
        this.spec = spec;
        this.node = node;
    }

    void join() {
        node.create(level, Positions.toMc(pos));
    }

    void changed() {
    }

    public void destroy() {
        node.destroy();
    }

    @Override
    public @Nullable IGridNode getActionableNode() {
        return node.getNode();
    }

    private @Nullable IGridConnection to(NetworkNode other) {
        IGridNode own = node.getNode(), there = ((Ae2Node) other).node.getNode();
        if (own != null && there != null)
            for (IGridConnection c : own.getConnections())
                if (c.getOtherSide(own) == there)
                    return c;
        return null;
    }

    @Override
    public boolean mayLink(NetworkNode other) {
        IGridNode own = node.getNode(), there = ((Ae2Node) other).node.getNode();
        return own != null && there != null && (isAlone(own) || isAlone(there)) && !isAtOdds(own) && !isAtOdds(there);
    }

    private static boolean isAlone(IGridNode node) {
        return node.getGrid().getPathingService().getControllerState() == ControllerState.NO_CONTROLLER;
    }

    private static boolean isAtOdds(IGridNode node) {
        return node.getGrid().getPathingService().getControllerState() == ControllerState.CONTROLLER_CONFLICT;
    }

    @Override
    public boolean link(NetworkNode other) {
        IGridNode own = node.getNode(), there = ((Ae2Node) other).node.getNode();
        if (own == null || there == null)
            return false;
        if (to(other) == null)
            GridHelper.createConnection(own, there);
        return true;
    }

    @Override
    public void unlink(NetworkNode other) {
        IGridConnection c = to(other);
        if (c != null)
            c.destroy();
    }

    @Override
    public boolean linkTo(com.lumina.bridge.port.World world, Pos controller) {
        IGridNode own = node.getNode(), there = OwnController.node(((ModernWorld) world).level(), controller);
        if (own == null || there == null)
            return false;
        for (IGridConnection c : own.getConnections())
            if (c.getOtherSide(own) == there)
                return true;
        try {
            GridHelper.createConnection(own, there);
            return true;
        } catch (IllegalStateException e) {     // the other's security, or it is just going
            return false;
        }
    }

    @Override
    public void unlinkAll() {
        IGridNode own = node.getNode();
        if (own != null)
            for (IGridConnection c : List.copyOf(own.getConnections()))
                if (!c.isInWorld())
                    c.destroy();
    }

    @Override
    public boolean isLinked(NetworkNode other) {
        return to(other) != null;
    }

    @Override
    public boolean hasChannel() {
        return node.getNode() != null && node.getNode().meetsChannelRequirements();
    }

    @Override
    public boolean isActive() {
        return node.isActive();
    }

    @Override
    public @Nullable NetworkService service() {
        return node.getGrid() == null ? null : node.getGrid().getService(Ae2Engine.class).engine();
    }

    /** Listed first: a pattern taken out changes its provider, and the network is not walked through meanwhile. */
    @Override
    public List<ItemSlots> shelves() {
        List<ItemSlots> out = new ArrayList<>();
        if (node.getGrid() != null)
            for (Class<?> kind : node.getGrid().getMachineClasses())
                if (PatternContainer.class.isAssignableFrom(kind))
                    for (Object machine : node.getGrid().getActiveMachines(kind))
                        if (machine instanceof PatternContainer provider && provider.isVisibleInTerminal())
                            out.add(new Shelf(provider.getTerminalPatternInventory()));
        return out;
    }

    private record Shelf(InternalInventory source) implements ItemSlots {
        @Override
        public int size() {
            return source.size();
        }

        @Override
        public @Nullable Key key(int slot) {
            ItemStack stack = source.getStackInSlot(slot);
            return stack.isEmpty() ? null : Keys.of(AEItemKey.of(stack));
        }

        @Override
        public int count(int slot) {
            return source.getStackInSlot(slot).getCount();
        }

        @Override
        public int limit(int slot) {
            return source.getSlotLimit(slot);
        }

        @Override
        public boolean accepts(int slot) {
            return source.isItemValid(slot, source.getStackInSlot(slot));
        }

        @Override
        public int insert(int slot, Key key, int amount, boolean simulate) {
            return amount - source.insertItem(slot, key.handle(AEItemKey.class).toStack(amount), simulate).getCount();
        }

        @Override
        public int insert(Key key, int amount, boolean simulate) {
            int in = 0;
            for (int i = 0; i < size() && in < amount; i++)
                in += insert(i, key, amount - in, simulate);
            return in;
        }

        @Override
        public int extract(int slot, int amount, boolean simulate) {
            return source.extractItem(slot, amount, simulate).getCount();
        }
    }
}
