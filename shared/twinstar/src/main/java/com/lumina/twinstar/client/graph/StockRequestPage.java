package com.lumina.twinstar.client.graph;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Field;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.Window;
import com.lumina.corelib.util.AmountParser;
import com.lumina.corelib.util.BigAmountFormat;
import com.lumina.twinstar.network.RequestDesk;
import com.lumina.twinstar.network.Restock;
import com.lumina.twinstar.network.StockRequests;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * What the network is to have in stock. On the left every request with its stock against its target, what goes on for it and a switch; on the right
 * the chosen one, to be changed. Amounts are in items and buckets. What goes on is told by the shape of its sign, not only by its colour.
 */
public final class StockRequestPage implements Page {
    private static final int HEAD = 26, ROW = 30, GREY = 0xFF8D94A3, ASK_TICKS = 20;
    private static final long FIRST_TARGET = 64;

    /** How a request is shown. */
    private enum Look {
        OFF("off", GREY, ".##.##.", ".##.##.", ".##.##.", ".##.##.", ".##.##.", ".##.##.", ".##.##."),
        ENOUGH("idle", GraphPaint.ACCENT, ".......", "......#", ".....#.", "#...#..", "##.#...", ".##....", "..#...."),
        WORKING("working", 0xFFC3A0FF, ".......", "#...#..", ".#...#.", "..#...#", ".#...#.", "#...#..", "......."),
        WAITING("waiting", GraphPaint.ORANGE, "#######", ".#####.", "..###..", "...#...", "..#.#..", ".#...#.", "#######"),
        /** too little of it, and not looked at yet */
        PENDING("pending", GraphPaint.ORANGE, "#######", ".#...#.", "..#.#..", "...#...", "..#.#..", ".#...#.", "#######");

        final String id;
        final int color;
        final String[] sign;

        Look(String id, int color, String... sign) {
            this.id = id;
            this.color = color;
            this.sign = sign;
        }

        void draw(Brush g, int x, int y) {
            for (int r = 0; r < sign.length; r++)
                for (int c = 0; c < sign[r].length(); c++)
                    if (sign[r].charAt(c) == '#')
                        GraphPaint.box(g, x + c, y + r, x + c + 1, y + r + 1, color);
        }
    }

    private record Line(Key what, long target, long batch, boolean on, Restock.State state, long stock) {
        Look look() {
            return !on ? Look.OFF : state == Restock.State.WORKING ? Look.WORKING : state == Restock.State.WAITING ? Look.WAITING
                    : stock >= target ? Look.ENOUGH : Look.PENDING;
        }
    }

    /** What a press does, where; made again with each frame. */
    private record Press(int x, int y, int w, int h, Runnable does) {
    }

    private Window window;
    private int width, height;
    /** null until the desk has said something */
    private @Nullable Boolean hub;
    private List<Line> lines = List.of();
    private final List<Key> products = new ArrayList<>();
    private @Nullable Key chosen, filled;
    private Field target, batch;
    private int targetX, batchX;
    private @Nullable Field typedInto;
    private @Nullable GraphPopup popup;
    private final List<Press> presses = new ArrayList<>();
    private int scroll, ticks;

    private String of(String key, Object... with) {
        return window.words(Text.of("gui.twinstar.requests." + key, with));
    }

    @Override
    public void opened(Window window) {
        this.window = window;
        width = window.width();
        height = window.height();
        GraphText.window(window);
        target = GraphPopup.field(24, "", t -> true, "");
        batch = GraphPopup.field(24, "", t -> true, "");
    }

    private void focus(@Nullable Field field) {
        if (typedInto != null)
            typedInto.focus(false);
        typedInto = field;
        if (field != null)
            field.focus(true);
        window.typing(field != null);
    }

    // ── with the server ──

    private void ask(String asked, @Nullable Key what, long target, long batch, boolean on) {
        Data out = new Data().putString(RequestDesk.ASKED, asked);
        if (what != null)
            out.put(RequestDesk.WHAT, window.write(what)).putLong(RequestDesk.TARGET, target).putLong(RequestDesk.BATCH, batch).putBoolean(RequestDesk.ON, on);
        window.tell(out);
    }

    @Override
    public void told(Data said) {
        hub = said.getBoolean(RequestDesk.HUB);
        List<Line> now = new ArrayList<>();
        for (Data each : said.getList(RequestDesk.ALL)) {
            Key what = window.read(each.getData(RequestDesk.WHAT));
            if (what != null)
                now.add(new Line(what, each.getLong(RequestDesk.TARGET), each.getLong(RequestDesk.BATCH), each.getBoolean(RequestDesk.ON),
                        Restock.State.values()[Math.floorMod(each.getInt(RequestDesk.STATE), Restock.State.values().length)], each.getLong(RequestDesk.STOCK)));
        }
        lines = now;
        for (Data each : said.getList(RequestDesk.PRODUCTS)) {
            Key what = window.read(each);
            if (what != null)
                products.add(what);
        }
    }

