package com.lumina.ae2_gvt.factory;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;

import java.util.List;

/** The factory's screen as the player sees it: things in at the left, out at the right, and between them a gravity well whose arrows fill up as it works. */
public final class FactoryView implements View {
    private static final String GUI = "gui.ae2_gvt.factory.", BACK = "gui.ae2_gvt.return_inputs";
    private static final int LABEL = 0xFF404040, LIT = 0xFF5F647E, WELL_X = 104, WELL_Y = 34, REACH = 13;
    /** Of a slot and the panel behind it, as AE2's. */
    private static final int EDGE = 0xFF413F54, PLATE = 0xFFC9CAD6, SHINE = 0xFFF2F2F2, SLOT = 0xFFADB0C4, SHADE = 0xFF696D88;
    /** The eight arrows round the well. */
    private static final List<String> ARROWS = List.of(
            "...........................",
            "..........#.....#..........",
            ".......#..##...##..#.......",
            ".......##.#######.##.......",
            ".......##.#######.##.......",
            ".......##...###...##.......",
            "......###.........###......",
            "..#######.........#######..",
            "...#####...........#####...",
            "...........................",
            ".####.................####.",
            "..###.................###..",
            "...###...............###...",
            "...###...............###...",
            "...###...............###...",
            "..###.................###..",
            ".####.................####.",
            "...........................",
            "...#####...........#####...",
            "..#######.........#######..",
            "......###.........###......",
            ".......##...###...##.......",
            ".......##.#######.##.......",
            ".......##.#######.##.......",
            ".......#..##...##..#.......",
            "..........#.....#..........",
            "...........................");
    private static final List<String> INTO = List.of("...##...", "...##...", ".######.", "..####..", "...##...", "#......#", "#......#", "########"),
            NOT_INTO = List.of("........", "........", "........", "........", "........", "#......#", "#......#", "########"),
            LEFT = List.of("...#....", "..##....", ".#######", "########", ".#######", "..##....", "...#....", "........");
    private static final double INNER, OUTER;

    static {
        double inner = REACH, outer = 0;
        for (int y = -REACH; y <= REACH; y++)
            for (int x = -REACH; x <= REACH; x++)
                if (isArrow(x, y)) {
                    inner = Math.min(inner, Math.hypot(x, y));
                    outer = Math.max(outer, Math.hypot(x, y));
                }
        INNER = inner;
        OUTER = outer;
    }

    private final BigSlots inputs = new BigSlots(FactoryPanel.INPUTS, 8, 19, 4, Factory.SLOTS), outputs = new BigSlots(FactoryPanel.OUTPUTS, 129, 19, 4, Factory.SLOTS);
    private Data shown = new Data();
    private int mouseX, mouseY;

    private static boolean isArrow(int x, int y) {
        return ARROWS.get(y + REACH).charAt(x + REACH) == '#';
    }

    @Override
    public void opened(Controls controls) {
        inputs.opened(controls);
        outputs.opened(controls);
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return LEFT;
            }

            @Override
            public List<Text> hint() {
                return List.of(Text.of(BACK), Text.of(BACK + ".hint"));
            }

            @Override
            public void pressed() {
                controls.act(FactoryPanel.RETURN, 0);
            }
        });
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return stores() ? INTO : NOT_INTO;
            }

            @Override
            public List<Text> hint() {
                return List.of(Text.of(GUI + (stores() ? "eject.on" : "eject.off")), Text.of(GUI + "eject.hint"));
            }

            @Override
            public void pressed() {
                controls.act(FactoryPanel.STORES, stores() ? 0 : 1);
            }
        });
    }

    private boolean stores() {
        return shown.getBoolean(FactoryPanel.STORES);
    }

    @Override
    public void update(Data shown) {
        this.shown = shown;
        inputs.update(shown);
        outputs.update(shown);
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.text(Text.of("block.ae2_gvt.gravity_processing_factory"), 8, 6, LABEL);
        canvas.text(Text.of("container.inventory"), 23, 83, LABEL);
        double progress = shown.getInt(FactoryPanel.PROGRESS) / 1000.0, edge = OUTER - (OUTER - INNER) * progress;
        for (int y = -REACH; y <= REACH && progress > 0; y++)
            for (int x = -REACH; x <= REACH; x++)
                if (isArrow(x, y) && Math.hypot(x, y) >= edge - 1e-3)       // from the outside in, all at once
                    canvas.fill(WELL_X + x, WELL_Y + y, 1, 1, LIT);
        cards(canvas, FactoryPanel.CARDS_LEFT, FactoryPanel.CARDS_TOP, Factory.CARDS);
        inputs.draw(canvas);
        outputs.draw(canvas);
    }

    /** The panel right of a machine's own with so many slots for AE2's cards, as AE2 draws it. */
    public static void cards(Canvas canvas, int left, int top, int slots) {
        int height = slots * 18 + 8;
        canvas.fill(left, top, 26, height, EDGE);
        canvas.fill(left + 1, top + 1, 24, height - 2, SHINE);
        canvas.fill(left + 2, top + 2, 23, height - 3, PLATE);
        for (int i = 0; i < slots; i++) {
            canvas.fill(left + 4, top + 4 + i * 18, 18, 18, SHINE);
            canvas.fill(left + 4, top + 4 + i * 18, 17, 17, SHADE);
            canvas.fill(left + 5, top + 5 + i * 18, 16, 16, SLOT);
        }
    }

    @Override
    public void drawOver(Canvas canvas) {
        inputs.drawOver(canvas, mouseX, mouseY);
        outputs.drawOver(canvas, mouseX, mouseY);
    }

    @Override
    public boolean clicked(int x, int y, int button) {
        return inputs.clicked(x, y, button) || outputs.clicked(x, y, button);
    }

    @Override
    public List<Text> hint(int x, int y) {
        mouseX = x;
        mouseY = y;
        if (Math.abs(x - WELL_X) <= REACH && Math.abs(y - WELL_Y) <= REACH)
            return List.of(Text.of(GUI + "progress", shown.getInt(FactoryPanel.PROGRESS) / 10), Text.of(GUI + "parallel", Amounts.exact(shown.getLong(FactoryPanel.PARALLEL))),
                    Text.of(GUI + "energy", Amounts.exact(shown.getLong(FactoryPanel.ENERGY)), Amounts.exact(shown.getLong(FactoryPanel.CAPACITY))));
        List<Text> hint = inputs.hint(x, y);
        return hint.isEmpty() ? outputs.hint(x, y) : hint;
    }
}
