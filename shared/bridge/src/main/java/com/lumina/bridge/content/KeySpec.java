package com.lumina.bridge.content;

import java.util.function.Consumer;

/**
 * A key the player can change in the game's settings, where the lang key "key.ae2_gvt.(id)" names it.
 *
 * @param letter  which it is at first
 * @param pressed on the server; the player may be up to anything
 */
public record KeySpec(String id, char letter, Consumer<Wearer> pressed) {
}
