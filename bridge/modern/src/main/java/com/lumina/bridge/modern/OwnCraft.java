package com.lumina.bridge.modern;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import com.google.common.collect.ImmutableSet;
import com.lumina.bridge.network.Craft;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.Future;

/** Made by AE2's own CPUs. */
final class OwnCraft implements Craft, ICraftingRequester {
    private final IGrid grid;
    private final IGridNode node;
    private final IActionSource source = IActionSource.ofMachine(this);
    private @Nullable Future<ICraftingPlan> plan;
    private @Nullable ICraftingLink link;

    OwnCraft(IGrid grid, IGridNode node, AEKey what, long amount) {
        this.grid = grid;
        this.node = node;
        plan = grid.getCraftingService().beginCraftingCalculation(node.getLevel(), () -> source, what, amount, CalculationStrategy.CRAFT_LESS);
    }

    @Override
    public Stage look(boolean wanted) {
        if (link != null)
            return link.isCanceled() ? Stage.FAILED : link.isDone() ? Stage.DONE : Stage.RUNNING;
        if (plan == null)
            return Stage.FAILED;
        if (!plan.isDone())
            return Stage.PLANNING;
        ICraftingPlan made = null;
        try {
            made = plan.get();
        } catch (Exception e) {
            // it was dropped or went wrong: there is no plan
        }
        plan = null;
        if (!wanted)
            return Stage.DONE;
        if (made == null || made.simulation())
            return Stage.FAILED;
        ICraftingSubmitResult started = grid.getCraftingService().submitJob(made, this, null, false, source);
        link = started.successful() ? started.link() : null;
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
    public long insertCraftedItems(ICraftingLink link, AEKey what, long amount, Actionable mode) {
        return 0;
    }

    @Override
    public void jobStateChange(ICraftingLink link) {
    }

    @Override
    public IGridNode getActionableNode() {
        return node;
    }
}
