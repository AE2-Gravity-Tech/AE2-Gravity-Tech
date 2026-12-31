package com.lumina.ae2_gvt.building;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.bridge.Platform;
import com.lumina.bridge.content.ItemSpec;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Tool;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.effect.SceneSpec;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.port.World;
import com.lumina.bridge.screen.Desk;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The multiblock builder. Sneaking, a right click on a structure's controller builds it or takes it down, and one on nothing opens what it does; a plain one on
 * nothing stops it. It takes what it needs from the player's slots, then from the network it is linked to, and nothing from a creative player.
 */
public final class Builder implements Tool {
    static final int DOWN = 1, MIRROR = 2, NO_PORTS = 4;
    static final int[] MODES = {DOWN, MIRROR, NO_PORTS};
    static final String[] NAMES = {"deconstruct", "mirror", "no_hatches"};
    static final String MODE = "modes", SAYS = "gui.ae2_gvt.builder.";
    private static final PageSpec PAGE = new PageSpec("builder", site -> {
        throw new UnsupportedOperationException();      // it belongs to no machine
    }, ModesPage::new);

    public static void register(Registrar registrar) {
        registrar.item(new ItemSpec("builder", GravityTech.ID, 1, new Builder()));
        registrar.page(PAGE);
        registrar.scene(new SceneSpec(List.of(Projection.PASS), new Projection()));
    }

    public static void start(Platform platform) {
        Building.start(platform.structures());
    }

    private static @Nullable Network network(Held held) {
        return held.service() instanceof NetworkEngine engine ? engine.network() : null;
    }

    @Override
    public boolean isLinked() {
        return true;
    }

    @Override
    public boolean usedOn(Player player, Held held, World world, Click click) {
        if (!player.isSneaking())
            return false;
        Building.begin(player, world, click.pos(), click.face(), held.data().getInt(MODE), () -> network(held), held.isLinked());
        return true;
    }

    @Override
    public void usedInAir(Player player, Held held) {
        if (player.isSneaking())
            player.open(PAGE, new Modes(held));
        else
            Building.stop(player);
    }

    @Override
    public List<Text> hint(Data data) {
        List<Text> out = new ArrayList<>();
        for (int i = 0; i < MODES.length; i++)
            if ((data.getInt(MODE) & MODES[i]) != 0)
                out.add(Text.of(SAYS + "mode." + NAMES[i]));
        out.add(Text.of(SAYS + "hint"));
        return out;
    }

    /** What the page shows and changes. */
    private static final class Modes implements Desk {
        private final Held held;
        private Consumer<Data> tell;

        Modes(Held held) {
            this.held = held;
        }

        @Override
        public void opened(Player player, Consumer<Data> tell) {
            this.tell = tell;
            tell.accept(new Data().putInt(MODE, held.data().getInt(MODE)));
        }

        @Override
        public void told(Data said) {
            int modes = held.data().getInt(MODE) ^ said.getInt(MODE) & (DOWN | MIRROR | NO_PORTS);
            Data data = held.data();
            held.remember(data.putInt(MODE, modes));
            tell.accept(new Data().putInt(MODE, modes));
        }
    }
}
