package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.assembly.OrderMachine.State;
import com.lumina.ae2_gvt.factory.Amounts;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The screen of an {@link OrderMachine} as the player sees it: a few lines in the middle of its card. */
final class OrderView implements View {
    private static final String FACTORY = "gui.ae2_gvt.large_factory.";
    private static final int TEXT = 0xFF413F54, WARN = 0xFF8A3E00;
    private static final int LEFT = 12, WIDE = 152, TOP = 17, HIGH = 48, LINE = 13;

    private final String title, connect;
    private final @Nullable Button effects;
    private Data shown = new Data();

    OrderView(String title, String connect, @Nullable Button effects) {
        this.title = title;
        this.connect = connect;
        this.effects = effects;
    }

    @Override
    public void opened(Controls controls) {
        if (effects != null)
            controls.button(effects);
    }

    @Override
    public void update(Data shown) {
        this.shown = shown;
    }

    private State state() {
        return State.values()[Math.floorMod(shown.getInt(OrderPanel.STATE), State.values().length)];
    }

    private List<Text> lines() {
        Text power = Text.of(FACTORY + "power", Amounts.brief(shown.getLong(OrderPanel.POWER)));
        List<Text> out = new ArrayList<>();
        out.add(switch (state()) {
            case UNFORMED -> Text.of(FACTORY + "unformed");
            case UNCONNECTED -> Text.of(FACTORY + "unconnected");
            case IDLE -> Text.of(FACTORY + "idle");
            case FULL -> Text.of("gui.ae2_gvt.collider.full");
            case LOW_POWER -> Text.of("gui.ae2_gvt.collider.low_power", power);
            case RUNNING -> Text.of("gui.ae2_gvt.fusion.status.running");
        });
        if (shown.getInt(OrderPanel.BUSY) > 0 && shown.getInt(OrderPanel.LINES) > 1)
            out.add(Text.of("gui.ae2_gvt.space_elevator.at_once", shown.getInt(OrderPanel.BUSY), shown.getInt(OrderPanel.LINES)));
        if (state() == State.RUNNING)
            out.add(power);
        return out;
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.text(Text.of(title), 7, 6, 162, TEXT);
        if (!shown.contains(OrderPanel.STATE))
            return;
        List<Text> lines = lines();
        boolean fine = state() == State.IDLE || state() == State.RUNNING;
        for (int i = 0; i < lines.size(); i++)
            canvas.text(lines.get(i), LEFT, TOP + (HIGH - lines.size() * LINE) / 2 + 3 + i * LINE, WIDE, i == 0 && !fine ? WARN : TEXT);
    }

    @Override
    public List<Text> hint(int x, int y) {
        if (x < LEFT || x >= LEFT + WIDE || y < TOP || y >= TOP + HIGH || !shown.contains(OrderPanel.STATE))
            return List.of();
        return state() == State.UNCONNECTED ? List.of(Text.of(connect)) : state() == State.FULL || state() == State.LOW_POWER ? lines() : List.of();
    }
}
