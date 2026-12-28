package com.lumina.bridge.legacy;

import com.lumina.bridge.network.NetworkService;

import appeng.api.networking.IGridCache;

/** What AE2 knows the engine's service by; {@link Ae2Grid} is it. */
public interface Ae2Engine extends IGridCache {
    NetworkService engine();
}
