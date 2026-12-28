package com.lumina.twinstar.network;

import com.lumina.bridge.network.Refusal;
import com.lumina.twinstar.algorithm.execution.Job;
import org.jetbrains.annotations.Nullable;

/** What came of starting a plan: the job, or why there is none. */
public record Started(@Nullable Job job, @Nullable Refusal refusal) {
    static Started refused(Refusal why) {
        return new Started(null, why);
    }
}
