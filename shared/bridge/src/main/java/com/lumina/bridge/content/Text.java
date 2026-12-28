package com.lumina.bridge.content;

import java.util.List;

/**
 * Text the player reads in their own language.
 *
 * @param key  a lang key
 * @param with what goes into its %s: numbers, words, other texts, or a {@link com.lumina.bridge.key.Key} for that thing's name
 */
public record Text(String key, List<Object> with) {
    public static Text of(String key, Object... with) {
        return new Text(key, List.of(with));
    }

    /** The same in every language, as numbers are. */
    public static Text plain(String text) {
        return of("%s", text);
    }
}
