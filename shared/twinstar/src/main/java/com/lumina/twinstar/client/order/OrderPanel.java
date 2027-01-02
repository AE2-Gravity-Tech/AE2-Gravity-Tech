package com.lumina.twinstar.client.order;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Field;
import com.lumina.bridge.screen.Page;
import com.lumina.twinstar.network.OrderDesk;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** How many: what the network has of the thing, the amount with AE2's buttons, and how it is to be made. The server judges the amount. */
final class OrderPanel {
    private static final int WIDE = 178, HIGH = 240, CHECK_TICKS = 4, INFO_TICKS = 10;
    private static final long[] TENS = {1, 10, 100, 1000}, STACKS = {1, 16, 32, 64};
    private static final int[] STEP_WIDE = {22, 28, 32, 38};
    private static final String[] OPTIONS = {"craftMissing", "bestEffort", "autoStart"};
    /** They stay as the player left them, until the game ends. */
    private static final boolean[] CHOSEN = new boolean[OPTIONS.length];

    private final Kit kit;
    private final OrderPage page;
    private final Field field;
    private final List<Kit.Button> buttons = new ArrayList<>();

    private @Nullable Key what;
    private String stock = "0", full = "0", seen = "", sent = "", judged = "";
    private boolean endless, current = true, hasOriginal;
    private int routes, verdict, idle, ticks;
    private String note = "";

    OrderPanel(Kit kit, OrderPage page) {
        this.kit = kit;
        this.page = page;
        field = new Field(kit.window, 200, "", t -> true);
    }

    void told(Data in) {
        switch (in.getString(OrderDesk.ASKED)) {
            case OrderDesk.INFO -> {
                what = kit.window.read(in.getData(OrderDesk.WHAT));
                stock = in.getString(OrderDesk.STOCK);
                full = in.getString(OrderDesk.FULL);
                endless = in.getBoolean(OrderDesk.ENDLESS);
                routes = in.getInt(OrderDesk.ROUTES);
                current = in.getBoolean(OrderDesk.CURRENT);
                hasOriginal = in.getBoolean(OrderDesk.HAS_ORIGINAL);
                if (in.contains(OrderDesk.TEXT))
                    amount(in.getString(OrderDesk.TEXT));
            }
            case OrderDesk.CHECK -> {
                judged = in.getString(OrderDesk.TEXT);
                verdict = in.getInt(OrderDesk.VERDICT);
            }
            case OrderDesk.STEP -> amount(in.getString(OrderDesk.TEXT));
            case OrderDesk.ERROR -> note = in.getString(OrderDesk.ERROR);
            default -> {
            }
        }
    }

    private void amount(String text) {
        field.text(text);
        focus(true);
    }

    void focus(boolean on) {
        field.focus(on);
        kit.window.typing(on);
    }

    void tick() {
        if (++ticks % INFO_TICKS == 0)
            page.ask(OrderDesk.INFO);
        String text = field.text();
        if (!text.equals(seen)) {
            seen = text;
            idle = 0;
            note = "";
        } else if (!text.equals(sent) && ++idle >= CHECK_TICKS)
            check();
    }

    private void check() {
        sent = field.text();
        kit.window.tell(page.asked(OrderDesk.CHECK).putString(OrderDesk.TEXT, sent));
    }

    private boolean isValid() {
        return verdict != OrderDesk.NO_AMOUNT && judged.equals(field.text());
    }

    private void plan() {
        if (isValid())
            page.plan(page.asked(OrderDesk.PLAN).putString(OrderDesk.TEXT, field.text()).putBoolean(OrderDesk.MISSING, CHOSEN[0]).putBoolean(OrderDesk.MOST, CHOSEN[1]).putBoolean(OrderDesk.AUTO, CHOSEN[2]));
        else
            check();
    }

    private void step(long by) {
        kit.window.tell(page.asked(OrderDesk.STEP).putString(OrderDesk.TEXT, field.text()).putLong(OrderDesk.BY, by));
    }

