package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.network.NetworkNode;
import org.jetbrains.annotations.Nullable;

/** Where an ME cable joins the hub. The controller links itself to it while the hub is formed, and works only through one with a channel. */
public final class HubPort implements Machine {
    /** Dense: the other parts of its machine may get their channels through it. */
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(true, true, true);

    private final Site site;
    private @Nullable NetworkNode node;

    HubPort(Site site) {
        this.site = site;
    }

    /** Null until it is started. */
    public @Nullable NetworkNode node() {
        return node;
    }

    @Override
    public void started() {
        node = site.node(NODE);
    }

    @Override
    public void stopped() {
        node = null;
    }
}
