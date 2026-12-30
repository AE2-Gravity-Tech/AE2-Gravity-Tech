package com.lumina.bridge.screen;

import com.lumina.bridge.data.Data;

/** An open screen that fills the window, on the player's computer. Places are from the window's upper left corner. */
public interface Page {
    enum Press {
        ENTER, BACKSPACE, DELETE, LEFT, RIGHT, UP, DOWN, HOME, END, UNDO, COPY, CUT, PASTE, SELECT_ALL
    }

    int LEFT = 0;

    /** Once, first of all. */
    void opened(Window window);

    /** What its {@link Desk} says. */
    void told(Data said);

    /** 20 times a second. */
    default void tick() {
    }

    void draw(Brush brush, int mouseX, int mouseY);

    default void pressed(double x, double y, int button) {
    }

    default void dragged(double x, double y, double dx, double dy) {
    }

    default void released(double x, double y) {
    }

    /** @param up how far, away from the player */
    default void wheel(double x, double y, double up) {
    }

    default void pressed(Press key) {
    }

    /** As text, whatever was typed to make it. */
    default void typed(String text) {
    }

    /** The escape key; false closes the page. */
    default boolean escaped() {
        return false;
    }
}
