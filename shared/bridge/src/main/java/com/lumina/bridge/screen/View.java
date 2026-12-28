package com.lumina.bridge.screen;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;

import java.util.List;

/** An open screen on the player's computer. Places are from the screen's own upper left corner. */
public interface View {
    /** Once, when it opens. */
    void opened(Controls controls);

    /** Before each frame, with what the panel said last; empty until then. */
    void update(Data shown);

    /** On the texture and under the items. */
    void draw(Canvas canvas);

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
    }

    interface Button {
        /** 8 rows of 8, '#' where it is lit. */
        List<String> icon();

        List<Text> hint();

        void pressed();
    }

    interface Scroll {
        /** The last row it goes to; 0 when there is nothing to scroll. */
        void rows(int last);

        int row();
    }
}
