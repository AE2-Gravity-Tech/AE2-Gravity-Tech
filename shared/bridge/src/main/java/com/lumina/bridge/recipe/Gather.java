package com.lumina.bridge.recipe;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Brings what a player's recipe viewer shows to the server: the server asks, the player's computer answers with a few recipes at a time. Only the player that was asked can
 * answer, and one that stays silent for two minutes has failed.
 */
public final class Gather {
    private static final String ASKED = "gather", GATHERED = "gathered", LAST = "last", ERROR = "error", ALL = "all", SKIPPED = "skipped", ID = "id", CATEGORY = "category", IN = "in", OUT = "out",
            OPTIONS = "options", KEY = "key", AMOUNT = "amount";
    private static final long SILENT_NANOS = 120_000_000_000L, TICK_NANOS = 8_000_000L;
    private static final int BATCH = 16;
    public static final int MOST_OPTIONS = 32;

    /**
     * A recipe as the viewer shows it: for each slot what it goes through, with the amounts. An empty slot has something AE2 cannot hold.
     *
     * @param id null when the viewer does not know it
     */
    public record Shown(@Nullable String id, String category, List<List<Stack>> in, List<List<Stack>> out) {
    }

    /** What happens with the answer; on the server's thread. */
    public interface Receiver {
        void recipes(List<Shown> some);

        /** @param skipped left out by the player's computer, by category */
        void done(Map<String, Integer> skipped);

        void failed(Text why);
    }

    /** A viewer's recipes, one after the other. On a player's computer. */
    public interface Walk {
        /** At most one recipe; false when there is nothing more. */
        boolean step(Consumer<Shown> to, Map<String, Integer> skipped);
    }

    private Gather() {
    }

    // ── on the server ──

    private static final class Pending {
        final UUID player;
        final Receiver receiver;
        long heard = System.nanoTime();

        Pending(UUID player, Receiver receiver) {
            this.player = player;
            this.receiver = receiver;
        }
    }

    private static final Map<Integer, Pending> PENDING = new HashMap<>();
    private static int next = 1;

    public static void ask(Player player, Receiver receiver) {
        int id = next++;
        PENDING.put(id, new Pending(player.id(), receiver));
        player.beside(new Data().putInt(ASKED, id));
    }

    /** False when a player said something else. */
    public static boolean arrived(UUID from, Data said, Function<Data, @Nullable Key> read) {
        if (!said.contains(GATHERED))
            return false;
        Pending p = PENDING.get(said.getInt(GATHERED));
        if (p == null || !p.player.equals(from))
            return true;        // not asked, or not this player
        p.heard = System.nanoTime();
        if (said.contains(ERROR)) {
            PENDING.remove(said.getInt(GATHERED));
            p.receiver.failed(Text.of(said.getString(ERROR)));
            return true;
        }
        List<Shown> out = new ArrayList<>();
        for (Data each : said.getList(ALL))
            out.add(new Shown(each.contains(ID) ? each.getString(ID) : null, each.getString(CATEGORY), slots(each.getList(IN), read), slots(each.getList(OUT), read)));
        p.receiver.recipes(out);
        if (said.getBoolean(LAST)) {
            PENDING.remove(said.getInt(GATHERED));
            Map<String, Integer> skipped = new LinkedHashMap<>();
            Data by = said.getData(SKIPPED);
            by.raw().keySet().forEach(category -> skipped.put(category, by.getInt(category)));
            p.receiver.done(skipped);
        }
        return true;
    }

    /** Once a tick. */
    public static void serverTick() {
        long now = System.nanoTime();
        for (Integer id : List.copyOf(PENDING.keySet()))
            if (now - PENDING.get(id).heard > SILENT_NANOS)
                PENDING.remove(id).receiver.failed(Text.of("twinstar.tools.viewer.silent"));
    }

    public static void forget() {
        PENDING.clear();
    }

