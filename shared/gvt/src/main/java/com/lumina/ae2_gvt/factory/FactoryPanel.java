package com.lumina.ae2_gvt.factory;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;

import java.util.List;

/** The factory's screen, on the server. */
final class FactoryPanel implements Panel {
    static final String INPUTS = "inputs", OUTPUTS = "outputs", CHAOS = "chaos", CARDS = "cards", STORES = "stores", RETURN = "return", PROGRESS = "progress", ENERGY = "energy",
            CAPACITY = "capacity", PARALLEL = "parallel";
    /** Of the panel with the cards, right of the machine's own. */
    static final int CARDS_LEFT = 210, CARDS_TOP = 4;

    static final ScreenSpec SCREEN = new ScreenSpec("gravity_processing_factory", "ae2_gvt:textures/gui/gravity_processing_factory.png", CARDS_LEFT + 26, 178,
            List.of(new ScreenSpec.Slots(CHAOS, 96, 57, 1, 1), new ScreenSpec.Slots(CARDS, CARDS_LEFT + 5, CARDS_TOP + 5, 1, Factory.CARDS)), 23, 94,
            machine -> new FactoryPanel((Factory) machine), FactoryView::new);

    private final Factory factory;

    private FactoryPanel(Factory factory) {
        this.factory = factory;
    }

    @Override
    public ItemSlots slots(String name) {
        return name.equals(CHAOS) ? factory.chaos : factory.cards;
    }

    @Override
    public void show(Data out) {
        out.put(INPUTS, Amounts.write(factory.inputs)).put(OUTPUTS, Amounts.write(factory.outputs)).putBoolean(STORES, factory.stores()).putInt(PROGRESS, factory.progress())
                .putLong(ENERGY, factory.stored()).putLong(CAPACITY, factory.capacity()).putLong(PARALLEL, factory.parallel());
    }

    @Override
    public void act(Player player, String what, int value) {
        switch (what) {
            case INPUTS -> BigSlots.clicked(player, factory.inputs, value, true);
            case OUTPUTS -> BigSlots.clicked(player, factory.outputs, value, false);
            case STORES -> factory.stores(value != 0);
            case RETURN -> factory.returnInputs();
            default -> {
            }
        }
    }

    /** To its own place first. */
    @Override
    public int quickMove(Key key, int count) {
        int in = factory.chaos.insert(key, count, false);
        in += factory.cards.insert(key, count - in, false);
        return in + (int) factory.inputs.insert(key, count - in, false);
    }
}
