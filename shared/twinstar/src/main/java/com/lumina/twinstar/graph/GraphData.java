package com.lumina.twinstar.graph;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * What the pattern graph's page and its desk say to each other. An edit sends all that is to be attached to one pattern, and is answered with how
 * the pattern stands then.
 */
public final class GraphData {
    /** Products a list is asked for by. */
    public static final int MAX_KEYS = 64;

    private GraphData() {
    }

    // ── from the page ──

    /**
     * One of three: a list ({@code number} above 0) of the patterns that make any of the products; one pattern to be shown; or neither, to go back.
     *
     * @param attached when not null, what is to be attached to the pattern from now on
     * @param dropFlow the number of a template to delete, 0 for none
     */
    public record Asked(int number, List<Key> products, @Nullable Key pattern, @Nullable List<GraphNode> attached, int dropFlow) {
        public Data save(Function<Key, Data> write) {
            Data out = new Data().putInt("number", number).put("products", keys(products, write)).putInt("dropFlow", dropFlow);
            if (pattern != null)
                out.put("pattern", write.apply(pattern));
            if (attached != null)
                out.put("attached", nodes(attached));
            return out;
        }

        public static Asked read(Data in, Function<Data, @Nullable Key> read) {
            List<Key> products = new ArrayList<>();
            for (Data key : in.getList("products")) {
                Key k = products.size() < MAX_KEYS ? read.apply(key) : null;
                if (k != null)
                    products.add(k);
            }
            return new Asked(in.getInt("number"), products, in.contains("pattern") ? read.apply(in.getData("pattern")) : null,
                    in.contains("attached") ? nodes(in.getList("attached")) : null, in.getInt("dropFlow"));
        }
    }

    public static Asked list(int number, List<Key> products) {
        return new Asked(number, products, null, null, 0);
    }

    public static Asked show(Key pattern, @Nullable List<GraphNode> attached, int dropFlow) {
        return new Asked(0, List.of(), pattern, attached, dropFlow);
    }

    public static Asked back() {
        return new Asked(0, List.of(), null, null, 0);
    }

    // ── from the desk ──

    /** A pattern as the page draws it. {@code machine}: the one on its item, if any. */
    public record Card(Key definition, List<Stack> inputs, List<Stack> outputs, @Nullable Key machine, int nodes, boolean inHub, boolean needsHub) {
        private Data save(Function<Key, Data> write) {
            Data out = new Data().put("pattern", write.apply(definition)).put("in", stacks(inputs, write)).put("out", stacks(outputs, write)).putInt("nodes", nodes)
                    .putBoolean("inHub", inHub).putBoolean("needsHub", needsHub);
            return machine == null ? out : out.put("machine", write.apply(machine));
        }

        private static @Nullable Card read(Data in, Function<Data, @Nullable Key> read) {
            Key definition = read.apply(in.getData("pattern"));
            return definition == null ? null : new Card(definition, stacks(in.getList("in"), read), stacks(in.getList("out"), read),
                    in.contains("machine") ? read.apply(in.getData("machine")) : null, in.getInt("nodes"), in.getBoolean("inHub"), in.getBoolean("needsHub"));
        }
    }

    public record Listed(int number, boolean hasHub, List<Card> cards) {
    }

    /**
     * A pattern with its neighbours and what is attached to it. {@code centre} is null when the pattern is not on the network any more.
     *
     * @param uses per attached node, how many patterns have it
     */
    public record View(Key pattern, @Nullable Card centre, List<Card> before, List<Card> after, List<GraphNode> attached, int[] uses, List<GraphNode> flows) {
    }

    /** What the desk says at one time; null for what it does not say. {@code products}: all that some pattern makes. */
    public record Answer(@Nullable Collection<Key> products, @Nullable Listed listed, @Nullable View view) {
        public Data save(Function<Key, Data> write) {
            Data out = new Data();
            if (products != null)
                out.put("products", keys(products, write));
            if (listed != null)
                out.put("list", new Data().putInt("number", listed.number).putBoolean("hasHub", listed.hasHub).put("cards", cards(listed.cards, write)));
            if (view != null) {
                Data v = new Data().put("pattern", write.apply(view.pattern)).put("before", cards(view.before, write)).put("after", cards(view.after, write))
                        .put("attached", nodes(view.attached)).putIntArray("uses", view.uses).put("flows", nodes(view.flows));
                if (view.centre != null)
                    v.put("centre", view.centre.save(write));
                out.put("view", v);
            }
            return out;
        }

        public static Answer read(Data in, Function<Data, @Nullable Key> read) {
            List<Key> products = null;
            if (in.contains("products")) {
                products = new ArrayList<>();
                for (Data key : in.getList("products"))
                    products.add(read.apply(key));
                products.removeIf(Objects::isNull);
            }
            Data list = in.getData("list"), v = in.getData("view");
            Key pattern = v.contains("pattern") ? read.apply(v.getData("pattern")) : null;
            return new Answer(products, in.contains("list") ? new Listed(list.getInt("number"), list.getBoolean("hasHub"), cards(list.getList("cards"), read)) : null,
                    pattern == null ? null : new View(pattern, v.contains("centre") ? Card.read(v.getData("centre"), read) : null, cards(v.getList("before"), read),
                            cards(v.getList("after"), read), nodes(v.getList("attached")), v.getIntArray("uses"), nodes(v.getList("flows"))));
        }
    }

    // ── lists ──

    private static DataList keys(Collection<Key> keys, Function<Key, Data> write) {
        DataList out = new DataList();
        keys.forEach(k -> out.add(write.apply(k)));
        return out;
    }

    private static DataList stacks(List<Stack> stacks, Function<Key, Data> write) {
        DataList out = new DataList();
        stacks.forEach(s -> out.add(new Data().put("key", write.apply(s.key())).putLong("amount", s.amount())));
        return out;
    }

    private static List<Stack> stacks(DataList in, Function<Data, @Nullable Key> read) {
        List<Stack> out = new ArrayList<>();
        for (Data s : in) {
            Key key = read.apply(s.getData("key"));
            if (key != null)
                out.add(new Stack(key, s.getLong("amount")));
        }
        return out;
    }

    private static DataList cards(List<Card> cards, Function<Key, Data> write) {
        DataList out = new DataList();
        cards.forEach(c -> out.add(c.save(write)));
        return out;
    }

    private static List<Card> cards(DataList in, Function<Data, @Nullable Key> read) {
        List<Card> out = new ArrayList<>();
        for (Data c : in) {
            Card card = Card.read(c, read);
            if (card != null)
                out.add(card);
        }
        return out;
    }

    private static DataList nodes(List<GraphNode> nodes) {
        DataList out = new DataList();
        nodes.forEach(n -> out.add(n.save()));
        return out;
    }

    private static List<GraphNode> nodes(DataList in) {
        List<GraphNode> out = new ArrayList<>();
        for (Data n : in) {
            GraphNode node = GraphNode.load(n);
            if (node != null)
                out.add(node);
        }
        return out;
    }
}
