package com.lumina.ae2_gvt.tools;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Typed;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.World;
import com.lumina.bridge.recipe.Gather;
import com.lumina.bridge.recipe.Workshop;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes every recipe as a pattern of AE2's and puts them into a block that takes items: the test hub with room for 50,000, a chest, a pattern provider.
 * <pre>
 * /twinstar gen_patterns &lt;pos&gt; [filter]                          all into pos
 * /twinstar gen_patterns &lt;pos&gt; no_processing [filter]            none for machines
 * /twinstar gen_patterns &lt;pos&gt; processing_to &lt;pos2&gt; [filter]    those for machines into pos2
 * /twinstar gen_patterns cancel
 * </pre>
 * A filter keeps the recipes whose id has it. The server's crafting and stonecutting recipes become AE2's patterns of those, and anything that fits will do for them; all
 * else is for machines, as the recipe viewer of the player shows it. It works a little each tick, so that a large pack does not freeze the server.
 */
final class PatternGen implements Gather.Receiver {
    private static final long TICK_NANOS = 20_000_000L, PROGRESS_NANOS = 10_000_000_000L;
    private static final List<PatternGen> RUNNING = new ArrayList<>();
    private static final List<@Nullable Face> SIDES = new ArrayList<>(Arrays.asList(null, Face.UP, Face.NORTH, Face.SOUTH, Face.WEST, Face.EAST, Face.DOWN));

    /** How many went into one block; once it is full the rest is only counted. */
    private final class Into {
        final Pos pos;
        int in, full;

        Into(Pos pos) {
            this.pos = pos;
        }

        void put(Key pattern) {
            if (full == 0 && world.storage().insert(pos, SIDES, pattern, 1) == 1)
                in++;
            else
                full++;
        }
    }

    private final Typed.Asker who;
    private final World world;
    private final Into main;
    /** For machines; null: none are made. */
    private final @Nullable Into machines;
    private final String filter;
    private final List<Workshop.Table> tables = new ArrayList<>();
    private final ArrayDeque<Gather.Shown> shown = new ArrayDeque<>();
    private final ViewerRecipes viewed = new ViewerRecipes();
    private boolean heardAll;
    private @Nullable Text failure;
    private int next, heard, crafting, cutting, processing, skipped, same;
    private long told = System.nanoTime();

    private PatternGen(World world, Typed.Asker who, Pos main, @Nullable Pos machines, String filter) {
        this.world = world;
        this.who = who;
        this.main = new Into(main);
        this.machines = machines == null ? null : machines.equals(main) ? this.main : new Into(machines);
        this.filter = filter;
        heardAll = machines == null;
        for (Workshop.Table each : Tools.game.workshop().tables())
            if (each.id().contains(filter))
                tables.add(each);
    }

    static void run(World world, Pos at, Typed.Asker who, String rest) {
        if (rest.equals("cancel")) {
            RUNNING.forEach(each -> each.end(Tools.of("gen.cancelled", each.next, each.tables.size())));
            if (RUNNING.isEmpty())
                who.say(Tools.of("gen.nothing"));
            RUNNING.clear();
            return;
        }
        Tools.Words words = new Tools.Words(rest);
        Pos main = words.pos(at), machines = main;
        if (words.rest().startsWith("no_processing")) {
            words.next();
            machines = null;
        } else if (words.rest().startsWith("processing_to")) {
            words.next();
            machines = words.pos(at);
            if (machines == null)
                main = null;
        }
        if (main == null) {
            who.fail(Tools.of("gen.usage"));
            return;
        }
        for (Pos each : machines == null ? List.of(main) : List.of(main, machines))
            if (!world.isLoaded(each) || !world.storage().hasItemStorage(each)) {
                who.fail(Tools.of("gen.no_room", each.toShortString()));
                return;
            }
        if (machines != null && who.player() == null) {
            who.fail(Tools.of("viewer.player"));
            return;
        }
        PatternGen job = new PatternGen(world, who, main, machines, words.rest());
        RUNNING.add(job);
        if (machines != null)
            Gather.ask(who.player(), job);
        who.say(Tools.of(machines == null ? "gen.begun" : "gen.begun.viewer", job.tables.size()));
    }

    static void forget() {
        RUNNING.clear();
    }

    static void tick() {
        long until = System.nanoTime() + TICK_NANOS;
        for (PatternGen each : List.copyOf(RUNNING))
            if (System.nanoTime() < until && each.step(until))
                RUNNING.remove(each);
    }

    @Override
    public void recipes(List<Gather.Shown> some) {
        shown.addAll(some);
        heard += some.size();
    }

    @Override
    public void done(Map<String, Integer> skipped) {
        skipped.forEach(viewed::left);
        heardAll = true;
    }

    @Override
    public void failed(Text why) {
        failure = why;
        heardAll = true;
    }

    /** True when it is done. */
    private boolean step(long until) {
        for (Into each : machines == null ? List.of(main) : List.of(main, machines))
            if (!world.isLoaded(each.pos) || !world.storage().hasItemStorage(each.pos)) {
                end(Tools.of("gen.gone", each.pos.toShortString()));
                return true;
            }
        while (next < tables.size() && System.nanoTime() < until)
            one(tables.get(next++));
        while (next >= tables.size() && !shown.isEmpty() && System.nanoTime() < until)
            one(shown.poll());
        if (next >= tables.size() && heardAll && shown.isEmpty()) {
            end(failure == null ? null : Tools.of("viewer.failed", failure));
            return true;
        }
        if (System.nanoTime() - told > PROGRESS_NANOS) {
            told = System.nanoTime();
            who.say(Tools.of("gen.progress", next, tables.size(), heard));
        }
        return false;
    }

    private void one(Workshop.Table r) {
        if (ViewerRecipes.isSame(r.grid(), r.made().key())) {
            same++;
            return;
        }
        Key pattern = Tools.game.workshop().pattern(r, world);
        if (pattern != null) {
            if (r.cutting())
                cutting++;
            else
                crafting++;
            main.put(pattern);
            return;
        }
        // one AE2 does not take as that is for a machine
        Map<Key, Long> in = new LinkedHashMap<>();
        for (List<Key> slot : r.grid())
            if (!slot.isEmpty())
                in.merge(slot.get(0), 1L, Long::sum);
        List<Stack> all = new ArrayList<>();
        in.forEach((key, n) -> all.add(new Stack(key, n)));
        machine(all.isEmpty() ? null : Tools.game.workshop().pattern(all, List.of(r.made()), world));
    }

    private boolean machine(@Nullable Key pattern) {
        if (pattern == null) {
            skipped++;
            return false;
        }
        processing++;
        if (machines != null)
            machines.put(pattern);
        return true;
    }

    private void one(Gather.Shown r) {
        if (!filter.isEmpty() && (r.id() == null || !r.id().contains(filter)))
            return;
        ViewerRecipes.Converted c = viewed.convert(r);
        if (c != null && machine(Tools.game.workshop().pattern(c.inputs(), c.outputs(), world)))
            viewed.made(r.category());
        else
            viewed.left(r.category(), 1);
    }

    private void end(@Nullable Text why) {
        if (why != null)
            who.fail(why);
        who.say(Tools.of("gen.done", crafting, cutting, processing, skipped, same));
        viewed.summary().forEach(who::say);
        who.say(Tools.of("gen.in", main.in, main.full, main.pos.toShortString()));
        if (machines != null && machines != main)
            who.say(Tools.of("gen.in", machines.in, machines.full, machines.pos.toShortString()));
    }
}
