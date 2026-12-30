package com.lumina.ae2_gvt.factory;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;

import java.util.List;

/** The large factory's screen, on the server. */
final class LargePanel implements Panel {
    static final String FORMED = "formed", CONNECTED = "connected", STEPS = "steps", LINES = "lines", POWER = "power", PER_MINUTE = "per_minute", ENERGY = "energy",
            GRAVITONS = "gravitons", ANTIGRAVITONS = "antigravitons";

    static final ScreenSpec SCREEN = new ScreenSpec("large_gravity_factory", "ae2_gvt:textures/gui/large_gravity_factory.png", 512, 256, 238, List.of(), 48, 157,
            machine -> new LargePanel((LargeFactory) machine), LargeView::new);

    private final LargeFactory factory;

    private LargePanel(LargeFactory factory) {
        this.factory = factory;
    }

    @Override
    public ItemSlots slots(String name) {
        throw new IllegalArgumentException(name);
    }

    @Override
    public void show(Data out) {
        DataList lines = new DataList();
        for (int i = 0; i < LargeFactory.LINES; i++) {
            LargeFactory.Work work = factory.line(i);
            if (work == null) {
                lines.add(new Data());
                continue;
            }
            Stack made = work.recipe().outputs().get(0);
            lines.add(Amounts.write(made.key(), work.times(made.amount())).putLong(ENERGY, work.times(work.recipe().energy()))
                    .putLong(GRAVITONS, work.times(work.recipe().gravitons())).putLong(ANTIGRAVITONS, work.times(work.recipe().antigravitons())));
        }
        out.putBoolean(FORMED, factory.isFormed()).putBoolean(CONNECTED, factory.isConnected()).putInt(STEPS, factory.steps()).put(LINES, lines)
                .putLong(POWER, factory.powerUsed()).putLong(PER_MINUTE, factory.itemsPerMinute());
    }

    @Override
    public void act(Player player, String what, int value) {
        if (what.equals(STEPS))
            factory.steps(value);
    }
}
