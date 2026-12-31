package com.lumina.bridge.network;

/**
 * What the network of an ME controller has to give.
 *
 * @param online it runs
 * @param used   channels
 * @param all    those its controllers give; -1 without end
 */
public record Channels(boolean online, int used, long all) {
}