    void draw(Brush g, int mouseX, int mouseY) {
        int left = (kit.window.width() - WIDE) / 2, top = (kit.window.height() - HIGH) / 2, mx = mouseX - left, my = mouseY - top;
        List<String> tip = Collections.emptyList();
        buttons.clear();
        g.to(left, top, 1);
        g.picture(Kit.ORDER_PANEL, 0, 0, WIDE, HIGH, 0, 0, WIDE, HIGH, WIDE, HIGH);
        Kit.star(g, 3, 1);
        page.title(g, kit.say("order.title"), 38, 13);
        buttons.add(kit.icon(g, Icons.LENS, 136, 9, 4, 4, mx, my, () -> page.ask(OrderDesk.THEORY)));
        buttons.add(kit.icon(g, Icons.BACK, 155, 9, 3, 4, mx, my, () -> page.ask(OrderDesk.BACK)));
        if (Kit.in(mx, my, 136, 9, 16, 16))
            tip = List.of(kit.say("theory.open"), Kit.tint(Kit.DIM, kit.say("theory.open.order")));

        Kit.tile(g, Kit.INSET, 7, 33, 164, 45, 5);
        Kit.tile(g, Kit.INSET_TRACK, 10, 36, 18, 18, 2);
        if (what != null) {
            g.key(what, 11, 37, 16);
            g.text(kit.window.cut(what.displayName(), 134), 32, 36, Kit.TEXT);
            g.text(endless ? kit.say("order.infinite") : kit.window.cut(kit.say("order.stock", stock), 134), 32, 45, endless ? Kit.GOOD : Kit.TEXT);
            g.text(routes > 0 ? kit.say("order.routes", routes) : kit.say("order.no_routes"), 32, 54, routes > 0 ? Kit.TEXT : Kit.DIM);
            boolean huge = verdict == OrderDesk.HUGE && judged.equals(field.text());
            String state = !note.isEmpty() ? kit.error(note) : kit.say(huge ? "order.huge" : current ? "order.up_to_date" : "order.updating");
            g.text(kit.window.cut(state, 134), 32, 63, note.isEmpty() && !huge && current ? Kit.GOOD : Kit.BUSY);
            if (Kit.in(mx, my, 32, 45, 134, 9) && !endless)
                tip = List.of(full);
            else if (Kit.in(mx, my, 32, 63, 134, 9))
                tip = List.of(huge || !note.isEmpty() ? state : kit.say(current ? "order.up_to_date.tooltip" : "order.updating.tooltip"));
            else if (Kit.in(mx, my, 10, 36, 18, 18))
                tip = List.of(what.displayName());
        }

        g.text(kit.say("order.amount"), 7, 82, Kit.TEXT);
        steps(g, 93, 1, mx, my);
        Kit.box(g, 20, 116, 138, 16, Kit.FIELD, field.isFocused() ? Kit.HOVER_EDGE : verdict == OrderDesk.NO_AMOUNT && judged.equals(field.text()) ? Kit.BAD : Kit.EDGE);
        field.draw(g, 24, 120, 130);
        buttons.add(new Kit.Button(20, 116, 138, 16, true, () -> focus(true)));
        steps(g, 135, -1, mx, my);

        g.text(kit.say("order.options"), 7, 159, Kit.TEXT);
        for (int i = 0; i < OPTIONS.length; i++) {
            int option = i;
            Kit.Button made = kit.toggle(g, kit.say("order." + OPTIONS[i]), 10, 170 + i * 14, CHOSEN[i], mx, my, () -> CHOSEN[option] = !CHOSEN[option]);
            buttons.add(made);
            if (made.has(mx, my))
                tip = List.of(kit.say("order." + OPTIONS[i] + ".tooltip"));
        }
        if (hasOriginal) {
            Kit.Button made = kit.button(g, kit.say("order.original"), 7, 214, Math.max(70, kit.width(kit.say("order.original")) + 8), 20, true, mx, my, () -> page.ask(OrderDesk.ORIGINAL));
            buttons.add(made);
            if (made.has(mx, my))
                tip = List.of(kit.say("order.original.tooltip"));
        }
        int wide = Math.max(62, kit.width(kit.say("order.plan")) + 8);
        buttons.add(kit.button(g, kit.say("order.plan"), 171 - wide, 214, wide, 20, isValid(), mx, my, this::plan));
        g.back();
        if (!tip.isEmpty())
            g.tip(tip, mouseX, mouseY);
    }

    /** As AE2's: with Ctrl or Shift in parts of a stack. */
    private void steps(Brush g, int y, int sign, int mx, int my) {
        long[] by = kit.window.isShifted() ? STACKS : TENS;
        for (int i = 0, x = 20; i < by.length; x += STEP_WIDE[i++] + 6) {
            long step = sign * by[i];
            buttons.add(kit.button(g, (sign > 0 ? "+" : "") + step, x, y, STEP_WIDE[i], 20, true, mx, my, () -> step(step)));
        }
    }

    void pressed(double x, double y, int button) {
        double mx = x - (kit.window.width() - WIDE) / 2, my = y - (kit.window.height() - HIGH) / 2;
        if (button != 0)
            return;
        for (Kit.Button each : new ArrayList<>(buttons))
            if (each.active && each.has(mx, my)) {
                each.does.run();
                if (field.isFocused() && each.w == 138)
                    field.pressedAt(mx - 24);
                return;
            }
        focus(false);
    }

    void pressed(Page.Press key) {
        if (key == Page.Press.ENTER)
            plan();
        else if (field.isFocused())
            field.pressed(key);
    }

    void typed(String text) {
        if (field.isFocused())
            field.typed(text);
    }
}
