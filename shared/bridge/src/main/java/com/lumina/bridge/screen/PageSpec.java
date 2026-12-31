package com.lumina.bridge.screen;

import com.lumina.bridge.content.Site;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A screen that fills the window and has no slots.
 *
 * @param desk its side on the server, one for each time a player opens it at a machine
 * @param page its side on the player's computer
 */
public record PageSpec(String id, Function<Site, Desk> desk, Supplier<Page> page) {
}
