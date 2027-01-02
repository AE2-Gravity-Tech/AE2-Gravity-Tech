package com.lumina.ae2_gvt.terminal;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.hub.HubPanel;
import com.lumina.bridge.content.ItemSpec;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Terminal;
import com.lumina.bridge.content.TerminalSite;
import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.twinstar.graph.GraphNode;
import com.lumina.twinstar.graph.NodeKind;
import com.lumina.twinstar.graph.PatternBook;
import com.lumina.twinstar.network.GraphDesk;
import com.lumina.twinstar.network.NetworkDesk;
import com.lumina.twinstar.network.RequestDesk;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Twin-Star Pattern Terminal: AE2's pattern terminal with a place for the machine a pattern is for. What is written goes straight into the
 * network's hub, and the machine is attached to it as a node: the pattern itself says only what goes in and comes out. With a workstation in that
 * place the pattern is the game's own recipe, which the hub makes itself.
 */
public final class PatternTerminal implements Terminal {
    static final String MACHINE = "machine", GRAPH = "graph", REQUESTS = "requests", MARK = "mark";
    /** The product of a pattern that is done as soon as its materials are in the machine. */
    public static final String MARKER = "dispatch_marker";
    /** {@link #act} on the machine: what the mouse holds, or nothing. */
    static final int HELD = 0, NONE = 1;
    private static final String SAID = "message.ae2_gvt.pattern_terminal.";

    private final TerminalSite site;

    private PatternTerminal(TerminalSite site) {
        this.site = site;
    }

    public static void register(Registrar registrar) {
        registrar.item(ItemSpec.mark(MARKER, GravityTech.ID, "minecraft:chest"));
        for (boolean wireless : new boolean[]{false, true})
            registrar.terminal(new TerminalSpec((wireless ? "wireless_" : "") + "twin_star_pattern_terminal", GravityTech.ID, wireless, PatternTerminal::new, TerminalView::new));
    }

    /** What is laid out as a product is a mark, and so is all the rest. */
    private boolean isMarked() {
        boolean any = false;
        for (NetworkPattern.Stack product : site.products()) {
            if (product != null && !Hub.items.isMark(product.key()))
                return false;
            any |= product != null;
        }
        return any;
    }

    /** All products into marks that remember them; from marks back to those. */
    private void mark(Player player) {
        boolean back = isMarked();
        List<NetworkPattern.@Nullable Stack> now = new ArrayList<>();
        boolean any = false;
        for (NetworkPattern.Stack product : site.products()) {
            any |= product != null;
            Key key = product == null ? null : back ? Hub.items.origin(product.key()) : Hub.items.isMark(product.key()) ? product.key()
                    : Hub.items.mark(GravityTech.ID + ":" + MARKER, product.key());
            now.add(product == null || key == null ? product : new NetworkPattern.Stack(key, product.amount()));
        }
        if (any)
            site.products(now);
        else
            player.hint(Text.of(SAID + "no_products"));
    }

    private @Nullable NetworkEngine network() {
        return site.service() instanceof NetworkEngine engine ? engine : null;
    }

    private @Nullable Key machine() {
        return site.data().contains(MACHINE) ? Hub.items.read(site.data().getData(MACHINE)) : null;
    }

    private void machine(@Nullable Key machine) {
        site.remember(machine == null ? new Data() : new Data().put(MACHINE, Hub.items.write(machine)));
    }

    /** Null without a hub that works. */
    private @Nullable NetworkEngine engine() {
        return site.service() instanceof NetworkEngine engine && engine.hasHub() ? engine : null;
    }

    @Override
    public void show(Data out) {
        if (site.data().contains(MACHINE))
            out.put(MACHINE, site.data().getData(MACHINE));
        out.putBoolean(MARK, isMarked());
    }

    @Override
    public void act(Player player, String what, int value) {
        if (what.equals(MACHINE))
            machine(value == HELD ? player.holding() : null);
        else if (what.equals(GRAPH))
            site.open(player, HubPanel.PATTERN_GRAPH, new GraphDesk(this::network, site::open));
        else if (what.equals(REQUESTS))
            network(player);
        else if (what.equals(MARK))
            mark(player);
    }

    /** What there is to know of the network; the page of what is to be in stock leads back to it. */
    private void network(Player player) {
        site.open(player, HubPanel.NETWORK, new NetworkDesk(this::network, site::open, who -> site.open(who, HubPanel.STOCK_REQUESTS, new RequestDesk(this::network, this::network)),
                (who, what) -> HubPanel.order(who, what, this::network, this::network)));
    }

    @Override
    public Writing write(Player player, List<NetworkPattern.@Nullable Stack> in, List<NetworkPattern.Stack> out) {
        Key machine = machine();
        if (machine == null || !site.isWorkstation(machine))
            return Writing.PLAIN;
        Key recipe = site.recipe(machine, in, out);
        if (recipe == null) {
            player.hint(Text.of(SAID + "not_recipe", machine));
            return Writing.REFUSED;
        }
        return new Writing(false, recipe);
    }

    @Override
    public boolean written(Player player, Key pattern) {
        Key machine = machine();
        if (machine == null) {      // for a pattern provider at the machine
            player.hint(Text.of(SAID + "no_machine"));
            return false;
        }
        NetworkEngine engine = engine();
        if (engine == null) {
            player.hint(Text.of(SAID + "no_hub"));
            return false;
        }
        boolean attached = !site.isWorkstation(machine) && attach(engine, pattern, machine);
        NetworkEngine.Stored stored = engine.store(pattern);
        player.hint(switch (stored) {
            case DONE -> Text.of(SAID + "stored");
            case ALREADY_THERE -> attached ? Text.of(SAID + "changed", machine) : Text.of(SAID + "same");
            case NO_ROOM -> Text.of(SAID + "full");
        });
        return stored == NetworkEngine.Stored.DONE;
    }

    @Override
    public void unwritten(Player player, boolean empty) {
        player.hint(Text.of(SAID + (empty ? "empty" : "no_blank")));
    }

    /** False when the pattern is for that machine already. What else is attached to it stays. */
    private static boolean attach(NetworkEngine engine, Key pattern, Key machine) {
        PatternBook book = engine.patternBook();
        List<GraphNode> now = new ArrayList<>(book.of(pattern));
        if (now.stream().anyMatch(root -> root.any(n -> n.kind() == NodeKind.MACHINE && machine.equals(n.key("item", engine::read)))))
            return false;
        now.removeIf(root -> root.kind() == NodeKind.MACHINE);
        now.add(0, GraphNode.of(NodeKind.MACHINE).with("item", engine.write(machine)));
        book.set(pattern, now);
        return true;
    }

    /** Its machine comes with it, to be changed or written again. */
    @Override
    public void put(Key pattern) {
        Key machine = site.workstationOf(pattern);
        NetworkEngine engine = engine();
        if (machine == null && engine != null) {
            List<GraphNode> leaves = new ArrayList<>();
            engine.patternBook().of(pattern).forEach(root -> root.leaves(leaves));
            for (GraphNode n : leaves)
                if (n.kind() == NodeKind.MACHINE)
                    machine = n.key("item", engine::read);
        }
        machine(machine);
    }
}
