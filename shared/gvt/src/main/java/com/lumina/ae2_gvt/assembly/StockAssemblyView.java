package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.assembly.StockAssembly.AutoPull;
import com.lumina.ae2_gvt.factory.Amounts;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The stock assembly's screen as the player sees it: pages of marked materials, each with the network's stock of it below; marks the network makes are dark and
 * cannot be changed. At the bottom right the circuit, as what it makes: a click goes to the next one the marks can use. A mark no recipe wants wears a triangle.
 */
final class StockAssemblyView implements View {
    private static final String GUI = "gui.ae2_gvt.stock_assembly.";
    private static final int TEXT = PatternAssemblyView.TEXT, WARN = PatternAssemblyView.WARN, PALE = 0xFF9A9FB4;
    /** The first mark, and from a row of marks to the next; the stock of a mark is right below it. */
    private static final int COLUMNS = 8, ROWS = 2, MARK_X = 8, MARK_Y = 28, SLOT = 18, ROW_STEP = 39, PAGE = COLUMNS * ROWS, PAGES = StockAssembly.MARKS / PAGE;
    private static final int PAGE_X = 162, PAGE_Y = 47, UP_Y = 30, DOWN_Y = 60, CIRCUIT_X = 155, CIRCUIT_Y = 83;
    /** Lines of the circuit's hint. */
    private static final int CHOICES_SHOWN = 12;
    private static final List<String> UP = List.of("...##...", "..####..", ".######.", "########"), DOWN = List.of("########", ".######.", "..####..", "...##..."),
            RUN = List.of(".#......", ".###....", ".#####..", ".#######", ".#####..", ".###....", ".#......", "........"),
            STOP = List.of("........", ".######.", ".######.", ".######.", ".######.", ".######.", ".######.", "........"),
            HAND = List.of("...#....", "...#....", "...#.#..", ".#.####.", ".######.", "..#####.", "..#####.", "...###.."),
            PULLS = List.of("########", "#......#", "#..##..#", "...##...", ".######.", "..####..", "...##...", "........"),
            PULLS_ITEMS = List.of("########", "#......#", "...##...", ".######.", "..####..", "...##...", "........", "####...."),
            PULLS_FLUIDS = List.of("########", "#......#", "...##...", ".######.", "..####..", "...##...", "........", "....####");

    private Controls controls;
    private Data shown = new Data();
    private int page;

    @Override
    public void opened(Controls controls) {
        this.controls = controls;
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return works() ? RUN : STOP;
            }

            @Override
            public List<Text> hint() {
                return both(works() ? "working" : "stopped");
            }

