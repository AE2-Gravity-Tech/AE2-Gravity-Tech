package com.lumina.ae2_gvt.hub;

import com.lumina.ae2_gvt.Options;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;
import com.lumina.corelib.util.BigAmountFormat;

import java.math.BigInteger;
import java.text.NumberFormat;
import java.util.List;

import static com.lumina.ae2_gvt.hub.HubPanel.COLUMNS;
import static com.lumina.ae2_gvt.hub.HubPanel.GUI;
import static com.lumina.ae2_gvt.hub.HubPanel.ROWS;

/** The controller's screen as the player sees it. */
public final class HubView implements View {
    private static final int LABEL = 0xFF404040, VALUE = 0xFF2A2A40, COUNT = 0xFF606070;
    /** Running: blue; not running: orange. Told apart without red and green, and in words. */
    private static final int ON = 0xFF2F6FB0, OFF = 0xFFB0601C;
    private static final String EFFECTS = "gui.ae2_gvt.effects";
    private static final int RIGHT = 187;

    /** Arrow into a tray. */
    private static final List<String> TRAY = List.of("...##...", "...##...", ".######.", "..####..", "...##...", "#......#", "#......#", "########");

    /** Two boxes and what joins them. */
    public static final List<String> GRAPH = List.of("###.....", "#.#.....", "####....", "...#....", "...#.###", "...###.#", ".....###", "........");

    /** A box filled up to a line, and an arrow to there. */
    public static final List<String> REQUESTS = List.of("#....#..", "#....#..", "#....#.#", "######..", "######.#", "######..", "######.#", "######..");

    /** A star; struck through while it is off. */
    private static final List<String> STAR = List.of("...#....", "...#....", "..###...", "#######.", "..###...", "...#....", "...#....", "........"),
            NO_STAR = List.of("...#...#", "...#..#.", "..##.#..", "####.##.", "...#.#..", "..#.#...", ".#..#...", "#.......");

    private Controls controls;
    private Scroll scroll;
    private Data shown = new Data();
    /** Pattern slots to be seen, and the row the server was last told. */
    private int there, told;

    @Override
    public void opened(Controls controls) {
        this.controls = controls;
        scroll = controls.scroll(175, 62, 70);
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return TRAY;
            }

            @Override
            public List<Text> hint() {
                return List.of(Text.of(GUI + "migrate"), Text.of(GUI + "migrate.tooltip"));
            }

            /** Only with shift: it takes patterns out of providers all over the network. */
            @Override
            public void pressed() {
                if (controls.isShiftDown())
                    controls.act(HubPanel.MIGRATE, 0);
            }
        });
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return GRAPH;
            }

            @Override
            public List<Text> hint() {
                return List.of(Text.of("gui.twinstar.graph.open"), Text.of("gui.twinstar.graph.open.tooltip"));
            }

            @Override
            public void pressed() {
                controls.act(HubPanel.GRAPH, 0);
            }
        });
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return REQUESTS;
            }

            @Override
            public List<Text> hint() {
                return List.of(Text.of("gui.twinstar.requests.open"), Text.of("gui.twinstar.requests.open.tooltip"));
            }

            @Override
            public void pressed() {
                controls.act(HubPanel.REQUESTS, 0);
            }
        });
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return Options.effects() ? STAR : NO_STAR;
            }

            @Override
            public List<Text> hint() {
                return List.of(Text.of(EFFECTS + (Options.effects() ? ".on" : ".off")), Text.of(EFFECTS + ".hint"));
            }

            @Override
            public void pressed() {
                Options.effects(!Options.effects());
            }
        });
    }

    /** The patterns are without gaps: they and the first empty slot are there. */
    @Override
    public void update(Data shown) {
        this.shown = shown;
        int all = Math.min(HubPatterns.MOST, shown.getInt(HubPanel.STORED) + 1);
        scroll.rows((all + COLUMNS - 1) / COLUMNS - ROWS);
        if (scroll.row() != told) {
            told = scroll.row();
            controls.act(HubPanel.SCROLL, told);
        }
        there = Math.min(COLUMNS * ROWS, all - scroll.row() * COLUMNS);
        controls.slots(HubPanel.PATTERNS, there);
    }

    @Override
    public void draw(Canvas canvas) {
        for (int i = 0; i < there; i++)
            canvas.image(HubPanel.SCREEN.texture(), 7 + i % COLUMNS * 18, 61 + i / COLUMNS * 18, 19, 19, 200, 0);
        canvas.text(Text.of("block.ae2_gvt.twin_star_hub"), 8, 6, LABEL);
        String state = shown.getString(HubPanel.STATE);
        if (!state.isEmpty()) {
            Text text = Text.of(GUI + "state." + state);
            canvas.text(text, RIGHT - canvas.width(text), 6, state.equals(TwinStarHub.RUNNING) ? ON : OFF);
        }
        canvas.text(Text.of(GUI + "black"), 31, 22, LABEL);
        canvas.text(value(HubPanel.CAPACITY), 31, 33, VALUE);
        canvas.text(Text.of(GUI + "white"), 118, 22, LABEL);
        canvas.text(value(HubPanel.PARALLEL), 118, 33, VALUE);
        canvas.text(Text.of(GUI + "patterns"), 8, 51, LABEL);
        Text count = Text.plain(String.valueOf(shown.getInt(HubPanel.STORED)));
        canvas.text(count, RIGHT - canvas.width(count), 51, COUNT);
    }

    private Text value(String what) {
        String amount = shown.getString(what);
        return amount.isEmpty() ? Text.of(GUI + "no_unit")
                : Text.of(GUI + what + ".value", amount.equals(HubPanel.UNLIMITED) ? amount : BigAmountFormat.unitForm(new BigInteger(amount)));
    }

    /** The exact numbers over the short ones. */
    @Override
    public List<Text> hint(int x, int y) {
        String exact = y < 31 || y >= 42 ? "" : x >= 31 && x < 94 ? shown.getString(HubPanel.CAPACITY) : x >= 118 && x < 188 ? shown.getString(HubPanel.PARALLEL) : "";
        return exact.isEmpty() || exact.equals(HubPanel.UNLIMITED) ? List.of() : List.of(Text.plain(NumberFormat.getInstance().format(new BigInteger(exact))));
    }
}
