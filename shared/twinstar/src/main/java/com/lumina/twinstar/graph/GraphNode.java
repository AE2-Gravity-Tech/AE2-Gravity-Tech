package com.lumina.twinstar.graph;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * One node attached to patterns, or a group of them with what is in it. It says one thing about how a pattern is used;
 * what it takes and makes stays on the pattern. Never changed: an edit makes another node.
 *
 * @param id     its number in the network's {@link PatternBook} for a node attached by itself, {@link #NEW} until it has one;
 *               0 inside a group
 * @param values its settings, by the names of {@link NodeKind}
 */
public record GraphNode(int id, NodeKind kind, Data values, List<GraphNode> kids) {
    public static final int NEW = -1;
    private static final int MAX_DEPTH = 4;
    static final int MAX_KIDS = 64;

    public GraphNode {
        kids = kids.stream().map(k -> k.id == 0 ? k : k.withId(0)).toList();
    }

    public static GraphNode of(NodeKind kind) {
        return new GraphNode(NEW, kind, kind.defaults(), List.of());
    }

    public GraphNode withId(int id) {
        return new GraphNode(id, kind, values, kids);
    }

    public GraphNode withKids(List<GraphNode> kids) {
        return new GraphNode(id, kind, values, kids);
    }

    /** The node with one setting changed: to a number, text, yes or no, or more of them. */
    public GraphNode with(String name, Object value) {
        Data changed = copy(values);
        if (value instanceof Data d)
            changed.put(name, d);
        else if (value instanceof String s)
            changed.putString(name, s);
        else if (value instanceof Boolean b)
            changed.putBoolean(name, b);
        else
            changed.putLong(name, ((Number) value).longValue());
        return new GraphNode(id, kind, changed, kids);
    }

    /** This node or anything in it. */
    public boolean any(Predicate<GraphNode> test) {
        return test.test(this) || kids.stream().anyMatch(k -> k.any(test));
    }

    /** Every node that is no group, in order. */
    public void leaves(List<GraphNode> into) {
        if (!kind.isGroup())
            into.add(this);
        for (GraphNode k : kids)
            k.leaves(into);
    }

    /** Only the hub does what it says, so a pattern with it belongs in the hub. */
    public boolean needsHub() {
        return any(n -> n.kind == NodeKind.FLOW || n.kind.category == NodeKind.Category.ACTION || n.kind.category == NodeKind.Category.MACHINE);
    }

    public int number(String name) {
        return values.getInt(name);
    }

    public long amount(String name) {
        return Math.max(0, values.getLong(name));
    }

    /** @param read as {@link com.lumina.bridge.network.Network#readKey} */
    public @Nullable Key key(String name, Function<Data, @Nullable Key> read) {
        return values.contains(name) ? read.apply(values.getData(name)) : null;
    }

    /** Another with the same in it, so that no change of one reaches the other. */
    public static Data copy(Data from) {
        Data to = new Data();
        from.raw().forEach((name, value) -> put(to, name, value instanceof Data d ? copy(d) : value));
        return to;
    }

    private static void put(Data to, String name, Object value) {
        if (value instanceof Data d)
            to.put(name, d);
        else if (value instanceof DataList l)
            to.put(name, l);
        else if (value instanceof int[] a)
            to.putIntArray(name, a);
        else if (value instanceof String s)
            to.putString(name, s);
        else if (value instanceof Long n)
            to.putLong(name, n);
        else if (value instanceof Double n)
            to.putDouble(name, n);
        else if (value instanceof Byte n)
            to.putBoolean(name, n != 0);
        else
            to.putInt(name, ((Number) value).intValue());
    }

    /** The same without these. */
    public static Data without(Data from, String... names) {
        Data to = new Data();
        Data all = copy(from);
        List<String> gone = List.of(names);
        all.raw().forEach((name, value) -> {
            if (!gone.contains(name))
                put(to, name, value);
        });
        return to;
    }

    public Data save() {
        Data t = new Data();
        t.putInt("id", id);
        t.putString("kind", kind.id());
        if (values.size() > 0)
            t.put("values", copy(values));
        if (!kids.isEmpty()) {
            DataList l = new DataList();
            for (GraphNode k : kids)
                l.add(k.save());
            t.put("kids", l);
        }
        return t;
    }

    /** The node a tag holds; null when it is of a kind this version does not have. */
    public static @Nullable GraphNode load(Data t) {
        return load(t, 0);
    }

    private static @Nullable GraphNode load(Data t, int depth) {
        NodeKind kind = NodeKind.byId(t.getString("kind"));
        if (kind == null || depth > MAX_DEPTH)
            return null;
        List<GraphNode> kids = new ArrayList<>();
        if (kind.isGroup())
            for (Data k : t.getList("kids")) {
                GraphNode kid = kids.size() < MAX_KIDS ? load(k, depth + 1) : null;
                if (kid != null && kind.takes(kid.kind))
                    kids.add(kid.withId(0));
            }
        return new GraphNode(t.getInt("id"), kind, copy(t.getData("values")), kids);
    }
}
