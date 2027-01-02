package com.lumina.bridge.screen;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkService;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/** What a mod draws over the game's picture and over screens that are not its own: AE2's, and those of other mods' machines. One for everything. */
public interface Beside {
    enum Kind {
        /** No screen is open. */
        NONE,
        /** One with slots. */
        SLOTS,
        /** An ME terminal of AE2's. */
        TERMINAL,
        /** AE2's screen of what a crafting CPU is at. */
        STATUS,
        OTHER
    }

    // ── on the server ──

    /** AE2's screen that the player has open. */
    interface Open {
        /** Null once it is not connected any more. */
        @Nullable NetworkService network();

        /** It shows one of the hub's CPUs. */
        boolean isHub();

        /** What that one is at; null for the idle one. */
        @Nullable NetworkJob job();

        /** Opens it again. */
        void back(Player player);
    }

    /** The player's computer says something while such a screen is open. Everything in it is to be checked. */
    void asked(Player player, Open open, Data said, Consumer<Data> tell);

    // ── on the player's computer; places are from the corner of the window ──

    interface Over {
        Kind kind();

        int width();

        int height();

        /** The screen's own corner, and how wide it is. */
        int left();

        int top();

        int wide();

        /** The upper left corner of 16 by 16 for a button of ours, below those AE2 has at the left. */
        SideButtons.Spot free();

        /** What the mouse is on in AE2's list; null for nothing. */
        @Nullable Key under(double x, double y);

        /** The corners of the slots that are not the player's, in their order. */
        List<SideButtons.Spot> slots();

        void ask(Data data);
    }

    void draw(Over over, Canvas to, int mouseX, int mouseY);

    /** Empty while the mouse is on nothing of it. */
    List<Text> hint(Over over, int mouseX, int mouseY);

    /** @param mouse 0 left, 1 right; true keeps it from the screen, as with the others */
    boolean pressed(Over over, double x, double y, int mouse);

    boolean dragged(Over over, double x, double y);

    boolean released(Over over, double x, double y, int mouse);

    /** The key that turns the numbers of slots on and off. */
    void numbers();

    void told(Data data);

    final class Line {
        private static final String BESIDE = "beside";
        /** Null while the mod has none. */
        public static @Nullable Beside all;

        private Line() {
        }

        /** As it goes to a player's computer, with what else goes there. */
        public static Data wrap(Data data) {
            return new Data().put(BESIDE, data);
        }

        /** False when it is something else. */
        public static boolean told(Data wrapped) {
            if (!wrapped.contains(BESIDE))
                return false;
            if (com.lumina.bridge.recipe.Gather.asked(wrapped.getData(BESIDE)))
                return true;
            if (all != null)
                all.told(wrapped.getData(BESIDE));
            return true;
        }
    }
}
