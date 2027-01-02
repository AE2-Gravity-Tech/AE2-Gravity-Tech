package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;
import com.lumina.corelib.util.BigAmountFormat;

import java.math.BigInteger;
import java.util.List;

/** The test hub's screen: its two amounts, which a click opens to be typed, and its patterns. */
final class TestCpuView implements View {
    private static final int LABEL = 0xFF404040, COUNT = 0xFF606070, TEXT = 0xFFE0E0E8, RIGHT = 187, FIELD = 67, WIDE = 114, HIGH = 12;
    private static final int[] TOP = {21, 35};
    private static final String[] NAMES = {TestCpu.CAPACITY, TestCpu.PARALLEL};
    private static final String SAYS = "gui.ae2_gvt.dummy_cpu.";

    private Controls controls;
    private Scroll scroll;
    private Data shown = new Data();
    private int there, told;

    private record Leads(List<String> icon, String words, Runnable does) implements Button {
        @Override
        public List<Text> hint() {
            return List.of(Text.of(words), Text.of(words + ".tooltip"));
        }

        @Override
        public void pressed() {
            does.run();
        }
    }

    @Override
    public void opened(Controls controls) {
        this.controls = controls;
        scroll = controls.scroll(175, 62, 70);
        controls.button(new Leads(HubView.GRAPH, "gui.twinstar.graph.open", () -> controls.act(HubPanel.GRAPH, 0)));
        controls.button(new Leads(HubView.REQUESTS, "gui.twinstar.network.open", () -> controls.act(HubPanel.REQUESTS, 0)));
    }

    @Override
    public void update(Data shown) {
        this.shown = shown;
        int all = Math.min(HubPatterns.MOST, shown.getInt(HubPanel.STORED) + 1);
        scroll.rows((all + HubPanel.COLUMNS - 1) / HubPanel.COLUMNS - HubPanel.ROWS);
        if (scroll.row() != told) {
            told = scroll.row();
            controls.act(HubPanel.SCROLL, told);
        }
        there = Math.min(HubPanel.COLUMNS * HubPanel.ROWS, all - scroll.row() * HubPanel.COLUMNS);
        controls.slots(HubPanel.PATTERNS, there);
    }

    @Override
    public void draw(Canvas canvas) {
        for (int i = 0; i < there; i++)
            canvas.image(TestCpu.SCREEN.texture(), 7 + i % HubPanel.COLUMNS * 18, 61 + i / HubPanel.COLUMNS * 18, 19, 19, 200, 0);
        canvas.text(Text.of("block.ae2_gvt.dummy_twinstar_cpu"), 8, 6, LABEL);
        for (int i = 0; i < NAMES.length; i++) {
            canvas.text(Text.of(SAYS + NAMES[i]), 12, TOP[i] + 1, LABEL);
            String amount = shown.getString(NAMES[i]);
            canvas.text(Text.plain(amount.isEmpty() || amount.equals("0") ? HubPanel.UNLIMITED : BigAmountFormat.unitForm(new BigInteger(amount))), FIELD + 2, TOP[i] + 1, WIDE - 4, TEXT);
        }
        canvas.text(Text.of(SAYS + "patterns"), 8, 51, LABEL);
        Text count = Text.plain(String.valueOf(shown.getInt(HubPanel.STORED)));
        canvas.text(count, RIGHT - canvas.width(count), 51, COUNT);
    }

    private static int at(int x, int y) {
        for (int i = 0; i < TOP.length; i++)
            if (x >= FIELD && x < FIELD + WIDE && y >= TOP[i] - 1 && y < TOP[i] - 1 + HIGH)
                return i;
        return -1;
    }

    @Override
    public boolean clicked(int x, int y, int button) {
        if (at(x, y) < 0)
            return false;
        controls.act(TestCpu.AMOUNTS, 0);
        return true;
    }

    @Override
    public List<Text> hint(int x, int y) {
        int at = at(x, y);
        return at < 0 ? List.of() : List.of(Text.of(SAYS + NAMES[at]), Text.of(SAYS + "unlimited_hint"));
    }
}
