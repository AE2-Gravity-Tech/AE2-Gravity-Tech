package com.lumina.bridge.recipe;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.screen.Canvas;

import java.util.List;

/** A part of a recipe's picture that moves with the mouse. Places are from the recipe's corner. */
public interface Live {
    /**
     * @param down  the left button is held, wherever the mouse is
     * @param wheel the viewer hands on the wheel, as {@link #scrolled}; if not, it needs buttons for that
     */
    void draw(Canvas to, double x, double y, boolean down, boolean wheel);

    /** True when it is over it. */
    boolean scrolled(double x, double y, double by, boolean shift);

    /** Empty beside it. */
    List<Text> hint(double x, double y, boolean wheel);

    /** More lines for the recipe's first slot. */
    List<Text> first();
}
