package com.lumina.bridge.modern;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A hub's node. It is also a storage of the network, of the highest priority, that takes only what jobs wait for: so what machines make
 * comes to the jobs and not into the drives.
 */
final class Ae2Host implements HostNode, IActionHost {
    final NetworkHost host;
    final ServerLevel level;
    private final IManagedGridNode node;

    private static final IGridNodeListener<Ae2Host> LISTENER = new IGridNodeListener<>() {
        @Override
        public void onSaveChanges(Ae2Host owner, IGridNode node) {
            owner.host.changed();
        }
    };

    Ae2Host(ServerLevel level, Pos pos, NetworkHost host) {
        this.host = host;
        this.level = level;
        this.node = GridHelper.createManagedNode(this, LISTENER).setInWorldNode(false).setFlags(GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(10)
                .addService(IStorageProvider.class, new Returns()).addService(ICraftingProvider.class, new Patterns());
        node.create(level, Positions.toMc(pos));
    }

    boolean isActive() {
        return node.isActive();
    }

    @Override
    public @Nullable IGridNode getActionableNode() {
        return node.getNode();
    }

    @Override
    public boolean connect(Pos pos, Face face) {
        IGridNode there = GridHelper.getExposedNode(level, Positions.toMc(pos), Positions.toMc(face));
        if (there == null || node.getNode() == null)
            return false;
        GridHelper.createConnection(node.getNode(), there);
        return true;
    }

    @Override
    public @Nullable NetworkService service() {
        return node.getGrid() == null ? null : node.getGrid().getService(Ae2Engine.class).engine();
    }

    @Override
    public void patternsChanged() {
        ICraftingProvider.requestUpdate(node);
    }

    @Override
    public void destroy() {
        node.destroy();
    }

    private final class Returns implements IStorageProvider, MEStorage {
        @Override
        public void mountInventories(IStorageMounts mounts) {
            mounts.mount(this, Integer.MAX_VALUE);
        }

        private long take(AEKey what, long amount, boolean simulate) {
            NetworkService engine = service();
            return engine == null ? 0 : engine.insert(Keys.of(what), amount, simulate);
        }

        @Override
        public boolean isPreferredStorageFor(AEKey what, IActionSource source) {
            return take(what, 1, true) > 0;
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            return take(what, amount, mode == Actionable.SIMULATE);
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
        }

        @Override
        public Component getDescription() {
            return Component.literal("TwinStar");
        }
    }

    /** The patterns the hub holds. AE2's own CPUs plan with them too, but nothing can be sent here: only the engine makes them. */
    final class Patterns implements ICraftingProvider {
        @Override
        public List<IPatternDetails> getAvailablePatterns() {
            List<IPatternDetails> out = new ArrayList<>();
            for (Key item : host.patterns())
                if (item.handle(AEItemKey.class) != null) {
                    IPatternDetails details = PatternDetailsHelper.decodePattern(item.handle(AEItemKey.class), level);
                    if (details != null)
                        out.add(details);
                }
            return out;
        }

        @Override
        public boolean pushPattern(IPatternDetails details, KeyCounter[] inputs) {
            return false;
        }

        @Override
        public boolean isBusy() {
            return true;
        }
    }
}
