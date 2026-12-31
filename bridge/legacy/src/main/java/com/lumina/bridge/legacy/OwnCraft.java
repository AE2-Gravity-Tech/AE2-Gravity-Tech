package com.lumina.bridge.legacy;

import java.util.concurrent.Future;

import com.google.common.collect.ImmutableSet;
import com.lumina.bridge.network.Craft;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
//? if >=1.8 {
import appeng.api.networking.security.IActionSource;
import appeng.me.helpers.MachineSource;
//?} else {
/*import appeng.api.networking.security.MachineSource;
import appeng.api.util.AECableType;
import net.minecraftforge.common.util.ForgeDirection;
*///?}
import org.jetbrains.annotations.Nullable;

/** Made by AE2's own CPUs: all of it, or none when there is not enough material. */
final class OwnCraft implements Craft, ICraftingRequester {
    private final ICraftingGrid crafting;
    private final IGridNode node;
    private final MachineSource source = new MachineSource(this);
    private @Nullable Future<ICraftingJob> plan;
    private @Nullable ICraftingLink link;

    //? if >=1.8 {
    OwnCraft(IGrid grid, IGridNode node, IAEItemStack what) {
    //?} else {
    /*OwnCraft(IGrid grid, IGridNode node, IAEStack<?> what) {
    *///?}
        this.node = node;
        crafting = grid.getCache(ICraftingGrid.class);
        plan = crafting.beginCraftingJob(node.getWorld(), grid, source, what, null);
    }

    @Override
    public Stage look(boolean wanted) {
        if (link != null)
            return link.isCanceled() ? Stage.FAILED : link.isDone() ? Stage.DONE : Stage.RUNNING;
        if (plan == null)
            return Stage.FAILED;
        if (!plan.isDone())
            return Stage.PLANNING;
        ICraftingJob made = null;
        try {
            made = plan.get();
        } catch (Exception e) {
            // it was dropped or went wrong: there is no plan
        }
        plan = null;
        if (!wanted)
            return Stage.DONE;
        if (made == null || made.isSimulation())
            return Stage.FAILED;
        link = crafting.submitJob(made, this, null, false, source);
        return link == null ? Stage.FAILED : Stage.RUNNING;
    }

    @Override
    public void drop() {
        if (plan != null)
            plan.cancel(true);
        plan = null;
    }

    @Override
    public ImmutableSet<ICraftingLink> getRequestedJobs() {
        return link == null ? ImmutableSet.of() : ImmutableSet.of(link);
    }

    /** None is taken here, so it goes into the network. */
    @Override
    public IAEItemStack injectCraftedItems(ICraftingLink link, IAEItemStack items, Actionable mode) {
        return items;
    }

    @Override
    public void jobStateChange(ICraftingLink link) {
    }

    @Override
    public IGridNode getActionableNode() {
        return node;
    }

    //? if <1.8 {
    /*@Override
    public IAEStack<?> injectCraftedItems(ICraftingLink link, IAEStack<?> items, Actionable mode) {
        return items;
    }

    @Override
    public IGridNode getGridNode(ForgeDirection side) {
        return node;
    }

    @Override
    public AECableType getCableConnectionType(ForgeDirection side) {
        return AECableType.NONE;
    }

    @Override
    public void securityBreak() {
    }
    *///?}
}
