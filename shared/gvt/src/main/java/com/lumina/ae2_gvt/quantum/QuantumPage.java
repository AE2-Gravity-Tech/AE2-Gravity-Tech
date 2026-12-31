package com.lumina.ae2_gvt.quantum;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Field;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The role as three buttons, the frequency as a name to type, the frequencies in use to pick from, and what the link does, with a sign beside the words. */
final class QuantumPage implements Page {
    private static final int EDGE = 0xFF413F54, PLATE = 0xFFC9CAD6, SHINE = 0xFFF2F2F2, BUTTON = 0xFFADB0C4, HOT = 0xFFD5D8EC, DARK = 0xFF14141A, FAINT = 0xFF77788C, FIELD = 0xFF3C3E4E, BLUE = 0xFF2F86C8;
    private static final int WIDE = 196, HIGH = 196, EDGE_X = 8, INNER = WIDE - 2 * EDGE_X, ROLE_Y = 34, ROLE_HIGH = 20, FIELD_Y = 60, LIST_Y = 82, ROW = 18, ROWS = 4, STATE_Y = LIST_Y + ROWS * ROW + 8;
    private static final String SAYS = "gui.ae2_gvt.quantum.";
    private static final List<String> SENDS = List.of("XX........XX", "X.XX....XX.X", "X.X..XX..X.X", "X.X..XX..X.X", "X.X..XX..X.X", "X.XX.XX.XX.X", "XX..XXXX..XX", ".X..XXXX..X.", "....XXXX....", "...XX..XX...",
            "...XX..XX...", "...X....X..."), GETS = List.of("XX..........", "X.XX........", "X.X..XX.....", "X.X..XX.....", "X.X..XX.....", "X.XX.XX.....", "XX..XXXX....", ".X..XXXX....", "....XXXX....",
            "...XX..XX...", "...XX..XX...", "...X....X..."), NEITHER = List.of("............", ".....XX.....", ".....XX.....", ".....XX.....", ".....XX.....", ".....XX.....", "....XXXX....", "....XXXX....", "....XXXX....",
            "...XX..XX...", "...XX..XX...", "...X....X...");
    private static final List<String> FINE = List.of("........", ".......X", "......XX", "X....XX.", "XX..XX..", ".XXXX...", "..XX....", "........"), WRONG = List.of("...XX...", "...XX...", "...XX...", "...XX...",
            "...XX...", "........", "...XX...", "...XX..."), WAITS = List.of("........", "........", "........", "........", "........", "XX.XX.XX", "XX.XX.XX", "........"), NOTHING = List.of("XXXXXXXX", "X......X",
            "X......X", "X......X", "X......X", "X......X", "X......X", "XXXXXXXX");

    private Window window;
    private Field field;
    private Data said = new Data();
    private int left, top, first, ticks;

    @Override
    public void opened(Window window) {
        this.window = window;
        field = new Field(window, Quantum.MOST_LETTERS, window.words(Text.of(SAYS + "frequency_placeholder")), text -> true);
    }

    @Override
    public void told(Data said) {
        this.said = said;
        if (!field.isFocused())
            field.text(said.getString(QuantumDesk.FREQUENCY));
        first = Math.max(0, Math.min(first, known().size() - ROWS));
    }

    @Override
    public void tick() {
        if (++ticks % 20 == 0)
            window.tell(new Data().putBoolean(QuantumDesk.ASK, true));
    }

    private List<Data> known() {
        List<Data> out = new ArrayList<>();
        said.getList(QuantumDesk.KNOWN).forEach(out::add);
        return out;
    }