            @Override
            public void pressed() {
                controls.act(StockAssemblyPanel.WORKING, works() ? 0 : 1);
            }
        });
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return switch (pull()) {
                    case OFF -> HAND;
                    case ALL -> PULLS;
                    case ITEMS -> PULLS_ITEMS;
                    case FLUIDS -> PULLS_FLUIDS;
                };
            }

            @Override
            public List<Text> hint() {
                return both("auto_" + pull().name().toLowerCase(Locale.ROOT));
            }

            @Override
            public void pressed() {
                controls.act(StockAssemblyPanel.PULL, 0);
            }
        });
    }

    /** What is set, and below it what that does. */
    private static List<Text> both(String key) {
        return List.of(Text.of(GUI + key), Text.of(GUI + key + ".hint"));
    }

    @Override
    public void update(Data shown) {
        this.shown = shown;
    }

    private boolean works() {
        return shown.getBoolean(StockAssemblyPanel.WORKING);
    }

    private AutoPull pull() {
        return AutoPull.of(shown.getString(StockAssemblyPanel.PULL));
    }

    private Data mark(int onPage) {
        return shown.getList(StockAssemblyPanel.MARKS).getData(page * PAGE + onPage);
    }

    private DataList choices() {
        return shown.getList(StockAssemblyPanel.CHOICES);
    }

    private int circuit() {
        return shown.getInt(StockAssemblyPanel.CIRCUIT);
    }

    private static int x(int onPage) {
        return MARK_X + onPage % COLUMNS * SLOT;
    }

    private static int y(int onPage) {
        return MARK_Y + onPage / COLUMNS * ROW_STEP;
    }

    /** The key of the line under the name. */
    private String state() {
        String state = shown.getString(StockAssemblyPanel.STATE);
        if (state.isEmpty() || !state.equals("ready"))
            return state.isEmpty() ? "" : PatternAssemblyView.GUI + state;
        if (!works())
            return GUI + "stopped";
        if (pull() != AutoPull.OFF)
            return GUI + "pulling";
        boolean any = false, chosen = choices().size() == 0;
        for (Data mark : shown.getList(StockAssemblyPanel.MARKS))
            any |= mark.contains("key");
        for (Data choice : choices())
            chosen |= choice.getLong("amount") == circuit();
        return GUI + (!any ? "empty" : chosen ? "ready" : "needs_circuit");
    }

    @Override
    public void draw(Canvas canvas) {
        String texture = StockAssemblyPanel.SCREEN.texture(), state = state();
        canvas.text(Text.of("block.ae2_gvt.stock_assembly"), 8, 6, TEXT);
        if (!state.isEmpty())
            canvas.text(Text.of(state), 8, 17, state.startsWith(PatternAssemblyView.GUI) || state.endsWith("stopped") || state.endsWith("needs_circuit") ? WARN : TEXT);
        Text number = Text.plain(page + 1 + "/" + PAGES);
        canvas.text(number, PAGE_X + 1 - canvas.width(number) / 2, PAGE_Y, TEXT);
        icon(canvas, UP, PAGE_X - 4, UP_Y + 6, page > 0);
        icon(canvas, DOWN, PAGE_X - 4, DOWN_Y + 4, page < PAGES - 1);
        for (int i = 0; i < PAGE; i++) {
            if (pull() != AutoPull.OFF)
                canvas.image(texture, 512, x(i), y(i), 16, 16, 20, 200);
            Key key = controls.read(mark(i).getData("key"));
            if (key == null)
                continue;
            canvas.key(key, x(i), y(i), 16);
            if (mark(i).getLong("amount") > 0)
                canvas.key(key, x(i), y(i) + SLOT, 16);
        }
        for (Data choice : choices())
            if (circuit() > 0 && choice.getLong("amount") == circuit()) {
                canvas.key(controls.read(choice.getData("key")), CIRCUIT_X, CIRCUIT_Y, 16);
                return;
            }
        Text circuit = Text.plain(circuit() == 0 ? "–" : String.valueOf(circuit()));
        canvas.text(circuit, CIRCUIT_X + 8 - canvas.width(circuit) / 2, CIRCUIT_Y + 4, TEXT);
    }

    private static void icon(Canvas canvas, List<String> rows, int left, int top, boolean on) {
        for (int y = 0; y < rows.size(); y++)
            for (int x = 0; x < rows.get(y).length(); x++)
                if (rows.get(y).charAt(x) == '#')
                    canvas.fill(left + x, top + y, 1, 1, on ? TEXT : PALE);
    }

    @Override
    public void drawOver(Canvas canvas) {
        for (int i = 0; i < PAGE; i++) {
            Key key = controls.read(mark(i).getData("key"));
            if (key == null)
                continue;
            if (mark(i).getLong("amount") > 0)
                canvas.amount(Amounts.brief(key, mark(i).getLong("amount")), x(i), y(i) + SLOT);
            if (isUnused(i))
                canvas.image(StockAssemblyPanel.SCREEN.texture(), 512, x(i) + 3, y(i) + 9, 13, 7, 0, 200);
        }
        for (Data choice : choices())
            if (circuit() > 0 && choice.getLong("amount") == circuit()) {
                canvas.amount(String.valueOf(circuit()), CIRCUIT_X, CIRCUIT_Y);
                return;
            }
    }

    private boolean isUnused(int onPage) {
        return (shown.getLong(StockAssemblyPanel.UNUSED) >> page * PAGE + onPage & 1) != 0;
    }

    /** The mark on this page that is there, or its stock below it; -1 for none. */
    private static int markAt(int x, int y) {
        for (int i = 0; i < PAGE; i++)
            if (x >= x(i) && x < x(i) + 16 && y >= y(i) && y < y(i) + SLOT + 16)
                return i;
        return -1;
    }

    private static boolean overCircuit(int x, int y) {
        return x >= CIRCUIT_X && x < CIRCUIT_X + 16 && y >= CIRCUIT_Y && y < CIRCUIT_Y + 16;
    }

    /** 1 over the button to the next page, -1 to the one before. */
    private static int pageButton(int x, int y) {
        return x < PAGE_X - 8 || x >= PAGE_X + 8 ? 0 : y >= UP_Y && y < UP_Y + 16 ? -1 : y >= DOWN_Y && y < DOWN_Y + 16 ? 1 : 0;
    }

    private void turnPage(int by) {
        page = Math.max(0, Math.min(PAGES - 1, page + by));
    }

    /** To the next circuit up or down that the marks can use, with none (0) between the last and the first; with nothing marked, by one. */
    private void turnCircuit(boolean up) {
        int now = circuit(), to = 0;
        if (choices().size() == 0) {
            to = Math.max(0, Math.min(StockAssembly.MOST_CIRCUIT, now + (up ? 1 : -1)));
        } else {
            for (Data choice : choices()) {     // the smallest first
                int number = (int) choice.getLong("amount");
                if (up && number > now) {
                    to = number;
                    break;
                }
                if (!up && (now == 0 || number < now))
                    to = number;
            }
        }
        controls.act(StockAssemblyPanel.CIRCUIT, to);
    }

    @Override
    public boolean clicked(int x, int y, int button) {
        if (button > 1)
            return false;
        int mark = markAt(x, y);
        if (overCircuit(x, y)) {
            turnCircuit(button == 0);
        } else if (pageButton(x, y) != 0) {
            turnPage(pageButton(x, y));
        } else if (mark >= 0) {
            if (y < y(mark) + 16)
                controls.act(StockAssemblyPanel.MARK, page * PAGE + mark | (button == 1 ? StockAssemblyPanel.RIGHT : 0));
        } else {
            return false;
        }
        return true;
    }

    @Override
    public boolean wheel(int x, int y, int up) {
        if (overCircuit(x, y))
            turnCircuit(up > 0);
        else if (markAt(x, y) >= 0)
            turnPage(-up);
        else
            return false;
        return true;
    }

    @Override
    public List<Text> hint(int x, int y) {
        if (overCircuit(x, y))
            return circuitHint();
        if (pageButton(x, y) != 0)
            return List.of(Text.of(GUI + (pageButton(x, y) < 0 ? "page_up" : "page_down")));
        int mark = markAt(x, y);
        if (mark < 0)
            return List.of();
        Key key = controls.read(mark(mark).getData("key"));
        if (key == null)
            return pull() == AutoPull.OFF && y < y(mark) + 16 ? both("mark") : List.of();
        List<Text> hint = new ArrayList<>();
        hint.add(Text.of("%s", key));
        hint.add(Text.of(GUI + "stock", Amounts.whole(key, mark(mark).getLong("amount"))));
        if (isUnused(mark))
            hint.add(Text.of(GUI + "unused"));
        return hint;
    }

    private List<Text> circuitHint() {
        List<Text> lines = new ArrayList<>();
        lines.add(circuit() == 0 ? Text.of(GUI + "circuit.none") : Text.of(GUI + "circuit", circuit()));
        DataList choices = choices();
        int at = 0;
        while (at < choices.size() - 1 && choices.getData(at).getLong("amount") < circuit())
            at++;
        int first = Math.max(0, Math.min(at - CHOICES_SHOWN / 2, choices.size() - CHOICES_SHOWN));
        for (int i = first; i < Math.min(choices.size(), first + CHOICES_SHOWN); i++) {
            Data choice = choices.getData(i);
            lines.add(Text.of((choice.getLong("amount") == circuit() ? "> " : "  ") + "%s  %s", choice.getLong("amount"), controls.read(choice.getData("key"))));
        }
        if (choices.size() > CHOICES_SHOWN)
            lines.add(Text.of(GUI + "circuit.of", CHOICES_SHOWN, choices.size()));
        lines.add(Text.of(GUI + "circuit.hint"));
        return lines;
    }
}
