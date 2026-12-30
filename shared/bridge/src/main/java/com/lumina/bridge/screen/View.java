package com.lumina.bridge.screen;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** An open screen on the player's computer. Places are from the screen's own upper left corner. */
public interface View {
    /** Once, when it opens. */
    void opened(Controls controls);

    /** Before each frame, with what the panel said last; empty until then. */
    void update(Data shown);

    /** On the texture and under the items. */
    void draw(Canvas canvas);

    /** Over the items. */
    default void drawOver(Canvas canvas) {
    }

    /** @param up 1 away from the player, -1; true when something here was meant */
    default boolean wheel(int x, int y, int up) {
        return false;
    }

    /** On none of its buttons and slots; true when something here was meant. */
    default boolean clicked(int x, int y, int button) {
        return false;
    }

    /** What to say about the place under the mouse; empty for nothing. */
    default List<Text> hint(int x, int y) {
        return List.of();
    }

    /** What a view can put on its screen and do. */
    interface Controls {
        /** To {@link Panel#act}. */
        void act(String what, int value);

        /** A 16 by 16 button left of the screen, the next below the last. */
        void button(Button button);

        /** 12 wide; the wheel turns it wherever the mouse is on the screen. */
        Scroll scroll(int left, int top, int height);

        /** How many slots of a block are there, from the first on; the others are not to be seen. */
        void slots(String name, int there);

        boolean isShiftDown();

        /** What the panel wrote as data; null when it is not in the game. */
        @Nullable Key read(Data key);
    }

    interface Button {
        /** 8 rows of 8, '#' where it is lit; none when there is something else on it. */
        default List<String> icon() {
            return List.of();
        }

        /** A number or the like in the place of a picture. */
        default @Nullable String label() {
            return null;
        }

        /** A thing in the place of a picture. */
        default @Nullable Key thing() {
            return null;
        }

        /** Looks like a slot with {@link #thing} in it. Only on a screen that is not ours. */
        default boolean isSlot() {
            return false;
        }

        /** Asked before each frame: the next one takes its place while it is not there. */
        default boolean isThere() {
            return true;
        }

        List<Text> hint();

        void pressed();

        /** With the right mouse button. */
        default void pressedBack() {
        }
    }

    interface Scroll {
        /** The last row it goes to; 0 when there is nothing to scroll. */
        void rows(int last);

        int row();
    }
}