    private static boolean in(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private static void box(Brush g, int x, int y, int width, int height, int inside) {
        g.fill(x, y, width, height, EDGE);
        g.fill(x + 1, y + 1, width - 2, height - 2, inside);
    }

    private static void sign(Brush g, List<String> rows, int x, int y, int argb) {
        for (int r = 0; r < rows.size(); r++)
            for (int c = 0; c < rows.get(r).length(); c++)
                if (rows.get(r).charAt(c) == 'X')
                    g.fill(x + c, y + r, 1, 1, argb);
    }

    private String words(String key, Object... with) {
        return window.words(Text.of(SAYS + key, with));
    }

    private static int roleX(int i) {
        return EDGE_X + i * (INNER / 3);
    }

    private void frequency(String name) {
        field.text(name);
        window.tell(new Data().putString(QuantumDesk.FREQUENCY, name));
    }

    private void focus(boolean on) {
        field.focus(on);
        window.typing(on);
    }

    @Override
    public void draw(Brush g, int mouseX, int mouseY) {
        left = (window.width() - WIDE) / 2;
        top = (window.height() - HIGH) / 2;
        double mx = mouseX - left, my = mouseY - top;
        List<String> tip = new ArrayList<>();
        g.fill(0, 0, window.width(), window.height(), 0xC0101010);
        g.to(left, top, 1);
        box(g, 0, 0, WIDE, HIGH, SHINE);
        g.fill(2, 2, WIDE - 3, HIGH - 3, PLATE);
        g.text(window.words(Text.of("block.ae2_gvt.quantum_controller")), EDGE_X, 8, EDGE);
        long free = said.getLong(QuantumDesk.LEFT);
        g.text(window.cut(free == QuantumDesk.OFFLINE ? words("offline") : words("channels_left", free == QuantumDesk.ENDLESS ? "∞" : String.valueOf(free)), INNER), EDGE_X, 20, FAINT);
        for (Quantum.Role role : Quantum.Role.values()) {
            int x = roleX(role.ordinal()), wide = INNER / 3 - 2;
            boolean now = said.getInt(QuantumDesk.ROLE) == role.ordinal(), over = in(mx, my, x, ROLE_Y, wide, ROLE_HIGH);
            if (now)
                g.fill(x - 1, ROLE_Y - 1, wide + 2, ROLE_HIGH + 2, DARK);
            box(g, x, ROLE_Y, wide, ROLE_HIGH, now ? SHINE : over ? HOT : BUTTON);
            sign(g, role == Quantum.Role.MASTER ? SENDS : role == Quantum.Role.SLAVE ? GETS : NEITHER, x + 3, ROLE_Y + 4, now ? BLUE : EDGE);
            String is = "role." + role.name().toLowerCase(Locale.ROOT);
            g.text(window.cut(words(is), wide - 20), x + 18, ROLE_Y + 6, EDGE);
            if (over) {
                tip.add(words(is));
                tip.add(words(is + ".hint"));
            }
        }
        box(g, EDGE_X, FIELD_Y, INNER - 18, 16, FIELD);
        field.draw(g, EDGE_X + 5, FIELD_Y + 4, INNER - 28);
        boolean named = !said.getString(QuantumDesk.FREQUENCY).isEmpty(), clears = in(mx, my, EDGE_X + INNER - 16, FIELD_Y, 16, 16);
        box(g, EDGE_X + INNER - 16, FIELD_Y, 16, 16, clears && named ? HOT : BUTTON);
        g.text("×", EDGE_X + INNER - 10.5, FIELD_Y + 4, named ? EDGE : FAINT);
        if (clears && named)
            tip.add(words("clear"));
        List<Data> known = known();
        box(g, EDGE_X, LIST_Y, INNER, ROWS * ROW + 2, BUTTON);
        if (known.isEmpty())
            g.text(window.cut(words("none_in_use"), INNER - 8), EDGE_X + 5, LIST_Y + 6, FAINT);
        for (int i = 0; i < ROWS && first + i < known.size(); i++) {
            Data each = known.get(first + i);
            int y = LIST_Y + 1 + i * ROW, masters = each.getInt(QuantumDesk.MASTERS), slaves = each.getInt(QuantumDesk.SLAVES);
            boolean over = in(mx, my, EDGE_X, y, INNER, ROW - 1);
            if (each.getString(QuantumDesk.NAME).equals(said.getString(QuantumDesk.FREQUENCY)))
                g.fill(EDGE_X + 1, y, INNER - 2, ROW - 1, DARK);
            g.fill(EDGE_X + 2, y + 1, INNER - 4, ROW - 3, over ? HOT : SHINE);
            g.text(window.cut(each.getString(QuantumDesk.NAME), 92), EDGE_X + 6, y + 5, EDGE);
            sign(g, SENDS, EDGE_X + 104, y + 3, BLUE);
            g.text((masters > 1 ? "!" : "") + masters, EDGE_X + 119, y + 5, EDGE);
            sign(g, GETS, EDGE_X + 142, y + 3, BLUE);
            g.text(String.valueOf(slaves), EDGE_X + 153, y + 5, EDGE);
            if (over) {
                tip.add(each.getString(QuantumDesk.NAME));
                tip.add(words("row_masters", masters));
                tip.add(words("row_slaves", slaves));
                tip.add(words(masters > 1 ? "row_conflict" : masters == 0 ? "row_no_master" : "row_hint"));
            }
        }
        Quantum.Link link = Quantum.Link.values()[said.getInt(QuantumDesk.LINK)];
        sign(g, link == Quantum.Link.MASTER || link == Quantum.Link.SLAVE ? FINE : link == Quantum.Link.NONE ? NOTHING : link == Quantum.Link.FAILED ? WAITS : WRONG, EDGE_X, STATE_Y, EDGE);
        String state = switch (link) {
            case MASTER -> words("state.master", said.getInt(QuantumDesk.SLAVES));
            case SLAVE -> words("state.slave");
            case NO_MASTER -> words("state.no_master");
            case TWO_MASTERS -> words("state.two_masters");
            case FAILED -> words("state.failed");
            case NONE -> words(named ? "state.off" : "state.no_frequency");
        };
        int y = STATE_Y;
        for (String line : lines(state, INNER - 14)) {
            g.text(line, EDGE_X + 14, y, EDGE);
            y += 10;
        }
        g.back();
        if (!tip.isEmpty())
            g.tip(tip, mouseX, mouseY);
    }

    /** At spaces where there are some. */
    private List<String> lines(String text, int width) {
        List<String> out = new ArrayList<>();
        String rest = text;
        while (window.width(rest) > width) {
            int fits = rest.length();
            while (fits > 1 && window.width(rest.substring(0, fits)) > width)
                fits--;
            int space = rest.lastIndexOf(' ', fits);
            int at = space > 0 ? space : fits;
            out.add(rest.substring(0, at));
            rest = rest.substring(at).strip();
        }
        out.add(rest);
        return out;
    }

    @Override
    public void wheel(double x, double y, double up) {
        first = Math.max(0, Math.min(first - (int) Math.signum(up), known().size() - ROWS));
    }

    @Override
    public void pressed(double x, double y, int button) {
        double mx = x - left, my = y - top;
        boolean onField = in(mx, my, EDGE_X, FIELD_Y, INNER - 18, 16);
        if (button != 0)
            return;
        focus(onField);
        if (onField)
            field.pressedAt(mx - EDGE_X - 5);
        for (Quantum.Role role : Quantum.Role.values())
            if (in(mx, my, roleX(role.ordinal()), ROLE_Y, INNER / 3 - 2, ROLE_HIGH))
                window.tell(new Data().putInt(QuantumDesk.ROLE, role.ordinal()));
        if (in(mx, my, EDGE_X + INNER - 16, FIELD_Y, 16, 16))
            frequency("");
        List<Data> known = known();
        for (int i = 0; i < ROWS && first + i < known.size(); i++)
            if (in(mx, my, EDGE_X, LIST_Y + 1 + i * ROW, INNER, ROW - 1))
                frequency(known.get(first + i).getString(QuantumDesk.NAME));
    }

    @Override
    public void pressed(Press key) {
        if (key == Press.ENTER) {
            focus(false);
            frequency(field.text());
        } else if (field.pressed(key))
            window.tell(new Data().putString(QuantumDesk.FREQUENCY, field.text()));
    }

    @Override
    public void typed(String text) {
        field.typed(text);
        window.tell(new Data().putString(QuantumDesk.FREQUENCY, field.text()));
    }
}
