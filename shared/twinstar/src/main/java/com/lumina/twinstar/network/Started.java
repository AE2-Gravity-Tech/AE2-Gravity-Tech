package com.lumina.twinstar.network;

import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.Refusal;
import com.lumina.twinstar.algorithm.execution.Job;
import org.jetbrains.annotations.Nullable;

/** What came of starting a plan: exactly one of an active job, a refusal or a pending retry. */
public record Started(@Nullable Job job, @Nullable Refusal refusal, @Nullable NetworkJob pending) {
    public Started(@Nullable Job job, @Nullable Refusal refusal) {
        this(job, refusal, null);
    }

    static Started refused(Refusal why) {
        return new Started(null, why);
    }
}
