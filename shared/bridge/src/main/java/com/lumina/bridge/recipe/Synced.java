package com.lumina.bridge.recipe;

import com.lumina.bridge.data.Data;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** What a server tells each player who comes, before their recipe viewer reads recipes. */
public final class Synced {
    private record Part(Supplier<Data> tell, Consumer<Data> told) {
    }

    private static final Map<String, Part> PARTS = new LinkedHashMap<>();
    private static final Map<String, Supplier<java.util.List<Data>>> LISTS = new LinkedHashMap<>();
    private static final Map<String, Consumer<Data>> HEARD = new LinkedHashMap<>();

    private Synced() {
    }

    /** While the game starts, on both sides. */
    public static void add(String name, Supplier<Data> tell, Consumer<Data> told) {
        PARTS.put(name, new Part(tell, told));
    }

    private static final int AT_ONCE = 200;

    /** One that may be long: it is told in pieces, and heard once all of it is there. */
    public static void addList(String name, Supplier<java.util.List<Data>> tell, Consumer<java.util.List<Data>> told) {
        java.util.List<Data> heard = new java.util.ArrayList<>();
        LISTS.put(name, tell);
        HEARD.put(name, said -> {
            if (said == null || said.getBoolean("first"))
                heard.clear();
            if (said != null)
                said.getList("list").forEach(heard::add);
            if (said == null || said.getBoolean("last"))
                told.accept(said == null ? null : java.util.List.copyOf(heard));
        });
    }

    /** On the server: what to send, in this order. */
    public static java.util.List<Data> messages() {
        java.util.List<Data> out = new java.util.ArrayList<>();
        PARTS.forEach((name, part) -> out.add(new Data().put(name, part.tell.get())));
        LISTS.forEach((name, tell) -> {
            java.util.List<Data> all = tell.get();
            for (int from = 0; from == 0 || from < all.size(); from += AT_ONCE) {
                com.lumina.bridge.data.DataList list = new com.lumina.bridge.data.DataList();
                all.subList(from, Math.min(all.size(), from + AT_ONCE)).forEach(list::add);
                out.add(new Data().put(name, new Data().put("list", list).putBoolean("first", from == 0).putBoolean("last", from + AT_ONCE >= all.size())));
            }
        });
        return out;
    }

    /** On the player's computer; null when they leave. */
    public static void told(@Nullable Data all) {
        PARTS.forEach((name, part) -> {
            if (all == null || all.contains(name))
                part.told.accept(all == null ? new Data() : all.getData(name));
        });
        HEARD.forEach((name, heard) -> {
            if (all == null || all.contains(name))
                heard.accept(all == null ? null : all.getData(name));
        });
    }
}
