package com.lumina.twinstar.algorithm.planning;

import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.model.InputKind;
import com.lumina.twinstar.algorithm.model.Pattern;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which patterns of a job feed which, and the loops among them. The planner orders each loop on its own and the
 * executor holds back what takes from a loop until the loop has run; both read the same "feeds" from here, so
 * nothing ever waits in a circle.
 */
public final class LoopGroups {
    private LoopGroups() {
    }

    /** In insertion order. A complemented index is a held input. */
    private static final class Users {
        private int[] slots = new int[1];
        private int count;

        void add(int j, boolean consumed) {
            if (count == slots.length)
                slots = Arrays.copyOf(slots, count * 2);
            slots[count++] = consumed ? j : ~j;
        }

        int collect(int source, boolean onlyConsumed, int[] seen, int[] out, int length) {
            for (int i = 0; i < count; i++) {
                int j = slots[i];
                if (onlyConsumed && (j < 0 || j == source))
                    continue;
                if (j < 0)
                    j = ~j;
                if (seen[j] != source + 1) {
                    seen[j] = source + 1;
                    out[length++] = j;
                }
            }
            return length;
        }
    }

    private static boolean uses(InputKind kind) {
        return kind == InputKind.CONSUME || kind == InputKind.TOOL;
    }

    /**
     * For every pattern of the list (by its place in it) the places of those that take from it: they use or need an item
     * it makes, or they use up one it only holds (they may not take it from under it).
     */
    public static int[][] takers(Snapshot snap, int[] patterns) {
        int n = patterns.length;
        Map<Integer, Users> users = new HashMap<>(n);
        for (int j = 0; j < n; j++) {
            Pattern p = snap.pattern(patterns[j]);
            for (int s = 0; s < p.inputCount(); s++) {
                boolean used = uses(p.inputKind(s));
                for (int a = -1; a < p.alternativeCount(s); a++) {
                    int item = a < 0 ? p.inputItem(s) : p.alternative(s, a);
                    users.computeIfAbsent(item, k -> new Users()).add(j, used);
                }
            }
        }
        // Reuse the same scratch space for every row. The source number
        // deduplicates destinations without clearing a set between rows.
        int[] seen = new int[n], out = new int[n], empty = new int[0];
        int[][] next = new int[n][];
        for (int j = 0; j < n; j++) {
            Pattern p = snap.pattern(patterns[j]);
            int length = 0;
            for (int o = 0; o < p.outputCount(); o++) {
                Users list = users.get(p.outputItem(o));
                if (list != null)
                    length = list.collect(j, false, seen, out, length);
            }
            for (int s = 0; s < p.inputCount(); s++) {
                if (uses(p.inputKind(s)))
                    continue;
                Users list = users.get(p.inputItem(s));
                if (list != null)
                    length = list.collect(j, true, seen, out, length);
            }
            next[j] = length == 0 ? empty : Arrays.copyOf(out, length);
        }
        return next;
    }

    /** One strongly connected group of patterns, as places in the list given; a loop needs an order of its own. */
    public record Group(int[] places, boolean loop) {
    }

    /** The groups, every group after all that feed it. */
    public static List<Group> of(Snapshot snap, int[] patterns) {
        int[][] next = takers(snap, patterns);
        int n = patterns.length;
        int[] index = new int[n], low = new int[n], at = new int[n], stack = new int[n], work = new int[n];
        boolean[] on = new boolean[n];
        Arrays.fill(index, -1);
        int counter = 0, top = 0;
        List<Group> found = new ArrayList<>();
        for (int root = 0; root < n; root++) {
            if (index[root] >= 0)
                continue;
            int depth = 0;
            work[depth++] = root;
            index[root] = low[root] = counter++;
            stack[top++] = root;
            on[root] = true;
            while (depth > 0) {
                int v = work[depth - 1];
                if (at[v] < next[v].length) {
                    int u = next[v][at[v]++];
                    if (index[u] < 0) {
                        index[u] = low[u] = counter++;
                        stack[top++] = u;
                        on[u] = true;
                        work[depth++] = u;
                    } else if (on[u]) {
                        low[v] = Math.min(low[v], index[u]);
                    }
                    continue;
                }
                depth--;
                if (depth > 0)
                    low[work[depth - 1]] = Math.min(low[work[depth - 1]], low[v]);
                if (low[v] != index[v])
                    continue;
                int end = top;
                do {
                    on[stack[--top]] = false;
                } while (stack[top] != v);
                int[] members = Arrays.copyOfRange(stack, top, end);
                Arrays.sort(members);
                boolean loop = members.length > 1;
                if (!loop)
                    for (int k : next[v])
                        loop |= k == v;
                found.add(new Group(members, loop));
            }
        }
        Collections.reverse(found);
        return found;
    }
}
