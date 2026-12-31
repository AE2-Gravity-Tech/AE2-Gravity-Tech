package com.lumina.bridge.content;

import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * An ore of the game or of any mod, and how the normal world makes it.
 *
 * @param kind   what mining it gives; one ore has blocks for several rocks
 * @param all    those blocks, the plainest first
 * @param block  the one that grows where there is the most of it
 * @param rock   what that takes the place of; null when it is not known
 * @param blocks of it that a chunk gets, about; 0 when it is not known
 */
public record Ore(Key kind, List<Key> all, Key block, @Nullable Key rock, double blocks) {
}
