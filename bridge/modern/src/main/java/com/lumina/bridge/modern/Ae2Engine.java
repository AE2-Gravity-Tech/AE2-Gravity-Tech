package com.lumina.bridge.modern;

import appeng.api.networking.IGridService;
import com.lumina.bridge.network.NetworkService;

/** What AE2 knows the engine's service by; {@link Ae2Grid} is it. */
public interface Ae2Engine extends IGridService {
    NetworkService engine();
}
