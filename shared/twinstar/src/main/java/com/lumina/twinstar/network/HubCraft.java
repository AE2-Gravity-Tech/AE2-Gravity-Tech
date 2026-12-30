package com.lumina.twinstar.network;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Craft;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkService;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.planning.Plan;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

/** Made by the hub: as much of it as there is material for. */
final class HubCraft implements Craft {
    private final NetworkEngine engine;
    private final Key what;
    private final long need;
    private @Nullable CompletableFuture<Planned> plan;
    private @Nullable NetworkJob job;
    private boolean more;

    HubCraft(NetworkEngine engine, Key what, long need) {
        this.engine = engine;
        this.what = what;
        this.need = need;
        plan = engine.planAsync(what, Amount.of(need), true);
    }

    /** One that runs already, from before the world was loaded. */
    HubCraft(NetworkEngine engine, NetworkJob running) {
        this.engine = engine;
        this.job = running;
        what = running.target();
        need = running.amount();
    }

    @Override
    public Stage look(boolean wanted) {
        if (job != null)
            return NetworkEngine.wasCancelled(job) ? Stage.FAILED : job.isFinished() ? Stage.DONE : engine.has(job) ? Stage.RUNNING : Stage.FAILED;
        if (plan == null)
            return Stage.FAILED;
        if (!plan.isDone())
            return Stage.PLANNING;
        if (!wanted) {
            plan = null;
            return Stage.DONE;
        }
        Planned made = plan.isCompletedExceptionally() || plan.isCancelled() ? null : plan.getNow(null);
        plan = null;
        if (made == null || !made.isComplete() || !made.fits() || made.amount() <= 0)
            return Stage.FAILED;
        // a recipe that takes some of its own product: enough is made that there is as much more of it as was asked for
        if (!more && made.amount() == need) {
            int target = made.plan().target;
            long consumed = made.plan().pulled.get(target).saturatedLong() - made.plan().leftover.get(target).saturatedLong();
            long whole = Plan.amountForNetGain(need, consumed);
            if (whole <= 0)
                return Stage.FAILED;
            if (whole > need) {
                more = true;
                plan = engine.planAsync(what, Amount.of(whole), true);
                return Stage.PLANNING;
            }
        }
        NetworkService.Submitted started = engine.submit(made, null, false);
        job = started.job();
        return job == null ? Stage.FAILED : Stage.RUNNING;
    }

    @Override
    public void drop() {
        if (plan != null)
            plan.cancel(false);
        plan = null;
    }
}
