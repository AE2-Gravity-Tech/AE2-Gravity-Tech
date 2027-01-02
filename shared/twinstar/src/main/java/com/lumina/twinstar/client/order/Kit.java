package com.lumina.twinstar.client.order;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Window;
import com.lumina.corelib.util.AmountParser;
import com.lumina.corelib.util.BigAmountFormat;
import com.lumina.twinstar.order.PlanView;

import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** What the order's screens are drawn and worded with: the black panel, the violet accents, a button, a switch, a scrolling place. */
final class Kit {
    static final int TEXT = 0xFFDEDEEA, DIM = 0xFF8C8CA2, TITLE = 0xFFD6CCFF, GOOD = 0xFF78E296, BAD = 0xFFFF7474, BUSY = 0xFFF0B060, CRAFT = 0xFF96ACFF, AVOID = 0xFFF0B060,
            KEEP = 0xFF5AB4FF, LOOP = 0xFFC890FF, EDGE = 0xFF4E4474, HOVER_EDGE = 0xFFA082F0, FIELD = 0xFF040408;
    static final String INSET = "twinstar:textures/gui/inset.png", INSET_MISSING = "twinstar:textures/gui/inset_missing.png", INSET_TRACK = "twinstar:textures/gui/inset_track.png",
            ORDER_PANEL = "twinstar:textures/gui/order_ui.png", PLAN_PANEL = "twinstar:textures/gui/plan_ui_large.png";
    private static final String STAR = "twinstar:textures/gui/twin_star.png";
    private static final int TILE = 16, STAR_SIZE = 32, STAR_FRAMES = 48, STAR_MILLIS = 80;
    private static final double SMALL = 7 / 9.0;

    final Window window;

    Kit(Window window) {
        this.window = window;
    }

    // ── words ──

    String say(String key, Object... with) {
        return window.words(Text.of("gui.twinstar." + key, with));
    }

    /** In a tooltip, which takes the game's own sixteen colours: the nearest. */
    static String tint(int color, String text) {
        char code = switch (color) {
            case GOOD -> 'a';
            case BAD -> 'c';
            case CRAFT -> '9';
            case KEEP, 0xFF56B4E9 -> 'b';
            case LOOP, 0xFFB48CFF -> 'd';
            case DIM -> '7';
            default -> '6';
        };
        return "\u00a7" + code + text;
    }

    int width(String text) {
        return window.width(text);
    }

    int smallWidth(String text) {
        return (int) Math.ceil(window.width(text) * SMALL);
    }

    void small(Brush g, String text, double x, double y, int color, int most) {
        if (most <= 0)
            return;
        g.to(x, y, SMALL);
        int end = text.length();
        while (end > 0 && smallWidth(text.substring(0, end)) > most)
            end--;
        g.text(text.substring(0, end), 0, 0, color);
        g.back();
    }

    /** One after another, each in its colour. */
    record Bit(String text, int color) {
    }

    void small(Brush g, List<Bit> bits, double x, double y, int most) {
        int all = 0;
        for (Bit bit : bits)
            all += window.width(bit.text);
        if (most > 0 && Math.ceil(all * SMALL) > most) {
            // smaller rather than cut off: 1.24K without its K is another amount
            g.to(x, y, (double) most / all);
            int at = 0;
            for (Bit bit : bits) {
                g.text(bit.text, at, 0, bit.color);
                at += window.width(bit.text);
            }
            g.back();
            return;
        }
        for (Bit bit : bits) {
            small(g, bit.text, x, y, bit.color, most);
            int wide = (int) Math.round(window.width(bit.text) * SMALL);
            x += wide;
            most -= wide;
        }
    }

    // ── amounts: digits when they fit a long, else in unit form already ──

    private static @Nullable BigInteger digits(String s) {
        return s.isEmpty() || s.length() > 19 || !s.chars().allMatch(Character::isDigit) ? null : new BigInteger(s);
    }

    static String brief(String s, @Nullable Key key) {
        BigInteger v = digits(s);
        return v == null ? s : key != null && key.amountPerUnit() > 1 ? BigAmountFormat.shortForm(v, key.amountPerUnit(), unit(key)) : BigAmountFormat.unitForm(v);
    }

    static String full(String s, @Nullable Key key) {
        BigInteger v = digits(s);
        return v == null ? s : key != null && key.amountPerUnit() > 1 ? BigAmountFormat.fullForm(v, key.amountPerUnit(), unit(key)) : NumberFormat.getInstance().format(v);
    }

    private static String unit(Key key) {
        return key.unit() == null ? "" : key.unit();
    }

    static String limit(String s) {
        return s.isEmpty() ? "∞" : brief(s, null);
    }

    /** In base units, as a field shows it. */
    static String field(BigInteger base, int perUnit) {
        try {
            return AmountParser.displayText(new BigDecimal(base).divide(BigDecimal.valueOf(Math.max(1, perUnit))));
        } catch (ArithmeticException endless) {
            return "1";
        }
    }

    String error(String code) {
        String key = "plan.error." + code.toLowerCase(Locale.ROOT);
        return window.hasWords("gui.twinstar." + key) ? say(key) : code;
    }

    List<String> rowTip(PlanView.Row row) {
        List<String> lines = new ArrayList<>();
        lines.add(row.key().displayName());
        lines.add(say("plan.uses", full(row.amount(), row.key())));
        if (!row.runs().isEmpty())
            lines.add(tint(CRAFT, say("plan.runs", full(row.runs(), null))));
        if (!row.stock().isEmpty())
            lines.add(tint(DIM, say("plan.stock", full(row.stock(), row.key()))));
        if (row.infinite())
            lines.add(tint(GOOD, say("plan.infinite")));
        if (!row.missing().isEmpty())
            lines.add(tint(BAD, say("plan.missing", full(row.missing(), row.key()))));
        if (row.missingMachine() != null)
            lines.add(tint(BAD, say("plan.missing_machine", row.missingMachine().displayName())));
        if (row.shared())
            lines.add(tint(DIM, say("plan.shared.tooltip")));
        return lines;
    }

