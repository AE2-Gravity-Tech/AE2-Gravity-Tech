package com.lumina.ae2_gvt.tools;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.recipe.Gather;
import com.lumina.bridge.recipe.Workshop;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What a recipe of a player's viewer is as a pattern; the same for the patterns that are made and for the list that is written, and it counts what is left out and why. */
final class ViewerRecipes {
    private static final int MOST_NAMED = 8;

    /** @param in the things that may go into each slot, the usual first, and how many; the same slots added up */
    record Converted(@Nullable String id, Map<List<Key>, Long> in, Map<Key, Long> out) {
        List<Stack> inputs() {
            Map<Key, Long> merged = new LinkedHashMap<>();
            in.forEach((options, n) -> merged.merge(options.get(0), n, Long::sum));
            return stacks(merged);
        }

        List<Stack> outputs() {
            return stacks(out);
        }

        private static List<Stack> stacks(Map<Key, Long> of) {
            List<Stack> all = new ArrayList<>();
            of.forEach((key, n) -> all.add(new Stack(key, n)));
            return all;
        }
    }

    /** By category: made, left out. */
    private final Map<String, int[]> categories = new TreeMap<>();
    private int unknown, trims, special, same, unfit;

    void left(String category, int n) {
        categories.computeIfAbsent(category, c -> new int[2])[1] += n;
    }

    void made(String category) {
        categories.computeIfAbsent(category, c -> new int[2])[0]++;
    }

    void unfit() {
        unfit++;
    }

    /** A recipe that only makes of a thing the same: usually one that clears what is on it. */
    static boolean isSame(List<List<Key>> in, Key made) {
        boolean any = false;
        for (List<Key> slot : in)
            for (Key option : slot) {
                if (!option.sameVariety(made))
                    return false;
                any = true;
            }
        return any;
    }

    /** Null when it makes no pattern; that is counted. */
    @Nullable Converted convert(Gather.Shown r) {
        boolean ours = r.category().startsWith("ae2_gvt");       // whose recipes the game itself does not know
        if (ours && r.category().endsWith("structures")) {
            special++;
            return null;
        }
        switch (ours ? Workshop.Sort.FINE : Tools.game.workshop().sort(r.id())) {
            case UNKNOWN -> {
                unknown++;
                return null;
            }
            case TABLE -> {
                return null;        // made from the server's own
            }
            case TRIM -> {
                trims++;
                return null;
            }
            case SPECIAL -> {
                special++;
                return null;
            }
            default -> {
            }
        }
        Map<List<Key>, Long> in = new LinkedHashMap<>();
        for (List<Stack> slot : r.in()) {
            if (slot.isEmpty()) {       // something AE2 cannot hold
                unfit++;
                return null;
            }
            in.merge(slot.stream().map(Stack::key).distinct().toList(), slot.get(0).amount(), Long::sum);
        }
        Map<Key, Long> out = new LinkedHashMap<>();
        for (List<Stack> slot : r.out())
            if (!slot.isEmpty())        // what AE2 cannot hold goes elsewhere
                out.merge(slot.get(0).key(), slot.get(0).amount(), Long::sum);
        if (in.isEmpty() || out.isEmpty()) {
            unfit++;
            return null;
        }
        if (out.size() == 1 && isSame(List.copyOf(in.keySet()), out.keySet().iterator().next())) {
            same++;
            return null;
        }
        return new Converted(r.id(), in, out);
    }

    /** What was left out, and the largest categories; nothing when no viewer was asked. */
    List<Text> summary() {
        List<Text> out = new ArrayList<>();
        if (categories.isEmpty())
            return out;
        out.add(Tools.of("left_out", unknown, trims, special, same, unfit));
        List<Map.Entry<String, int[]>> all = new ArrayList<>(categories.entrySet());
        all.sort((a, b) -> Integer.compare(b.getValue()[0] + b.getValue()[1], a.getValue()[0] + a.getValue()[1]));
        StringBuilder largest = new StringBuilder(), whole = new StringBuilder();
        for (int i = 0; i < all.size(); i++) {
            String line = all.get(i).getKey() + " " + all.get(i).getValue()[0] + "/" + all.get(i).getValue()[1];
            whole.append("\n  ").append(line);
            if (i < MOST_NAMED)
                largest.append(i == 0 ? "" : ", ").append(line);
        }
        Tools.game.log("Recipes by category of the recipe viewer, made/left out:" + whole);
        out.add(Tools.of("categories", largest.toString(), all.size()));
        return out;
    }
}
