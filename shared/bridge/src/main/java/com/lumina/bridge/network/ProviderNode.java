package com.lumina.bridge.network;

/** The place in a network of a {@link PatternHolder}. */
public interface ProviderNode extends NetworkNode {
    /** {@link PatternHolder#patterns} are others now. */
    void patternsChanged();
}
