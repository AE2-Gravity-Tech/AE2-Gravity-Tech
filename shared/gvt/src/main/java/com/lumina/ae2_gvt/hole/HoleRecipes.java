package com.lumina.ae2_gvt.hole;

import com.lumina.bridge.Platform;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** What holes and explosions make, from the data files: the kinds "hole_conversion" and "explosion". */
public final class HoleRecipes {
    private static Platform platform;
    private static List<Data> readFrom = List.of(), readFromToo = List.of();
    private static List<Conversion> conversions = List.of();
    private static List<Collapse> collapses = List.of();

    private HoleRecipes() {
    }

    public static void start(Platform platform) {
        HoleRecipes.platform = platform;
    }

    /** So many of an item, or of any of a group. */
    public record Part(String name, int count) {
        static Part read(Data in) {
            return new Part(in.contains("tag") ? "#" + in.getString("tag") : in.getString("item"), Math.max(1, in.getInt("count")));
        }

        boolean is(Key key) {
            return platform.items().matches(key, name);
        }
    }

    public record Made(Key key, int count) {
        /** Null when there is no such item in this game. */
        static @Nullable Made read(Data in) {
            Key key = platform.items().named(in.getString("id"));
            return key == null ? null : new Made(key, Math.max(1, in.getInt("count")));
        }
    }

    /** What touches a hole of that colour turns into something, and is not eaten. */
    public record Conversion(boolean black, boolean white, Part from, Made to) {
    }

    /**
     * Items that lie together in an explosion.
     *
     * @param center what the others lie round, within {@code radius}
     * @param block  put where that lay; empty for none
     * @param repeat as often as there is enough for
     * @param spares "all" (nothing else is hurt), "items" or "none"
     */
    public record Collapse(Part center, List<Part> parts, List<Made> results, String block, double radius, boolean repeat, String spares, int priority) {
    }

    /** One of them for those who only show it. */
    public record Shown(String id, boolean blast, boolean white, List<List<com.lumina.bridge.network.NetworkPattern.Stack>> in, List<com.lumina.bridge.network.NetworkPattern.Stack> out) {
    }

    private static List<com.lumina.bridge.network.NetworkPattern.Stack> options(Part part) {
        List<com.lumina.bridge.network.NetworkPattern.Stack> out = new ArrayList<>();
        platform.items().all(part.name).forEach(key -> out.add(new com.lumina.bridge.network.NetworkPattern.Stack(key, part.count)));
        return out;
    }

    public static List<Shown> shown() {
        List<Shown> out = new ArrayList<>();
        for (Conversion each : conversions())
            out.add(new Shown("hole_" + out.size(), false, each.white && !each.black, List.of(options(each.from)), List.of(new com.lumina.bridge.network.NetworkPattern.Stack(each.to.key, each.to.count))));
        for (Collapse each : collapses()) {
            List<List<com.lumina.bridge.network.NetworkPattern.Stack>> in = new ArrayList<>();
            in.add(options(each.center));
            each.parts.forEach(part -> in.add(options(part)));
            List<com.lumina.bridge.network.NetworkPattern.Stack> made = new ArrayList<>();
            each.results.forEach(result -> made.add(new com.lumina.bridge.network.NetworkPattern.Stack(result.key, result.count)));
            Key block = each.block.isEmpty() ? null : platform.items().named(each.block);
            if (block != null)
                made.add(new com.lumina.bridge.network.NetworkPattern.Stack(block, 1));
            out.add(new Shown("blast_" + out.size(), true, false, in, made));
        }
        return out;
    }

    static synchronized List<Conversion> conversions() {
        List<Data> now = platform.recipes("hole_conversion");
        if (now != readFrom) {
            List<Conversion> out = new ArrayList<>();
            for (Data each : now) {
                String hole = each.getString("hole");
                Made made = Made.read(each.getData("result"));
                if (made != null)
                    out.add(new Conversion(!hole.equals("white"), !hole.equals("black"), Part.read(each.getData("ingredient")), made));
            }
            conversions = out;
            readFrom = now;
        }
        return conversions;
    }

    /** What is tried first comes first. */
    static synchronized List<Collapse> collapses() {
        List<Data> now = platform.recipes("explosion");
        if (now != readFromToo) {
            List<Collapse> out = new ArrayList<>();
            for (Data each : now) {
                List<Part> parts = new ArrayList<>();
                for (Data part : each.getList("ingredients"))
                    parts.add(Part.read(part));
                List<Made> results = new ArrayList<>();
                for (Data result : each.getList("results")) {
                    Made made = Made.read(result);
                    if (made != null)
                        results.add(made);
                }
                String spares = each.getString("shield").toLowerCase(Locale.ROOT);
                out.add(new Collapse(Part.read(each.getData("center")), parts, results, each.getString("block"), each.contains("radius") ? each.getDouble("radius") : 1.5,
                        each.getBoolean("repeat"), spares, each.getInt("priority")));
            }
            out.sort(Comparator.comparingInt(Collapse::priority).reversed());
            collapses = out;
            readFromToo = now;
        }
        return collapses;
    }
}