    // ── shapes ──

    static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** From corner to corner. */
    static void span(Brush g, double left, double top, double right, double bottom, int color) {
        g.fill(left, top, right - left, bottom - top, color);
    }

    static void box(Brush g, double x, double y, double w, double h, int fill, int edge) {
        g.fill(x, y, w, h, edge);
        g.fill(x + 1, y + 1, w - 2, h - 2, fill);
    }

    /** A 16 x 16 picture stretched to a box, its corners of {@code s} pixels as they are. */
    static void tile(Brush g, String picture, int x, int y, int w, int h, int s) {
        int[] from = {0, s, TILE - s}, size = {s, TILE - 2 * s, s}, left = {x, x + s, x + w - s}, top = {y, y + s, y + h - s}, wide = {s, w - 2 * s, s}, high = {s, h - 2 * s, s};
        for (int c = 0; c < 3; c++)
            for (int r = 0; r < 3; r++)
                g.picture(picture, left[c], top[r], wide[c], high[r], from[c], from[r], size[c], size[r], TILE, TILE);
    }

    /** A black and a white hole on one orbit. */
    static void star(Brush g, int x, int y) {
        int frame = (int) (System.currentTimeMillis() / STAR_MILLIS % STAR_FRAMES);
        g.picture(STAR, x, y, STAR_SIZE, STAR_SIZE, 0, frame * STAR_SIZE, STAR_SIZE, STAR_SIZE, STAR_SIZE, STAR_SIZE * STAR_FRAMES);
    }

    /** What can be pressed; drawn anew each frame. */
    static final class Button {
        final int x, y, w, h;
        final boolean active;
        final Runnable does;
        /** beside the mouse while it is on it */
        List<String> tip = Collections.emptyList();

        Button(int x, int y, int w, int h, boolean active, Runnable does) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.active = active;
            this.does = does;
        }

        boolean has(double mx, double my) {
            return in(mx, my, x, y, w, h);
        }
    }

    Button button(Brush g, String caption, int x, int y, int w, int h, boolean active, int mx, int my, Runnable does) {
        boolean hot = active && in(mx, my, x, y, w, h);
        box(g, x, y, w, h, !active ? 0xFF101016 : hot ? 0xFF2C2642 : 0xFF1E1C2C, !active ? 0xFF282634 : hot ? HOVER_EDGE : EDGE);
        g.text(caption, x + (w - window.width(caption)) / 2, y + (h - 8) / 2, active ? TEXT : 0xFF64647A);
        return new Button(x, y, w, h, active, does);
    }

    Button icon(Brush g, String[] icon, int x, int y, int inX, int inY, int mx, int my, Runnable does) {
        Button made = button(g, "", x, y, 16, 16, true, mx, my, does);
        Icons.draw(g, icon, x + inX, y + inY, TEXT);
        return made;
    }

    /** A track whose knob slides right, filled, when on; the words beside it are pressed too. */
    Button toggle(Brush g, String label, int x, int y, boolean on, int mx, int my, Runnable does) {
        int w = 26 + window.width(label);
        boolean hot = in(mx, my, x, y, w, 12);
        box(g, x, y, 22, 12, on ? 0xFF5C3CA0 : 0xFF100E18, hot ? HOVER_EDGE : on ? 0xFF6E5AAA : EDGE);
        g.fill(on ? x + 12 : x + 2, y + 2, 8, 8, on ? 0xFFECE6FF : 0xFF5A5478);
        g.text(label, x + 26, y + 2, TEXT);
        return new Button(x, y, w, 12, true, does);
    }

    /** How far a place is scrolled, and its bar: it shows where, and can be dragged. */
    static final class Scroller {
        int offset;
        private int x, y, w = 5, h, content, view, grab = -1;
        private boolean drawn;

        void clamp(int content, int view) {
            offset = Math.max(0, Math.min(offset, Math.max(0, content - view)));
        }

        boolean wheel(double up, int content, int view, int step) {
            if (content <= view)
                return false;
            offset -= (int) Math.signum(up) * step;
            clamp(content, view);
            return true;
        }

        void reset() {
            offset = 0;
        }

        void draw(Brush g, int x, int y, int w, int h, int content, int view) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.content = content;
            this.view = view;
            drawn = true;
            g.fill(x, y, w, h, 0xFF040406);
            if (content <= view)
                return;
            int thumb = thumb(), top = y + (h - thumb) * offset / Math.max(1, content - view);
            g.fill(x, top, w, thumb, 0xFF7864B4);
            if (w >= 5)
                g.fill(x + 1, top + 1, w - 2, thumb - 2, 0xFF463E68);
        }

        private int thumb() {
            return Math.max(8, h * view / Math.max(1, content));
        }

        /** On the thumb it takes hold of it, on the track the thumb jumps there. */
        boolean press(double mx, double my) {
            if (!drawn || content <= view || mx < x - 3 || mx >= x + w + 3 || my < y || my >= y + h)
                return false;
            int thumb = thumb(), top = y + (h - thumb) * offset / Math.max(1, content - view);
            grab = my >= top && my < top + thumb ? (int) my - top : thumb / 2;
            drag(my);
            return true;
        }

        boolean drag(double my) {
            if (grab < 0)
                return false;
            double at = Math.max(0, Math.min(1, (my - grab - y) / Math.max(1, h - thumb())));
            offset = (int) Math.round(at * (content - view));
            clamp(content, view);
            return true;
        }

        void release() {
            grab = -1;
        }
    }
}
