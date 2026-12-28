package com.lumina.bridge.modern;

import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionHost;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.network.NetworkService;
import net.minecraft.server.level.ServerLevel;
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
}
