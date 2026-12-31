package com.lumina.ae2_gvt.fusion;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Desk;

import java.util.function.Consumer;

/** The page for the temperature, on the server: tells the one set, and takes another. */
final class TargetDesk implements Desk {
    static final String KELVIN = "kelvin", BACK = "back";

    private final Site site;
    private Player player;

    TargetDesk(Site site) {
        this.site = site;
    }

    private FusionController controller() {
        return (FusionController) site.world().machine(site.pos());
    }

    @Override
    public void opened(Player player, Consumer<Data> tell) {
        this.player = player;
        tell.accept(new Data().putInt(KELVIN, (int) Math.min(FusionController.HOTTEST, Math.round(controller().target()))));
    }

    @Override
    public void told(Data said) {
        if (said.contains(KELVIN))
            controller().target(said.getInt(KELVIN));
        if (said.getBoolean(BACK))
            player.open(FusionController.SCREEN, site);
    }
}
