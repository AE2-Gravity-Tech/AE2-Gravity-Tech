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

    /** On an order's page: the so-many-th thing of a panel ("order", "plan") that can be pressed. */
    void press(String panel, int number) {
        ((Runnable) field(((List<?>) field(field(page, panel), "buttons")).get(number), "does")).run();
    }

    /** An order's page is there, as far as what is looked at next needs it. */
    static boolean isOrder(Object screen, boolean planned) {
        if (screen == null || !screen.getClass().getSimpleName().matches("PageScreen|PageGui"))
            return false;
        Object page = field(screen, "page");
        return page.getClass().getSimpleName().equals("OrderPage") && (!planned || field(field(page, "plan"), "shown") != null);
    }

    /** So far from the upper left corner of the plan. */
    void plan(int x, int y) {
        Object plan = field(page, "plan");
        click((Integer) field(plan, "left") + x, (Integer) field(plan, "top") + y);
    }

    /** On the page of a network's theory: the button to the whole graph, the last thing before the head's. */
    void whole() {
        List<?> spots = (List<?>) field(page, "presses");
        Object spot = spots.get(spots.size() - 7);
        click((Integer) part(spot, "x") + 3, (Integer) part(spot, "y") + 3);
    }

    /** On the whole graph: the button over ("USES") or under ("RECIPES") the first item from that number on that has one. */
    void side(String which, int from) {
        side(which, from, true);
    }

    /** Moves the graph so that the button is in the middle of the window, where the mouse is; or presses it. */
    void side(String which, int from, boolean press) {
        try {
            Object view = field(field(page, "graph"), "view");
            Class<?> graph = view.getClass().getSuperclass();
            Object layout = inherited(graph, "layout", view);
            float zoom = (Float) inherited(graph, "zoom", view), panX = (Float) inherited(graph, "panX", view), panY = (Float) inherited(graph, "panY", view);
            Method button = null;
            for (Method method : graph.getDeclaredMethods())
                if (method.getName().equals("sideButton"))
                    button = method;
            button.setAccessible(true);
            List<?> nodes = (List<?>) field(layout, "nodes");
            for (Object node : nodes.subList(from, nodes.size()))
                for (Object side : button.getParameterTypes()[1].getEnumConstants()) {
                    int[] at = side.toString().equals(which) ? (int[]) button.invoke(view, node, side) : null;
                    if (at != null && !press) {
                        move(graph, "panX", view, (Integer) field(page, "width") / 2f - (at[0] + 4) * zoom);
                        move(graph, "panY", view, (Integer) field(page, "height") / 2f - (at[1] + 4) * zoom);
                        return;
                    }
                    if (at != null) {
                        click((at[0] + 4) * zoom + panX, (at[1] + 4) * zoom + panY);
                        return;
                    }
                }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void move(Class<?> in, String name, Object of, float to) throws ReflectiveOperationException {
        Field field = in.getDeclaredField(name);
        field.setAccessible(true);
        field.setFloat(of, to);
    }

    private static Object inherited(Class<?> in, String name, Object of) throws ReflectiveOperationException {
        Field field = in.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(of);
    }

    void click(double x, double y) {
        page.pressed(x, y, 0);
        page.released(x, y);
    }

    /** So far from the right edge. */
    void clickRight(double x, double y) {
        click((Integer) field(page, "width") - x, y);
    }

    void wheel(double x, double y, double up) {
        page.wheel(x, y, up);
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
