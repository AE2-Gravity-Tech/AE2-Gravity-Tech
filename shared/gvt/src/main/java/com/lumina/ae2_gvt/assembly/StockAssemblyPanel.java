package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.factory.Amounts;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;

import java.util.List;

/** The stock assembly's screen, on the server: the marked materials with the network's stock of them. */
final class StockAssemblyPanel implements Panel {
    static final String STATE = "state", MARK = "mark", MARKS = "marks", UNUSED = "unused", PULL = "pull", WORKING = "working", CIRCUIT = "circuit", CHOICES = "choices";
    /** With a slot of {@link #MARK}: the right mouse button. */
    static final int RIGHT = 1 << 8;
    private static final int STOCKS_EVERY = 4;

    static final ScreenSpec SCREEN = new ScreenSpec("stock_assembly", "ae2_gvt:textures/gui/stock_assembly.png", 512, 176, 188, List.of(), 8, 107,
            machine -> new StockAssemblyPanel((StockAssembly) machine), StockAssemblyView::new);

    private final StockAssembly assembly;
    private DataList marks = new DataList(), choices = new DataList();
    private int ticks;

    private StockAssemblyPanel(StockAssembly assembly) {
        this.assembly = assembly;
    }

    @Override
    public ItemSlots slots(String name) {
        throw new IllegalArgumentException(name);
    }

    @Override
    public void show(Data out) {
        if (ticks++ % STOCKS_EVERY == 0) {
            marks = new DataList();
            for (int i = 0; i < StockAssembly.MARKS; i++) {
                Key key = assembly.marked(i);
                marks.add(key == null ? new Data() : Amounts.write(key, assembly.stock(key)));
            }
            choices = new DataList();
            for (Stack choice : assembly.choices())
                choices.add(Amounts.write(choice.key(), choice.amount()));
        }
        out.putString(STATE, PatternAssemblyPanel.state(assembly)).put(MARKS, marks).putLong(UNUSED, assembly.unused()).putString(PULL, assembly.autoPull().name())
                .putBoolean(WORKING, assembly.isWorking()).putInt(CIRCUIT, assembly.circuit()).put(CHOICES, choices);
    }

    @Override
    public void act(Player player, String what, int value) {
        switch (what) {
            case MARK -> mark(player, value & 0xFF, (value & RIGHT) != 0);
            case PULL -> assembly.autoPull(assembly.autoPull().next());
            case WORKING -> assembly.working(value != 0);
            case CIRCUIT -> assembly.circuit(value);
            default -> {
            }
        }
    }

    /** What the mouse holds; with the right button what is in that, a bucket's water; none clears it. */
    private void mark(Player player, int slot, boolean right) {
        if (slot >= StockAssembly.MARKS || assembly.autoPull() != StockAssembly.AutoPull.OFF)
            return;
        Stack inside = right ? player.holdingInside() : null;
        assembly.mark(slot, right ? inside == null ? null : inside.key() : player.holding());
        ticks = 0;
    }
}
