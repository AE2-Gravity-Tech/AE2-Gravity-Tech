package com.lumina.twinstar.client.order;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.Window;
import com.lumina.twinstar.network.OrderDesk;
import com.lumina.twinstar.order.PlanView;

import org.jetbrains.annotations.Nullable;

/** An order from the amount to its start: how many, what it takes and whether it is there, and the same as a graph. {@link OrderDesk} is its other side. */
public final class OrderPage implements Page {
    private static final int SHADE = 0xB0101010;

    private Kit kit;
    private OrderPanel order;
    private PlanPanel plan;
    private @Nullable PlanGraphView graph;
    private boolean planned;

    @Override
    public void opened(Window window) {
        kit = new Kit(window);
        order = new OrderPanel(kit, this);
        plan = new PlanPanel(kit, this);
    }

    Data asked(String what) {
        return new Data().putString(OrderDesk.ASKED, what);
    }

    void ask(String what) {
        kit.window.tell(asked(what));
    }

    void plan(Data said) {
        plan.pressed();
        kit.window.tell(said);
    }

    /** From the plan to the amount again. */
    void edit() {
        planned = false;
        graph = null;
        ask(OrderDesk.EDIT);
    }

    void graph() {
        graph = new PlanGraphView(kit, plan, () -> graph = null);
    }

    /** Bold, as drawn twice. */
    void title(Brush g, String text, int x, int y) {
        g.text("\u00a7l" + text, x, y, Kit.TITLE);
    }

    @Override
    public void told(Data said) {
        switch (said.getString(OrderDesk.ASKED)) {
            case OrderDesk.PLAN -> {
                planned = true;
                order.focus(false);
                plan.planning();
            }
            case OrderDesk.VIEW -> plan.view(PlanView.read(said.getData(OrderDesk.VIEW), kit.window::read));
            case OrderDesk.ERROR -> {
                if (planned)
                    plan.error(said.getString(OrderDesk.ERROR));
                else
                    order.told(said);
            }
            default -> order.told(said);
        }
    }

    @Override
    public void tick() {
        if (!planned)
            order.tick();
        else if (plan.isPlanning())
            ask(OrderDesk.POLL);
        if (graph != null)
            graph.tick();
    }

    @Override
    public void draw(Brush g, int mouseX, int mouseY) {
        if (graph != null) {
            graph.resize(kit.window.width(), kit.window.height());
            graph.render(g, mouseX, mouseY);
            return;
        }
        g.fill(0, 0, kit.window.width(), kit.window.height(), SHADE);
        if (planned)
            plan.draw(g, mouseX, mouseY);
        else
            order.draw(g, mouseX, mouseY);
    }

    @Override
    public void pressed(double x, double y, int button) {
        if (graph != null)
            graph.mouseClicked(x, y, button);
        else if (planned)
            plan.pressed(x, y, button);
        else
            order.pressed(x, y, button);
    }

    @Override
    public void dragged(double x, double y, double dx, double dy) {
        if (graph != null)
            graph.mouseDragged(0, dx, dy);
        else if (planned)
            plan.dragged(y);
    }

    @Override
    public void released(double x, double y) {
        if (graph != null)
            graph.mouseReleased(x, y, 0);
        else
            plan.released();
    }

    @Override
    public void wheel(double x, double y, double up) {
        if (graph != null)
            graph.mouseScrolled(x, y, up);
        else if (planned)
            plan.wheel(x, y, up);
    }

    @Override
    public void pressed(Press key) {
        if (graph != null)
            return;
        if (planned)
            plan.pressed(key);
        else
            order.pressed(key);
    }

    @Override
    public void typed(String text) {
        if (graph != null)
            return;
        if (planned)
            plan.typed(text);
        else
            order.typed(text);
    }

    @Override
    public boolean escaped() {
        if (graph != null)
            graph = null;
        else
            ask(OrderDesk.BACK);
        return true;
    }
}
