package com.lumina.bridge.screen;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/** What a {@link Page} can ask of the game it is open in. */
public interface Window {
    int width();

    int height();

    /** Screen pixels to one unit. */
    double scale();

    /** To the {@link Desk}. */
    void tell(Data what);

    void close();

    /** In the player's language. */
    String words(Text text);

    /** Whether there are words for a lang key. */
    boolean hasWords(String key);

    /** Of a line, in units. */
    int width(String text);

    /** The player is about to type, or not any more: input methods and the game's own keys go by it. */
    void typing(boolean on);

    /** Shift or Ctrl is down. */
    default boolean isShifted() {
        return false;
    }

    /** Into the bookmarks of the recipe viewer that is there; how many were new, -1 without one that can. */
    default int bookmark(Collection<Key> keys) {
        return -1;
    }

    String clipboard();

    void clipboard(String text);

    // ── things ──

    /** As they go to the desk and come from it. */
    Data write(Key key);

    /** Null when it is not in the game. */
    @Nullable Key read(Data data);

    /** What the player carries, each once. */
    List<Key> carried();

    /** Every item there is, as creative players see them: thousands. */
    List<Key> everything();

    /** It can stand in the world. */
    boolean isBlock(Key key);

    /** The names of the groups it is in; sorted. */
    List<String> tags(Key key);

    /** An item by its full name; null when there is none. */
    @Nullable Key named(String id);

    /** The language chosen: names read before are others in another. */
    String language();

    /** Up to {@code width} units of it, with three dots where something is cut off. */
    default String cut(String text, int width) {
        if (width(text) <= width)
            return text;
        int low = 0, high = text.length(), dots = width("…");
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (width(text.substring(0, middle)) + dots <= width)
                low = middle;
            else
                high = middle - 1;
        }
        return text.substring(0, low) + "…";
    }
}
