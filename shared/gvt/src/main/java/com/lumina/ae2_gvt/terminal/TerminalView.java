package com.lumina.ae2_gvt.terminal;

import com.lumina.ae2_gvt.hub.HubView;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Beside the pattern: the machine it is for, and the way to the pattern graph. */
final class TerminalView implements View {
    private static final String GUI = "gui.ae2_gvt.pattern_terminal.";
    /** Something that comes out of a box; a box that only takes in. */
    private static final List<String> PRODUCT = List.of("####....", "#..#.#..", "#..#.##.", "#..#####", "#..#.##.", "#..#.#..", "####....", "........"),
            MARKED = List.of("....####", ".#..#..#", ".##.#.##", "#####.##", ".##.####", ".#..##.#", "....####", "........");
    private @Nullable Key machine;
    private Data last = new Data();
    private Controls controls;

    @Override
    public void opened(Controls controls) {
        this.controls = controls;
        controls.button(new Button() {
            @Override
            public boolean isSlot() {
                return true;
            }

            @Override
            public @Nullable Key thing() {
                return machine;
            }

            @Override
            public List<Text> hint() {
                return machine == null ? List.of(Text.of(GUI + "machine"), Text.of(GUI + "machine.empty"), Text.of(GUI + "machine.how"))
                        : List.of(Text.of(GUI + "machine.is", machine), Text.of(GUI + "machine.clear"));
            }

            @Override
            public void pressed() {
                controls.act(PatternTerminal.MACHINE, PatternTerminal.HELD);
            }

            @Override
            public void pressedBack() {
                controls.act(PatternTerminal.MACHINE, PatternTerminal.NONE);
            }
        });
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return HubView.GRAPH;
            }

            @Override
            public List<Text> hint() {
                return List.of(Text.of("gui.twinstar.graph.open"), Text.of("gui.twinstar.graph.open.tooltip"));
            }

            @Override
            public void pressed() {
                controls.act(PatternTerminal.GRAPH, 0);
            }
        });
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return HubView.REQUESTS;
            }

            @Override
            public List<Text> hint() {
                return List.of(Text.of("gui.twinstar.requests.open"), Text.of("gui.twinstar.requests.open.tooltip"));
            }

            @Override
            public void pressed() {
                controls.act(PatternTerminal.REQUESTS, 0);
            }
        });
        controls.button(new Button() {
            @Override
            public List<String> icon() {
                return last.getBoolean(PatternTerminal.MARK) ? MARKED : PRODUCT;
            }

            @Override
            public List<Text> hint() {
                return last.getBoolean(PatternTerminal.MARK) ? List.of(Text.of(GUI + "mark.is"), Text.of(GUI + "mark.back")) : List.of(Text.of(GUI + "mark"), Text.of(GUI + "mark.hint"));
            }

            @Override
            public void pressed() {
                controls.act(PatternTerminal.MARK, 0);
            }
        });
    }

    @Override
    public void update(Data shown) {
        if (shown.equals(last))
            return;
        last = shown;
        machine = shown.contains(PatternTerminal.MACHINE) ? controls.read(shown.getData(PatternTerminal.MACHINE)) : null;
    }

    @Override
    public void draw(Canvas canvas) {
    }
}
