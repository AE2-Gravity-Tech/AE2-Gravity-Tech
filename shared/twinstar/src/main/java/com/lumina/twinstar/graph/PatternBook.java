package com.lumina.twinstar.graph;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * What the network knows about its patterns besides what is on them: the nodes attached to each, and the numbers their
 * record nodes keep. A node (or group) can be attached to any number of patterns; changing it changes it for all of them. A
 * pattern is known by its encoded item, so taking one out and putting it back, or encoding the same again, finds its nodes.
 * Server thread only.
 */
public final class PatternBook {
    public static final int MAX_ATTACHED = 32;
    private static final int MAX_RECORDS = 256;
    private static final int MAX_NAME = 32;

    private final Map<Integer, GraphNode> nodes = new LinkedHashMap<>();
    private final Map<Key, List<Integer>> attached = new HashMap<>();
    private final Map<String, Long> records = new HashMap<>();
    /** Patterns or nodes this server cannot read now (their mod is gone): written back as they were. */
    private final List<Data> unread = new ArrayList<>();
    private int nextId = 1;
    /** Goes up with every change of a node or of what it is attached to. */
    private int revision;
    private final Runnable changed;

    public PatternBook(Runnable changed) {
        this.changed = changed;
    }

    public int revision() {
        return revision;
    }

    public boolean isEmpty() {
        return nodes.isEmpty() && records.isEmpty() && unread.isEmpty();
    }

    /** What is attached to a pattern, in the order it was. */
    public List<GraphNode> of(Key pattern) {
        List<Integer> ids = attached.get(pattern);
        if (ids == null)
            return List.of();
        List<GraphNode> out = new ArrayList<>(ids.size());
        for (int id : ids)
            out.add(nodes.get(id));
        return out;
    }

    public Set<Key> patterns() {
        return attached.keySet();
    }

    /** How many patterns a node is attached to. */
    public int uses(int id) {
        int n = 0;
        for (List<Integer> ids : attached.values())
            if (ids.contains(id))
                n++;
        return n;
    }

    /** Every flow there is: they are the templates a pattern can be given. */
    public List<GraphNode> flows() {
        return nodes.values().stream().filter(n -> n.kind() == NodeKind.FLOW).toList();
    }

    /**
     * Makes {@code now} what is attached to a pattern. One with a number replaces the node of that number wherever it is
     * attached; a new one gets a number. A node no pattern has any more is dropped, but a flow stays as a template.
     */
    public void set(Key pattern, List<GraphNode> now) {
        Set<Integer> ids = new LinkedHashSet<>();
        boolean flow = false;
        for (GraphNode node : now) {
            if (ids.size() >= MAX_ATTACHED || !node.kind().standsAlone() || node.kind() == NodeKind.FLOW && flow)
                continue;       // one flow to a pattern
            flow |= node.kind() == NodeKind.FLOW;
            // a number never given out is no node of this network's
            int id = node.id() > 0 && node.id() < nextId ? node.id() : nextId++;
            nodes.put(id, node.withId(id));
            ids.add(id);
        }
        List<Integer> before = ids.isEmpty() ? attached.remove(pattern) : attached.put(pattern, List.copyOf(ids));
        if (before != null)
            for (int id : before)
                if (nodes.containsKey(id) && nodes.get(id).kind() != NodeKind.FLOW && uses(id) == 0)
                    nodes.remove(id);
        touch();
    }

    /** Takes a template away; one a pattern still has stays. */
    public void dropFlow(int id) {
        if (nodes.containsKey(id) && nodes.get(id).kind() == NodeKind.FLOW && uses(id) == 0) {
            nodes.remove(id);
            touch();
        }
    }

    private void touch() {
        revision++;
        changed.run();
    }

    // ───────────────────────────── records ─────────────────────────────

    public long record(String name) {
        return records.getOrDefault(name, 0L);
    }

    public Map<String, Long> records() {
        return Map.copyOf(records);
    }

    /** What the record nodes of a pattern do once {@code runs} of it are done. */
    public void ran(Key pattern, long runs) {
        List<GraphNode> leaves = new ArrayList<>();
        for (GraphNode root : of(pattern))
            root.leaves(leaves);
        boolean any = false;
        for (GraphNode n : leaves) {
            String name = n.values().getString("name").trim();
            if (n.kind() != NodeKind.RECORD || name.isEmpty())
                continue;
            if (name.length() > MAX_NAME)
                name = name.substring(0, MAX_NAME);
            if (!records.containsKey(name) && records.size() >= MAX_RECORDS)
                continue;
            long by = saturatedProduct(n.amount("n"), runs);
            long value = switch (n.number("how")) {
                case 0 -> record(name) + by < 0 ? Long.MAX_VALUE : record(name) + by;
                case 1 -> Math.max(0, record(name) - by);
                default -> 0;
            };
            if (value == 0)
                records.remove(name);
            else
                records.put(name, value);
            any = true;
        }
        if (any)
            changed.run();
    }

    private static long saturatedProduct(long a, long b) {
        return a != 0 && b > Long.MAX_VALUE / a ? Long.MAX_VALUE : a * b;
    }

    // ───────────────────────────── saving ─────────────────────────────

    /** @param write as {@link com.lumina.bridge.network.Network#writeKey} */
    public Data save(Function<Key, Data> write) {
        Data tag = new Data();
        tag.putInt("next", nextId);
        DataList all = new DataList();
        for (GraphNode n : nodes.values())
            all.add(n.save());
        tag.put("nodes", all);
        DataList links = new DataList();
        attached.forEach((pattern, ids) -> {
            Data t = new Data();
            t.put("pattern", write.apply(pattern));
            t.putIntArray("nodes", ids.stream().mapToInt(Integer::intValue).toArray());
            links.add(t);
        });
        unread.forEach(links::add);
        tag.put("attached", links);
        Data numbers = new Data();
        records.forEach(numbers::putLong);
        tag.put("records", numbers);
        return tag;
    }

    /** @param read as {@link com.lumina.bridge.network.Network#readKey} */
    public void load(@Nullable Data tag, Function<Data, @Nullable Key> read) {
        clear();
        if (tag == null)
            return;
        nextId = Math.max(1, tag.getInt("next"));
        for (Data t : tag.getList("nodes")) {
            GraphNode n = GraphNode.load(t);
            if (n != null && n.id() > 0)
                nodes.put(n.id(), n);
        }
        for (Data t : tag.getList("attached")) {
            Key pattern = read.apply(t.getData("pattern"));
            if (pattern == null || pattern.kind() != Key.Kind.ITEM) {
                unread.add(t);
                continue;
            }
            List<Integer> ids = new ArrayList<>();
            for (int id : t.getIntArray("nodes"))
                if (nodes.containsKey(id))
                    ids.add(id);
            if (!ids.isEmpty())
                attached.put(pattern, List.copyOf(ids));
        }
        Data numbers = tag.getData("records");
        for (String name : numbers.raw().keySet())
            records.put(name, numbers.getLong(name));
    }

    /** The hub left the grid: what it keeps goes with it. */
    public void clear() {
        nodes.clear();
        attached.clear();
        records.clear();
        unread.clear();
        nextId = 1;
        revision++;
    }
}
