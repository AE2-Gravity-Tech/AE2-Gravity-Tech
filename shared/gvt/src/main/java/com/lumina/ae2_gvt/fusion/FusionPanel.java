package com.lumina.ae2_gvt.fusion;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;

import java.util.List;

/** The fusion controller's screen, on the server, and the page its temperature is set on. */
final class FusionPanel implements Panel {
    static final String CARDS = "cards", STATE = "state", NOW = "now", GOAL = "goal", NEED = "need", IN = "in", OUT = "out", OPEN = "open";
    /** Of the panel with the cards, at the right edge of the machine's own: over the picture of the tab, which lies there in the texture. */
    static final int CARDS_LEFT = 230, CARDS_TOP = 0, WIDTH = CARDS_LEFT + 26;

    static final ScreenSpec SCREEN = new ScreenSpec("fusion_controller", "ae2_gvt:textures/gui/fusion_controller.png", WIDTH, 192,
            List.of(new ScreenSpec.Slots(CARDS, CARDS_LEFT + 5, CARDS_TOP + 5, 1, FusionController.CARDS)), 35, 108, machine -> new FusionPanel((FusionController) machine), FusionView::new);

    static final PageSpec TARGET = new PageSpec("fusion_target", TargetDesk::new, TargetPage::new);

    private final FusionController controller;

    private FusionPanel(FusionController controller) {
        this.controller = controller;
    }

    @Override
    public ItemSlots slots(String name) {
        return controller.cards;
    }

    @Override
    public void show(Data out) {
        out.putInt(STATE, controller.state().ordinal()).putLong(NOW, Math.round(controller.temperature())).putLong(GOAL, Math.round(controller.target())).putInt(NEED, controller.needed())
                .putLong(IN, controller.burning()).putLong(OUT, controller.giving());
    }

    @Override
    public void act(Player player, String what, int value) {
        if (what.equals(OPEN))
            player.open(TARGET, controller.site());
    }

    @Override
    public int quickMove(Key key, int count) {
        return controller.cards.insert(key, count, false);
    }
}