    @Override
    public void tick() {
        if (++ticks % ASK_TICKS == 0)
            ask(RequestDesk.LOOK, null, 0, 0, false);
    }

    private @Nullable Line line(@Nullable Key what) {
        for (Line l : lines)
            if (l.what.equals(what))
                return l;
        return null;
    }

    // ── amounts ──

    private static int unit(Key what) {
        return Math.max(1, what.amountPerUnit());
    }

    /** -1 for what is no amount. */
    private static long read(Field field, Key what) {
        return AmountParser.parseUnits(field.text(), unit(what), 0, Long.MAX_VALUE).orElse(-1);
    }

    private static String write(long amount, Key what) {
        return AmountParser.displayText(BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(unit(what)), 9, java.math.RoundingMode.HALF_UP));
    }

    private static String brief(long amount, Key what) {
        return BigAmountFormat.shortForm(BigInteger.valueOf(amount), unit(what), what.unit());
    }

    private void apply() {
        Line l = line(chosen);
        if (l == null)
            return;
        long t = read(target, l.what), b = read(batch, l.what);
        if (t >= 0 && b >= 0 && (t != l.target || b != l.batch))
            ask(RequestDesk.SET, l.what, t, b, l.on);
    }

    private void toggle(Line l) {
        ask(RequestDesk.SET, l.what, l.target, l.batch, !l.on);
    }

    private void choose(@Nullable Key what) {
        chosen = what;
        focus(null);
    }

    private void add() {
        focus(null);
        GraphPopup.Keys keys = new GraphPopup.Keys(products, false, what -> {
            if (line(what) == null)
                ask(RequestDesk.SET, what, FIRST_TARGET * unit(what), 0, true);
            chosen = what;
        });
        keys.place(8, HEAD + 4, width, height);
        popup = keys;
        focus(keys.box);
    }

    // ── drawing ──

    private int split() {
        return width - Math.max(150, Math.min(230, width * 2 / 5));
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return GraphPopup.in(mx, my, x, y, w, h);
    }

    private void button(Brush g, String text, int x, int y, int w, boolean main, boolean can, int mx, int my, Runnable does) {
        boolean hot = can && popup == null && in(mx, my, x, y, w, 16);
        GraphPaint.round(g, x, y, w, 16, 3, !can ? GraphPaint.FIELD : main ? hot ? 0xFF8BBAFF : GraphPaint.ACCENT : hot ? GraphPaint.CARD_HOT : GraphPaint.CARD);
        text = window.cut(text, w - 4);
        g.text(text, x + (w - window.width(text)) / 2, y + 4, !can ? GraphPaint.DIM : main ? GraphPaint.ON_ACCENT : GraphPaint.TEXT);
        if (can)
            presses.add(new Press(x, y, w, 16, does));
    }

    private int centred(Brush g, String text, int x, int y, int w, int color) {
        for (String row : rows(text, w - 16)) {
            g.text(row, x + (w - window.width(row)) / 2, y, color);
            y += 11;
        }
        return y;
    }

    /** Chinese breaks anywhere, other languages between words. */
    private List<String> rows(String text, int w) {
        List<String> out = new ArrayList<>();
        while (window.width(text) > w) {
            int end = 1;
            while (end < text.length() && window.width(text.substring(0, end + 1)) <= w)
                end++;
            int space = text.lastIndexOf(' ', end);
            if (space > 0 && end < text.length() && text.charAt(end) < 0x2E80)
                end = space;
            out.add(text.substring(0, end).trim());
            text = text.substring(end).trim();
        }
        out.add(text);
        return out;
    }

    @Override
    public void draw(Brush g, int mouseX, int mouseY) {
        width = window.width();
        height = window.height();
        presses.clear();
        g.fill(0, 0, width, height, GraphPaint.BACK);
        int sx = split();
        if (hub == null) {
            centred(g, of("loading"), 0, height / 2 - 5, width, GraphPaint.DIM);
        } else if (!hub) {
            int y = centred(g, of("no_hub.title"), 0, height / 2 - 16, width, GraphPaint.TEXT);
            centred(g, of("no_hub"), width / 6, y + 4, width * 2 / 3, GraphPaint.DIM);
        } else {
            list(g, sx, mouseX, mouseY);
            editor(g, sx, mouseX, mouseY);
        }
        g.fill(0, 0, width, HEAD, GraphPaint.PANEL);
        g.fill(0, HEAD - 1, width, 1, GraphPaint.LINE);
        String back = "< " + of("back");
        int bw = window.width(back) + 12;
        button(g, back, 6, 5, bw, false, true, mouseX, mouseY, () -> ask(RequestDesk.BACK, null, 0, 0, false));
        g.text(of("title"), 14 + bw, 9, GraphPaint.TEXT);
        if (Boolean.TRUE.equals(hub)) {
            boolean room = lines.size() < StockRequests.MOST;
            String add = of(room ? "add" : "limit"), quota = lines.size() + " / " + StockRequests.MOST;
            int aw = window.width(add) + 14;
            button(g, add, width - 6 - aw, 5, aw, true, room, mouseX, mouseY, this::add);
            g.text(quota, width - 14 - aw - window.width(quota), 9, GraphPaint.DIM);
        }
        if (popup != null) {
            g.raise();
            GraphPaint.framed(g, popup.x, popup.y, popup.w, popup.h, 4, GraphPaint.PANEL, GraphPaint.LINE);
            popup.draw(g, mouseX, mouseY);
            String hint = popup.hint(mouseX, mouseY);
            if (hint != null)
                g.tip(List.of(hint), mouseX, mouseY);
        }
    }

    private void list(Brush g, int sx, int mx, int my) {
        if (lines.isEmpty()) {
            int y = centred(g, of("empty.title"), 0, HEAD + 30, sx, GraphPaint.TEXT);
            centred(g, of("empty"), 0, y + 4, sx, GraphPaint.DIM);
            return;
        }
        int seen = height - HEAD, all = lines.size() * ROW + 8;
        scroll = Math.max(0, Math.min(scroll, all - seen));
        g.clip(0, HEAD, sx, height);
        String on = of("on"), off = of("off");
        int tw = Math.max(window.width(on), window.width(off)) + 12;
        for (int i = 0; i < lines.size(); i++) {
            int y = HEAD + 4 + i * ROW - scroll;
            if (y + ROW < HEAD || y > height)
                continue;
            Line l = lines.get(i);
            Look look = l.look();
            boolean is = l.what.equals(chosen), hot = popup == null && my >= HEAD && in(mx, my, 4, y, sx - 12, ROW - 3);
            GraphPaint.framed(g, 5, y, sx - 14, ROW - 4, 4, is ? GraphPaint.CARD_MIDDLE : hot ? GraphPaint.CARD_HOT : GraphPaint.CARD, is ? GraphPaint.ACCENT : GraphPaint.LINE);
            g.key(l.what, 10, y + 5, 16);
            int tx = sx - 14 - tw, ink = l.on ? GraphPaint.TEXT : GraphPaint.DIM;
            String amounts = brief(l.stock, l.what) + " / " + brief(l.target, l.what), state = of("tag." + look.id);
            int ax = tx - 6 - window.width(amounts), lx = tx - 6 - window.width(state);
            g.text(window.cut(l.what.displayName(), ax - 38), 32, y + 4, ink);
            g.text(amounts, ax, y + 4, ink);
            look.draw(g, lx - 10, y + 15);
            g.text(state, lx, y + 15, look.color);
            bar(g, 32, y + 17, lx - 16 - 32, l, look);
            boolean over = popup == null && in(mx, my, tx, y + 5, tw, 16);
            GraphPaint.framed(g, tx, y + 5, tw, 15, 3, over ? GraphPaint.CARD_HOT : GraphPaint.FIELD, l.on ? GraphPaint.ACCENT : GraphPaint.LINE);
            String word = l.on ? on : off;
            g.text(word, tx + (tw - window.width(word)) / 2, y + 9, ink);
            // the first that fits is what a press means, so the switch comes before its line; not what is under the head
            int top = Math.max(HEAD, y + 5), low = Math.max(HEAD, y);
            presses.add(new Press(tx, top, tw, y + 21 - top, () -> toggle(l)));
            presses.add(new Press(4, low, sx - 12, y + ROW - 3 - low, () -> choose(l.what)));
        }
        g.unclip();
        if (all > seen) {
            int size = Math.max(12, seen * seen / all), at = (seen - size) * scroll / (all - seen);
            g.fill(sx - 5, HEAD + at, 3, size, GraphPaint.LINE);
        }
    }

    /** How much of the target is there: read from its length. */
    private static void bar(Brush g, int x, int y, int w, Line l, Look look) {
        if (w < 10)
            return;
        g.fill(x, y, w, 4, GraphPaint.FIELD);
        double part = l.target <= 0 ? 1 : Math.min(1, (double) l.stock / l.target);
        g.fill(x, y, (int) Math.round(w * part), 4, look.color);
    }

    private void editor(Brush g, int sx, int mx, int my) {
        int x = sx + 8, w = width - sx - 16, y = HEAD + 8;
        g.fill(sx, HEAD, width - sx, height - HEAD, GraphPaint.PANEL);
        g.fill(sx, HEAD, 1, height - HEAD, GraphPaint.LINE);
        Line l = line(chosen);
        if (l == null) {
            y = centred(g, of("none_picked"), sx, y + 6, width - sx, GraphPaint.TEXT);
            y = centred(g, of("pick"), sx, y + 3, width - sx, GraphPaint.DIM) + 8;
            for (Look look : new Look[]{Look.ENOUGH, Look.WORKING, Look.WAITING, Look.OFF}) {
                look.draw(g, x + 6, y);
                g.text(of("tag." + look.id), x + 18, y, GraphPaint.DIM);
                y += 12;
            }
            return;
        }
        if (!l.what.equals(filled)) {
            filled = l.what;
            target.text(write(l.target, l.what));
            batch.text(write(l.batch, l.what));
        }
        Look look = l.look();
        g.key(l.what, x, y, 16);
        g.text(window.cut(l.what.displayName(), w - 22), x + 22, y + 4, GraphPaint.TEXT);
        y += 22;
        look.draw(g, x, y);
        g.text(window.cut(of("tag." + look.id) + "  " + brief(l.stock, l.what) + " / " + brief(l.target, l.what), w - 12), x + 12, y, look.color);
        y += 12;
        // a low window does without the explanation
        if (height - HEAD > 190)
            for (String row : rows(of("state." + look.id), w)) {
                g.text(row, x, y, GraphPaint.DIM);
                y += 11;
            }
        y += 4;
        targetX = x + 5;
        y = field(g, target, l.what, "target", null, x, y, w);
        batchX = x + 5;
        y = field(g, batch, l.what, "batch", "batch.hint", x, y, w);
        long t = read(target, l.what), b = read(batch, l.what);
        button(g, of("apply"), x, y, w, true, t >= 0 && b >= 0 && (t != l.target || b != l.batch), mx, my, this::apply);
        y += 20;
        int half = (w - 4) / 2;
        button(g, of(l.on ? "turn_off" : "turn_on"), x, y, half, false, true, mx, my, () -> toggle(l));
        button(g, of("remove"), x + half + 4, y, half, false, true, mx, my, () -> {
            ask(RequestDesk.REMOVE, l.what, 0, 0, false);
            choose(null);
        });
    }

    private int field(Brush g, Field field, Key what, String label, @Nullable String hint, int x, int y, int w) {
        g.text(of(label), x, y, GraphPaint.DIM);
        if (hint != null && window.width(of(label)) + window.width(of(hint)) + 8 <= w)
            g.text(of(hint), x + w - window.width(of(hint)), y, GraphPaint.DIM);
        String unit = of(what.kind() == Key.Kind.FLUID ? "unit.fluid" : "unit.item");
        int fw = w - window.width(unit) - 6;
        boolean wrong = read(field, what) < 0;
        GraphPaint.framed(g, x, y + 11, fw, 16, 3, GraphPaint.FIELD, wrong ? GraphPaint.ORANGE : field.isFocused() ? GraphPaint.ACCENT : GraphPaint.LINE);
        field.draw(g, x + 5, y + 15, fw - 10);
        g.text(unit, x + fw + 5, y + 15, GraphPaint.DIM);
        presses.add(new Press(x, y + 11, fw, 16, () -> focus(field)));
        return y + 33;
    }

    // ── the mouse and the keys ──

    @Override
    public void pressed(double x, double y, int button) {
        if (popup != null) {
            GraphPopup open = popup;
            if (!open.has(x, y))
                open.closed = true;
            else if (open.box != null && in(x, y, open.x, open.y, open.w, 22))
                open.box.pressedAt(x - open.boxX);
            else
                open.click(x, y);
            closePopup();
            return;
        }
        for (Press p : presses)
            if (in(x, y, p.x, p.y, p.w, p.h)) {
                if (typedInto != null)
                    focus(null);
                p.does.run();
                if (typedInto != null && typedInto == target)
                    target.pressedAt(x - targetX);
                else if (typedInto != null && typedInto == batch)
                    batch.pressedAt(x - batchX);
                return;
            }
        focus(null);
    }

    private void closePopup() {
        if (popup != null && popup.closed) {
            popup = null;
            focus(null);
        }
    }

    @Override
    public void wheel(double x, double y, double up) {
        if (popup != null)
            popup.scroll(up);
        else if (x < split())
            scroll -= (int) Math.signum(up) * ROW;
    }

    @Override
    public void typed(String text) {
        if (typedInto != null)
            typedInto.typed(text);
    }

    @Override
    public void pressed(Page.Press key) {
        if (key == Page.Press.ENTER) {
            if (popup != null) {
                popup.accept();
                closePopup();
            } else if (typedInto != null) {
                apply();
            }
        } else if (typedInto != null) {
            typedInto.pressed(key);
        }
    }

    @Override
    public boolean escaped() {
        if (popup == null)
            return false;
        popup.closed = true;
        closePopup();
        return true;
    }
}
