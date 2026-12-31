package com.lumina.twinstar.network;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.twinstar.algorithm.model.Amount;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** The CPU keeps this same handle when the retry becomes a running job. Server thread only. */
final class Replan implements NetworkJob {
    private final NetworkEngine engine;
    private final Key target;
    private final Amount amount;
    final @Nullable UUID player;
    private final long started = System.nanoTime();
    private @Nullable CompletableFuture<Planned> future;
    private @Nullable EngineJob running;
    private boolean suspended;

    Replan(NetworkEngine engine, Key target, Amount amount, @Nullable UUID player) {
        this.engine = engine;
        this.target = target;
        this.amount = amount;
        this.player = player;
        future = engine.planAsync(target, amount, false);
    }

    Data save(Network network) {
        Data data = new Data().put("target", network.writeKey(target))
                .putString("amount", amount.toString()).putBoolean("suspended", suspended);
        if (player != null)
            data.putUUID("player", player);
        return data;
    }

    boolean ready() {
        return future.isDone();
    }

    @Nullable Planned result() {
        return future.isCompletedExceptionally() ? null : future.getNow(null);
    }

    void attach(EngineJob job) {
        running = job;
        future = null;
        running.setSuspended(suspended);
    }

    @Nullable EngineJob running() {
        return running;
    }

    void discard() {
        future.cancel(false);
        future = null;
    }

    @Override
    public Key target() {
        return target;
    }

    @Override
    public long amount() {
        return amount.saturatedLong();
    }

    @Override
    public long total() {
        return running == null ? amount() : running.total();
    }

    @Override
    public long left() {
        if (running != null)
            return running.left();
        return isFinished() ? 0 : amount();
    }

    @Override
    public long elapsedNanos() {
        return System.nanoTime() - started;
    }

    @Override
    public long held() {
        return running == null ? 0 : running.held();
    }

    @Override
    public boolean isFinished() {
        return running == null ? future == null : running.isFinished();
    }

    @Override
    public boolean isSuspended() {
        return running == null ? suspended : running.isSuspended();
    }

    @Override
    public void setSuspended(boolean suspended) {
        if (running == null)
            this.suspended = suspended;
        else
            running.setSuspended(suspended);
    }

    @Override
    public void cancel() {
        if (running != null)
            running.cancel();
        else if (future != null)
            engine.cancel(this);
    }

    @Override
    public void status(Lines lines) {
        if (running != null)
            running.status(lines);
        else if (future != null)
            lines.line(target, 0, 0, amount());
    }
}
