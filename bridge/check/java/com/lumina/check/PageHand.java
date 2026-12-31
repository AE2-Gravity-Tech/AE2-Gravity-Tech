package com.lumina.check;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import com.lumina.bridge.screen.Page;

/** Development only: works the pattern graph's page as a player's mouse and keys do. It looks into the page to find what is where. In Java 8. */
final class PageHand {
    private static final int SIDE = 108, HEAD = 26;
    private final Page page;

    /** @param screen a version's own, with the page in a field of that name */
    PageHand(Object screen) {
        page = (Page) field(screen, "page");
    }

    private static Object field(Object of, String name) {
        try {
            Field field = of.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(of);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object part(Object of, String name) {
        try {
            Method method = of.getClass().getDeclaredMethod(name);
            method.setAccessible(true);
            return method.invoke(of);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** On the network's page: the so-many-th thing in its head that can be pressed, "back" is 0. They come last of all. */
    void tab(int number) {
        List<?> spots = (List<?>) field(page, "presses");
        Object spot = spots.get(spots.size() - 6 + number);
        click((Integer) part(spot, "x") + 3, (Integer) part(spot, "y") + 3);
    }

    void click(double x, double y) {
        page.pressed(x, y, 0);
        page.released(x, y);
    }

    /** So far from the right edge. */
    void clickRight(double x, double y) {
        click((Integer) field(page, "width") - x, y);
    }

    void escape() {
        page.escaped();
    }

    void type(String text) {
        page.typed(text);
    }

    void key(Page.Press key) {
        page.pressed(key);
    }

    /** One of the settings on the nodes, by its number. */
    void chip(int wanted) {
        double zoom = (Float) field(page, "zoom"), panX = (Double) field(page, "panX"), panY = (Double) field(page, "panY");
        int i = 0;
        for (Object box : (List<?>) field(page, "nodes"))
            for (Object chip : (List<?>) part(box, "chips"))
                if (!(Boolean) part(chip, "plain") && i++ == wanted) {
                    click(SIDE + panX + ((Integer) part(chip, "x") + 3) * zoom, HEAD + panY + ((Integer) part(chip, "y") + 5) * zoom);
                    return;
                }
        throw new IllegalStateException("no setting " + wanted + " of " + i);
    }

    /** What the page shows, for the log. */
    String said() {
        return "choosing " + field(page, "choosing") + ", nodes " + ((List<?>) field(page, "nodes")).size() + ", cards " + ((List<?>) field(page, "cards")).size()
                + ", products " + ((List<?>) field(page, "products")).size();
    }
}
