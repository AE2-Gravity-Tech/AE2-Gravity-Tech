package com.lumina.twinstar.client.graph;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.screen.Window;
import com.lumina.corelib.util.BigAmountFormat;
import com.lumina.twinstar.graph.GraphNode;
import com.lumina.twinstar.graph.NodeKind;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** The words of the nodes: what a setting is called and how its value reads. */
final class GraphText {
    private static final String ROOT = "gui.twinstar.graph.";

    /** Of the page that is open: there is never more than one. */
    private static Window window;

    private GraphText() {
    }

    static void window(Window now) {
        window = now;
    }

    static Window window() {
        return window;
    }

    static String of(String key, Object... args) {
        return window.words(Text.of(ROOT + key, args));
    }

    static String name(NodeKind kind) {
        return of("kind." + kind.id());
    }

    static String tip(NodeKind kind) {
        return of("tip." + kind.id());
    }

    /** The word in front of a setting, "" when it needs none. */
    static String before(NodeKind kind, NodeKind.Field field) {
        String key = ROOT + "before." + kind.id() + "." + field.name();
        return window.hasWords(key) ? window.words(Text.of(key)) : "";
    }

    /** The word behind the last setting. */
    static String after(NodeKind kind) {
        String key = ROOT + "after." + kind.id();
        return window.hasWords(key) ? window.words(Text.of(key)) : "";
    }

    static String choice(NodeKind kind, String choice) {
        return of("choice." + kind.id() + "." + choice);
    }

    static @Nullable Key key(Data in, String name) {
        return in.contains(name) ? window.read(in.getData(name)) : null;
    }

    static String slot(int slot) {
        return slot == NodeKind.PRODUCT ? of("thing.products") : of("slot", slot + 1);
    }

    static String thing(Data thing) {
        String what = thing.getString("what");
        return switch (what) {
            case "slot" -> slot(thing.getInt("slot"));
            case "tag" -> "#" + thing.getString("tag");
            case "item" -> {
                Key key = key(thing, "item");
                yield key == null ? of("choose") : key.displayName();
            }
            default -> of("thing." + (what.isEmpty() ? "inputs" : what));
        };
    }

    static final String[] SIDES = {"up", "front", "left", "down", "back", "right"};

    static String place(Data place) {
        List<String> parts = new ArrayList<>();
        String near = place.getString("near");
        int[] cells = place.getIntArray("cells");
        if (!near.isEmpty()) {
            Key block = key(place, "block");
            parts.add(of("place.near", block == null ? near : block.displayName()));
        } else if (cells.length > 3) {
            parts.add(of("place.many", cells.length / 3));
        } else {
            parts.add(cells.length < 3 ? of("place.machine") : cell(cells[0], cells[1], cells[2]));
        }
        StringBuilder sides = new StringBuilder();
        for (int i = 0; i < SIDES.length; i++)
            if ((place.getInt("faces") & 1 << i) != 0)
                sides.append(sides.isEmpty() ? "" : "/").append(of("side." + SIDES[i]));
        if (!sides.isEmpty())
            parts.add(sides.toString());
        if (place.getInt("gui") > 0)
            parts.add(of("place.gui", place.getInt("gui")));
        return String.join(" · ", parts);
    }

    static String cell(int right, int up, int front) {
        if (right == 0 && up == 0 && front == 0)
            return of("place.machine");
        List<String> parts = new ArrayList<>();
        if (front != 0)
            parts.add(of("side." + (front > 0 ? "front" : "back")) + " " + Math.abs(front));
        if (right != 0)
            parts.add(of("side." + (right > 0 ? "right" : "left")) + " " + Math.abs(right));
        if (up != 0)
            parts.add(of("side." + (up > 0 ? "up" : "down")) + " " + Math.abs(up));
        return String.join(" ", parts);
    }

    /** The settings that count with the others as they are. */
    static boolean shows(GraphNode node, NodeKind.Field field) {
        String f = field.name();
        return switch (node.kind()) {
            case COMPARE -> switch (node.number("source")) {
                case 1 -> !f.equals("item") && !f.equals("name");
                case 2 -> !f.equals("item");
                default -> !f.equals("name");
            };
            case WAIT -> switch (node.number("for")) {
                case 1 -> !f.equals("thing");
                case 2 -> f.equals("for");
                default -> true;
            };
            case RECORD -> !f.equals("n") || node.number("how") != 2;
            default -> true;
        };
    }

    static String amount(NetworkPattern.Stack stack) {
        Key key = stack.key();
        BigInteger amount = BigInteger.valueOf(stack.amount());
        return "×" + BigAmountFormat.shortForm(amount, key.amountPerUnit(), key.unit());
    }
}
