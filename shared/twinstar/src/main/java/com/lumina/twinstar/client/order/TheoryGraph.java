package com.lumina.twinstar.client.order;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.Window;
import org.jetbrains.annotations.Nullable;

/** The whole theory layer as a graph, over the page that opened it: {@link TheoryGraphView} with what it knows. */
public final class TheoryGraph {
    private static final int STATUS_TICKS = 20;
    private final Window window;
    private final TheoryData data;
    private final TheoryGraphView view;
    private int ticks;

    /** @param start the item shown first; null: nothing until the player searches, or asks for all */
    public TheoryGraph(Window window, @Nullable Key start, Runnable back) {
        this.window = window;
        data = new TheoryData(window);
        view = new TheoryGraphView(new Kit(window), data, start, back);
    }

    public void told(Data said) {
        data.told(said);
    }

    public void tick() {
        if (ticks++ % STATUS_TICKS == 0)
            data.askStatus();
        view.tick();
    }

    public void draw(Brush g, int mouseX, int mouseY) {
        view.resize(window.width(), window.height());
        view.render(g, mouseX, mouseY);
    }

    public void pressed(double x, double y, int button) {
        view.blurSearch(x, y);
        view.mouseClicked(x, y, button);
    }

    public void dragged(double dx, double dy) {
        view.mouseDragged(0, dx, dy);
    }

    public void released(double x, double y) {
        view.mouseReleased(x, y, 0);
    }

    public void wheel(double x, double y, double up) {
        view.mouseScrolled(x, y, up);
    }

    public void pressed(Page.Press key) {
        view.pressed(key);
    }

    public void typed(String text) {
        view.typed(text);
    }

    /** False when it has nothing more to leave: then it is closed itself. */
    public boolean escaped() {
        return view.escaped();
    }
}
