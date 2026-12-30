package com.lumina.twinstar.network;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.screen.Desk;
import com.lumina.twinstar.api.PatternMachines;
import com.lumina.twinstar.graph.GraphData;
import com.lumina.twinstar.graph.GraphData.Card;
import com.lumina.twinstar.graph.GraphNode;
import com.lumina.twinstar.graph.PatternBook;
import com.lumina.twinstar.network.NetworkEngine.Seen;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The pattern graph's side on the server: answers for one network. */
public final class GraphDesk implements Desk {
    /** Patterns in one list, and on each side of the pattern in the middle. */
    private static final int MAX_LISTED = 120, MAX_BESIDE = 24;

    private final Supplier<@Nullable NetworkEngine> network;
    private final Consumer<Player> back;
    private Player player;
    private Consumer<Data> tell;
    /** the page has been told what there is */
    private boolean told;

    /**
     * @param network asked each time: networks change while a page is open
     * @param back    opens again what the page was opened from
     */
    public GraphDesk(Supplier<@Nullable NetworkEngine> network, Consumer<Player> back) {
        this.network = network;
        this.back = back;
    }

    @Override
    public void opened(Player player, Consumer<Data> tell) {
        this.player = player;
        this.tell = tell;
        NetworkEngine engine = engine();
        if (engine != null)
            products(engine);
    }

    /** At once, or when the hub begins to work while the page is open. */
    private void products(NetworkEngine engine) {
        told = true;
        answer(engine, new GraphData.Answer(engine.products(), null, null));
    }

    /** Null without a working hub: what is attached is kept there. */
    private @Nullable NetworkEngine engine() {
        NetworkEngine engine = network.get();
        return engine != null && engine.hasHub() ? engine : null;
    }

    private void answer(NetworkEngine engine, GraphData.Answer answer) {
        tell.accept(answer.save(engine::write));
    }

    @Override
    public void told(Data said) {
        NetworkEngine engine = engine();
        if (engine == null) {
            // the names of things need a network; without one there is only this to say
            int number = said.getInt("number");
            if (number > 0)
                tell.accept(new GraphData.Answer(null, new GraphData.Listed(number, false, List.of()), null).save(key -> new Data()));
            else if (!said.contains("pattern"))
                back.accept(player);
            return;
        }
        if (!told)
            products(engine);
        GraphData.Asked asked = GraphData.Asked.read(said, engine::read);
        if (asked.number() > 0)
            answer(engine, new GraphData.Answer(null, list(engine, asked), null));
        else if (asked.pattern() != null)
            answer(engine, new GraphData.Answer(null, null, view(engine, asked)));
        else if (!said.contains("pattern"))
            back.accept(player);
    }

    /** Without a product: the patterns that have nodes. */
    private static GraphData.Listed list(NetworkEngine engine, GraphData.Asked asked) {
        Set<Seen> found = new LinkedHashSet<>();
        if (asked.products().isEmpty())
            engine.patterns().stream().filter(p -> !p.nodes().isEmpty()).forEach(found::add);
        for (Key product : asked.products())
            found.addAll(engine.making(product));
        return new GraphData.Listed(asked.number(), true, cards(found, MAX_LISTED));
    }

    private static GraphData.View view(NetworkEngine engine, GraphData.Asked asked) {
        PatternBook book = engine.patternBook();
        if (engine.pattern(asked.pattern()) != null) {
            if (asked.attached() != null)
                book.set(asked.pattern(), asked.attached());
            if (asked.dropFlow() > 0)
                book.dropFlow(asked.dropFlow());
        }
        Seen middle = engine.pattern(asked.pattern());
        if (middle == null)
            return new GraphData.View(asked.pattern(), null, List.of(), List.of(), List.of(), new int[0], book.flows());
        Set<Seen> before = new LinkedHashSet<>(), after = new LinkedHashSet<>();
        for (NetworkPattern.Stack in : middle.pattern().slots())
            before.addAll(engine.making(in.key()));
        for (NetworkPattern.Stack out : middle.pattern().outputs())
            after.addAll(engine.using(out.key()));
        before.remove(middle);
        after.remove(middle);
        List<GraphNode> attached = book.of(asked.pattern());
        return new GraphData.View(asked.pattern(), card(middle), cards(before, MAX_BESIDE), cards(after, MAX_BESIDE), attached,
                attached.stream().mapToInt(n -> book.uses(n.id())).toArray(), book.flows());
    }

    private static List<Card> cards(Collection<Seen> patterns, int most) {
        return patterns.stream().limit(most).map(GraphDesk::card).toList();
    }

    private static Card card(Seen seen) {
        List<GraphNode> leaves = new ArrayList<>();
        seen.nodes().forEach(n -> n.leaves(leaves));
        return new Card(seen.item(), seen.pattern().slots(), seen.pattern().outputs(), PatternMachines.of(seen.item()), leaves.size(), seen.inHub(),
                seen.nodes().stream().anyMatch(GraphNode::needsHub));
    }
}