    private static List<List<Stack>> slots(DataList in, Function<Data, @Nullable Key> read) {
        List<List<Stack>> out = new ArrayList<>();
        for (Data slot : in) {
            List<Stack> options = new ArrayList<>();
            for (Data each : slot.getList(OPTIONS)) {
                Key key = read.apply(each.getData(KEY));
                if (key != null)
                    options.add(new Stack(key, Math.max(1, each.getLong(AMOUNT))));
            }
            out.add(options);
        }
        return out;
    }

    // ── on the player's computer ──

    /** Set by the viewer that is there; gives null while that is not ready. */
    public static java.util.function.@Nullable Supplier<@Nullable Walk> viewer;
    private static @Nullable Walk walk;
    private static int answering;
    private static final List<Shown> BATCHED = new ArrayList<>();
    private static final Map<String, Integer> LEFT = new LinkedHashMap<>();

    /** False when the server said something else. */
    public static boolean asked(Data said) {
        if (!said.contains(ASKED))
            return false;
        answering = said.getInt(ASKED);
        BATCHED.clear();
        LEFT.clear();
        walk = viewer == null ? null : viewer.get();
        failed = viewer == null ? "twinstar.tools.viewer.none" : walk == null ? "twinstar.tools.viewer.loading" : null;
        return true;
    }

    private static @Nullable String failed;

    /**
     * Once a tick, a little of it: laying a recipe out is how a viewer tells its slots, and only the game's own thread may do that.
     *
     * @param ask false when that was too much for one packet
     */
    public static void clientTick(Function<Data, Boolean> ask, Function<Key, Data> write) {
        if (failed != null) {
            ask.apply(new Data().putInt(GATHERED, answering).putString(ERROR, failed));
            failed = null;
        }
        if (walk == null)
            return;
        long until = System.nanoTime() + TICK_NANOS;
        try {
            while (System.nanoTime() < until) {
                if (!walk.step(BATCHED::add, LEFT)) {
                    walk = null;
                    send(BATCHED, ask, write);
                    Data by = new Data();
                    LEFT.forEach(by::putInt);
                    ask.apply(new Data().putInt(GATHERED, answering).put(ALL, new DataList()).putBoolean(LAST, true).put(SKIPPED, by));
                    return;
                }
                if (BATCHED.size() >= BATCH) {
                    send(BATCHED, ask, write);
                    BATCHED.clear();
                }
            }
        } catch (RuntimeException | LinkageError e) {
            walk = null;
            java.util.logging.Logger.getLogger("TwinStar").log(java.util.logging.Level.WARNING, "Reading the recipe viewer failed", e);
            failed = "twinstar.tools.viewer.broken";
        }
    }

    private static void send(List<Shown> some, Function<Data, Boolean> ask, Function<Key, Data> write) {
        if (some.isEmpty())
            return;
        DataList all = new DataList();
        List<Shown> good = new ArrayList<>();
        for (Shown each : some) {
            Data out;
            try {
                out = new Data().putString(CATEGORY, each.category).put(IN, written(each.in, write)).put(OUT, written(each.out, write));
            } catch (RuntimeException e) {      // a viewer may still show things of the world before, whose enchantments are gone
                LEFT.merge(each.category, 1, Integer::sum);
                continue;
            }
            if (each.id != null)
                out.putString(ID, each.id);
            all.add(out);
            good.add(each);
        }
        if (good.isEmpty() || ask.apply(new Data().putInt(GATHERED, answering).put(ALL, all)))
            return;
        if (good.size() == 1) {
            LEFT.merge(good.get(0).category, 1, Integer::sum);
            return;
        }
        send(good.subList(0, good.size() / 2), ask, write);
        send(good.subList(good.size() / 2, good.size()), ask, write);
    }

    private static DataList written(List<List<Stack>> slots, Function<Key, Data> write) {
        DataList out = new DataList();
        for (List<Stack> slot : slots) {
            DataList options = new DataList();
            for (Stack each : slot.subList(0, Math.min(MOST_OPTIONS, slot.size())))
                options.add(new Data().put(KEY, write.apply(each.key())).putLong(AMOUNT, each.amount()));
            out.add(new Data().put(OPTIONS, options));
        }
        return out;
    }
}
