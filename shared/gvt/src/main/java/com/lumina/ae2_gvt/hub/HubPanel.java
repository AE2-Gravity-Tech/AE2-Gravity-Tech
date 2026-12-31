package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;
import com.lumina.twinstar.client.graph.PatternGraphPage;
import com.lumina.twinstar.client.graph.StockRequestPage;
import com.lumina.twinstar.network.GraphDesk;
import com.lumina.twinstar.client.graph.NetworkPage;
import com.lumina.twinstar.network.NetworkDesk;
import com.lumina.twinstar.network.RequestDesk;

import java.math.BigInteger;
import java.util.List;

/** The controller's screen, on the server: the two units, a window over the patterns, and what the hub says of itself. */
public final class HubPanel implements Panel {
    static final int COLUMNS = 9, ROWS = 4;
    /** Names of its slots and of what it tells and is asked. */
    static final String BLACK = "black", WHITE = "white", PATTERNS = "patterns", CAPACITY = "capacity", PARALLEL = "parallel", STATE = "state", STORED = "stored",
            SCROLL = "scroll", MIGRATE = "migrate", GRAPH = "graph", REQUESTS = "requests", UNLIMITED = "∞";
    static final String GUI = "gui.ae2_gvt.twin_star_hub.";

    static final ScreenSpec SCREEN = new ScreenSpec("twin_star_hub", "ae2_gvt:textures/gui/twin_star_hub.png", 195, 233,
            List.of(new ScreenSpec.Slots(BLACK, 11, 23, 1, 1), new ScreenSpec.Slots(WHITE, 98, 23, 1, 1), new ScreenSpec.Slots(PATTERNS, 8, 62, COLUMNS, ROWS)),
            8, 149, machine -> new HubPanel((TwinStarHub) machine), HubView::new);

    /** The network's patterns and what is attached to them; back leads here again. */
    public static final PageSpec PATTERN_GRAPH = new PageSpec("pattern_graph",
            site -> new GraphDesk(() -> ((TwinStarHub) site.world().machine(site.pos())).engine(), player -> player.open(SCREEN, site)), PatternGraphPage::new);

    /** What the network is to have in stock; back leads to {@link #NETWORK}. */
    public static final PageSpec STOCK_REQUESTS = new PageSpec("stock_requests",
            site -> new RequestDesk(() -> ((TwinStarHub) site.world().machine(site.pos())).engine(), player -> network(player, site)), StockRequestPage::new);

    /** What there is to know of the network. */
    public static final PageSpec NETWORK = new PageSpec("network",
            site -> new NetworkDesk(() -> ((TwinStarHub) site.world().machine(site.pos())).engine(), player -> player.open(SCREEN, site), player -> player.open(STOCK_REQUESTS, site)), NetworkPage::new);

    private static void network(Player player, com.lumina.bridge.content.Site site) {
        player.open(NETWORK, site);
    }

    private final TwinStarHub hub;
    private int row;

    private HubPanel(TwinStarHub hub) {
        this.hub = hub;
    }

    @Override
    public ItemSlots slots(String name) {
        return switch (name) {
            case BLACK -> hub.unitSlots().only(UnitSlots.BLACK);
            case WHITE -> hub.unitSlots().only(UnitSlots.WHITE);
            default -> hub.patternSlots().window(row * COLUMNS, COLUMNS * ROWS);
        };
    }

    @Override
    public void show(Data out) {
        out.putString(CAPACITY, text(hub.unitSlots().key(UnitSlots.BLACK), hub.capacity())).putString(PARALLEL, text(hub.unitSlots().key(UnitSlots.WHITE), hub.parallelism()))
                .putString(STATE, hub.state()).putInt(STORED, hub.patterns().size());
    }

    /** Empty without a unit. */
    private static String text(Key unit, BigInteger value) {
        return unit == null ? "" : value == null ? UNLIMITED : value.toString();
    }

    @Override
    public void act(Player player, String what, int value) {
        if (what.equals(SCROLL))
            row = Math.max(0, Math.min(value, HubPatterns.MOST / COLUMNS));
        else if (what.equals(GRAPH))
            player.open(PATTERN_GRAPH, hub.site());
        else if (what.equals(REQUESTS))
            player.open(NETWORK, hub.site());
        else if (what.equals(MIGRATE))
            player.tell(!hub.state().equals(TwinStarHub.RUNNING) ? Text.of(GUI + "migrate.inactive") : Text.of(GUI + "migrate.done", hub.takeAssemblerPatterns()));
    }

    /** A pattern goes behind the last of all 50,000, not only of those to be seen; a unit to its slot. */
    @Override
    public int quickMove(Key key, int count) {
        int in = 0;
        if (Hub.items.isPattern(key))
            while (in < count && hub.patternSlots().hopper.insert(key, 1, false) == 1)
                in++;
        else
            in = hub.units().insert(key, count, false);
        return in;
    }
}
