package com.lumina.twinstar.client.order;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

/** How the player wants a graph's lines to go, chosen on the graph's bar and kept in {@code config/twinstar-graph.txt}. */
final class GraphStyle {
    private static final Path FILE = Paths.get("config", "twinstar-graph.txt");
    private static GraphLayout.Style style;

    private GraphStyle() {
    }

    static GraphLayout.Style get() {
        if (style == null) {
            style = GraphLayout.Style.LABELS;
            try {
                style = GraphLayout.Style.valueOf(new String(Files.readAllBytes(FILE), StandardCharsets.UTF_8).trim().toUpperCase(Locale.ROOT));
            } catch (IOException | IllegalArgumentException nothingChosen) {
                // the standard one
            }
        }
        return style;
    }

    static void next() {
        GraphLayout.Style[] all = GraphLayout.Style.values();
        style = all[(get().ordinal() + 1) % all.length];
        try {
            Files.createDirectories(FILE.getParent());
            Files.write(FILE, style.name().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
        } catch (IOException notKept) {
            // it holds until the game ends
        }
    }

    static String name(Kit kit) {
        return kit.say("graph.style." + get().name().toLowerCase(Locale.ROOT));
    }
}
