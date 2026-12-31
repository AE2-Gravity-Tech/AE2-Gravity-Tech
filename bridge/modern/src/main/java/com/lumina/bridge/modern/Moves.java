package com.lumina.bridge.modern;

import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.helpers.InterfaceLogicHost;
import appeng.parts.automation.ExportBusPart;
import com.lumina.bridge.Place;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.Moved;

/** What machines bring into a network and take out of it. */
public final class Moves {
    private Moves() {
    }

    public static void moved(AEKey what, long amount, IActionSource source, boolean in) {
        if (Moved.told == null || source == null || source.player().isPresent() || source.machine().isEmpty())
            return;
        IGridNode node = source.machine().get().getActionableNode();
        Object owner = node == null ? null : node.getOwner();
        // ours say themselves what they do
        Place from = owner instanceof Ae2Node ? null : Places.of(owner);
        if (from != null)
            Moved.told.moved(from, Keys.of(what), amount, in ? Moved.How.IN : owner instanceof ExportBusPart ? Moved.How.BUS : owner instanceof InterfaceLogicHost ? Moved.How.INTERFACE : Moved.How.OTHER);
    }
}
