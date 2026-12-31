package com.lumina.ae2_gvt.fusion;

import com.lumina.bridge.Face;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.port.Energy;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Where cables of energy join the fusion generator: what they bring is burnt first, and what the reactions give they may draw. It holds nothing itself. */
public final class EnergyPort implements Machine, Energy {
    private final Site site;

    EnergyPort(Site site) {
        this.site = site;
    }

    private @Nullable FusionController controller() {
        return Tower.controllerOf(site.world(), site.pos());
    }

    @Override
    public Energy energy(@Nullable Face side) {
        return this;
    }

    @Override
    public long insert(long amount, boolean simulate) {
        FusionController controller = controller();
        return controller == null ? 0 : controller.takeIn(amount, simulate);
    }

    @Override
    public long extract(long amount, boolean simulate) {
        FusionController controller = controller();
        return controller == null ? 0 : controller.giveOut(amount, simulate);
    }

    @Override
    public boolean gives() {
        return true;
    }

    /** What goes through the whole generator: a port knows nothing of its own. */
    @Override
    public List<Text> about() {
        FusionController controller = controller();
        return controller == null ? List.of() : controller.aboutEnergy();
    }

    /** What can be drawn, not what was put in. */
    @Override
    public long stored() {
        FusionController controller = controller();
        return controller == null ? 0 : controller.toGiveOut();
    }

    @Override
    public long capacity() {
        FusionController controller = controller();
        return controller == null ? 0 : Math.max(controller.holdsToGive(), controller.toGiveOut());       // it gives less now than when it was filled
    }
}
