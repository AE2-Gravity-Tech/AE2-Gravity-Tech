package com.lumina.twinstar.algorithm.execution;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.twinstar.algorithm.model.Flow;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.port.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Works through a pattern's {@link Flow} for the run a machine is being fed: as many steps a tick as are done at once,
 * and the one that is not is tried again on the next tick. Where it stands is kept in the feed, so a save has it.
 */
final class FlowRunner {
    /** What a step needs of the hub. */
    interface Hands {
        /** The blocks of a kind around the machine that belong to it. */
        List<Pos> near(String kind);

        /** Puts up to {@code amount} of {@code part} into the block at {@code at}; returns how much went in. */
        long insert(Pos at, List<@Nullable Face> faces, HubState.Part part, long amount, int guiSlot);

        /** Some of a part is out of the hub's hands. */
        void placed(HubState.Part part, long amount);

        /** Something came out of the machine or off a place near it. */
        void took(Key key, long amount);
    }

    private static final int CLICK_EVERY_TICKS = 2, NEAR_EVERY_TICKS = 20;
    /** An empty-hand click for something that is not there yet is not made every tick. */
    private static final int HAND_EVERY_TICKS = 10;
    private static final List<@Nullable Face> ANY_FACE = java.util.Arrays.asList(null, Face.DOWN, Face.UP,
            Face.NORTH, Face.SOUTH, Face.WEST, Face.EAST);

    private final HubState.Feed feed;
    private final Pattern pattern;
    private final KeyIndex index;
    private final World level;
    private final Pos machine;
    private final Face interfaceFace;
    private final Hands hands;
    private @Nullable Face front;
    /** of the step at {@link #readyFor}: its places, looked for at {@link #placesAt}, and what it is about */
    private int readyFor = -1;
    private long placesAt;
    private List<Pos> places = List.of();
    private Predicate<Key> wanted = key -> false;
    private @Nullable Set<Key> inputs;

    FlowRunner(HubState.Feed feed, Pattern pattern, KeyIndex index, World level, Pos machine, Face interfaceFace, Hands hands) {
        this.feed = feed;
        this.pattern = pattern;
        this.index = index;
        this.level = level;
        this.machine = machine;
        this.interfaceFace = interfaceFace;
        this.hands = hands;
    }

    private Face front() {
        if (front == null)
            front = frontOf(level.actions().front(machine, interfaceFace, 1));
        return front;
    }

    /** Works out once what a step needs; blocks near the machine are looked for again now and then, as they come and go. */
    private void prepare(Flow.Step step, long now) {
        boolean near = !step.where().near().isEmpty();
        if (readyFor == feed.step && !(near && now - placesAt >= NEAR_EVERY_TICKS))
            return;
        if (readyFor != feed.step)
            wanted = wanted(step.thing());
        places = places(step.where());
        placesAt = now;
        readyFor = feed.step;
    }

    private Face frontOf(Pos ahead) {
        for (Face f : List.of(Face.NORTH, Face.SOUTH, Face.WEST, Face.EAST))
            if (machine.relative(f, 1).equals(ahead))
                return f;
        return Face.NORTH;      // it faces up or down: left and right need some direction all the same
    }

    /** True once every step is done. */
    boolean run() {
        Flow flow = pattern.flow;
        long now = level.getGameTime();
        while (feed.step < flow.steps().size()) {
            if (feed.stepSince < 0)
                feed.stepSince = now;
            Flow.Step step = flow.steps().get(feed.step);
            prepare(step, now);
            for (Pos at : places)
                if (!level.isLoaded(at))
                    return false;
            if (places.isEmpty() || !does(step, places, now))
                return false;
            feed.step++;
            feed.stepSince = -1;
            feed.progress.clear();
        }
        return true;
    }

    private boolean does(Flow.Step step, List<Pos> places, long now) {
        return switch (step.op()) {
            case PUT -> put(step, places);
            case TAKE -> take(step, places, now);
            case WAIT -> isOver(step, places);
            case CLICK -> click(step, places, now);
            case SIGNAL -> signal(step, places, now);
        };
    }

    // ───────────────────────────── places ─────────────────────────────

    List<Pos> places(Flow.Where where) {
        if (!where.near().isEmpty())
            return hands.near(where.near());
        Face front = front();
        Face right = clockwise(front);
        List<Pos> out = new ArrayList<>();
        for (int i = 0; i + 2 < where.cells().size(); i += 3)
            out.add(machine.relative(right, where.cells().get(i)).offset(0, where.cells().get(i + 1), 0)
                    .relative(front, where.cells().get(i + 2)));
        return out;
    }

    private static Face clockwise(Face f) {
        return switch (f) {
            case NORTH -> Face.EAST;
            case EAST -> Face.SOUTH;
            case SOUTH -> Face.WEST;
            default -> Face.NORTH;
        };
    }

    private Face face(Flow.Side side) {
        return switch (side) {
            case UP -> Face.UP;
            case DOWN -> Face.DOWN;
            case FRONT -> front();
            case BACK -> front().opposite();
            case RIGHT -> clockwise(front());
            case LEFT -> clockwise(front()).opposite();
        };
    }

    private List<Face> faces(Flow.Where where) {
        List<Face> out = new ArrayList<>();
        for (Flow.Side side : Flow.Side.values())
            if ((where.faces() & 1 << side.ordinal()) != 0)
                out.add(face(side));
        return out;
    }

    /** The one face a hand clicks: the first the step names, else the interface's on the machine and the top elsewhere. */
    private Face clicked(Flow.Where where, Pos at) {
        List<Face> named = faces(where);
        return !named.isEmpty() ? named.get(0) : at.equals(machine) ? interfaceFace : Face.UP;
    }

    // ───────────────────────────── things ─────────────────────────────

    private boolean isAbout(Flow.Thing thing, HubState.Part part) {
        return switch (thing.what()) {
            case INPUTS -> true;
            case SLOT -> part.slot == thing.slot();
            default -> wanted(thing).test(part.key);
        };
    }

    private Predicate<Key> wanted(Flow.Thing thing) {
        return switch (thing.what()) {
            case INPUTS -> allInputs()::contains;
            case SLOT -> inputs(thing.slot())::contains;
            case PRODUCTS -> this::isProduct;
            case BYPRODUCTS -> key -> !isProduct(key);
            case KEY -> key -> key.equals(thing.key());
            case TAG -> key -> level.hasTag(key, thing.tag());
        };
    }

    /** Things a run brings with it or makes, so there are more of them with more runs. */
    private boolean isOfRecipe(Flow.Thing thing) {
        return switch (thing.what()) {
            case INPUTS, SLOT, PRODUCTS -> true;
            case KEY -> thing.key() != null && (isProduct(thing.key()) || allInputs().contains(thing.key()));
            default -> false;
        };
    }

    private Set<Key> allInputs() {
        if (inputs == null)
            inputs = inputs(-1);
        return inputs;
    }

    private Set<Key> inputs(int slot) {
        Set<Key> out = new HashSet<>();
        for (int s = 0; s < pattern.inputCount(); s++) {
            if (slot >= 0 && s != slot)
                continue;
            add(out, pattern.inputItem(s));
            for (int a = 0; a < pattern.alternativeCount(s); a++)
                add(out, pattern.alternative(s, a));
        }
        return out;
    }

    private void add(Set<Key> out, int item) {
        Key k = index.key(item);
        if (k != null)
            out.add(k);
    }

    private boolean isProduct(Key key) {
        for (int o = 0; o < pattern.outputCount(); o++) {
            Key out = index.key(pattern.outputItem(o));
            if (out != null && !pattern.isByproduct(o)
                    && (out.equals(key) || pattern.ignoresNbtOf(pattern.outputItem(o)) && out.sameIgnoringData(key)))
                return true;
        }
        return false;
    }

    /** A step's amount is for one run; several go through together. */
    private long forAllRuns(long amount) {
        return amount > Long.MAX_VALUE / feed.runs ? Long.MAX_VALUE : amount * feed.runs;
    }

    /**
     * How many of {@code runs} the places have room for now, by the steps that put something somewhere and, for materials no step
     * names, by the machine itself. A block with no storage takes one lot by hand.
     *
     * @param usual the faces the machine is fed through when nothing else is said
     */
    long room(long runs, List<@Nullable Face> usual) {
        for (int s = 0; s < pattern.inputCount(); s++) {
            Key key = index.key(pattern.inputItem(s));
            if (key == null || pattern.inputRole(s) != InputRoles.NORMAL)
                continue;
            HubState.Part part = new HubState.Part(key, 0, usual, 0, 0, 0, s);
            boolean named = false;
            for (Flow.Step step : pattern.flow.steps()) {
                if (step.op() != Flow.Op.PUT || !isAbout(step.thing(), part))
                    continue;
                named = true;
                if (step.mode() == Flow.How.INSIDE.ordinal())
                    runs = Math.min(runs, room(step, part, pattern.inputAmount(s).longValue(), runs));
            }
            if (!named)
                runs = Math.min(runs, roomAt(machine, usual, key, pattern.inputAmount(s).longValue(), runs));
        }
        return runs;
    }

    private long room(Flow.Step step, HubState.Part part, long perRun, long runs) {
        List<Face> named = faces(step.where());
        long all = 0, least = runs;
        for (Pos at : places(step.where())) {
            List<@Nullable Face> faces = !named.isEmpty() ? new ArrayList<>(named) : at.equals(machine) ? part.faces : ANY_FACE;
            long here = level.isLoaded(at) ? roomAt(at, faces, part.key, step.amount() > 0 ? step.amount() : perRun, runs) : 1;
            all = Math.min(runs, all + here);
            least = Math.min(least, here);
        }
        // an amount is for each place, everything goes wherever it fits
        return step.amount() > 0 ? least : all;
    }

    private long roomAt(Pos at, List<@Nullable Face> faces, Key key, long perRun, long runs) {
        if (key.kind() == Key.Kind.ITEM && !level.storage().hasItemStorage(at))
            return 1;
        long most = runs > Long.MAX_VALUE / perRun ? Long.MAX_VALUE : runs * perRun;
        return Math.max(1, level.storage().room(at, faces, key, most) / perRun);
    }

    // ───────────────────────────── steps ─────────────────────────────

    /** A place that took by hand holds one lot: another click would swap what lies there. */
    private static final long FULL = Long.MAX_VALUE;

    private boolean put(Flow.Step step, List<Pos> places) {
        Flow.How how = Flow.How.values()[step.mode()];
        long amount = forAllRuns(step.amount());
        boolean over = true;
        for (int i = 0; i < places.size(); i++) {
            long done = feed.progress.getOrDefault(i, 0L);
            while (done != FULL && (amount == 0 || done < amount)) {
                long went = 0;
                boolean any = false;
                for (HubState.Part part : feed.parts) {
                    if (part.left <= 0 || !isAbout(step.thing(), part))
                        continue;
                    any = true;
                    went = putOne(how, step, places.get(i), part, amount == 0 ? part.left : Math.min(part.left, amount - done));
                    if (went > 0)
                        break;
                }
                if (!any)
                    return true;        // the run has no more of it
                if (went <= 0) {
                    over = false;
                    break;
                }
                done = how == Flow.How.INSIDE && amount == 0 && !level.storage().hasItemStorage(places.get(i)) ? FULL : done + went;
                feed.progress.put(i, done);
            }
        }
        return over && (amount > 0 || feed.progress.size() == places.size());
    }

    private long putOne(Flow.How how, Flow.Step step, Pos at, HubState.Part part, long amount) {
        if (how != Flow.How.INSIDE && part.key.kind() != Key.Kind.ITEM)
            return 0;
        long went = switch (how) {
            case INSIDE -> {
                List<Face> named = faces(step.where());
                List<@Nullable Face> faces = !named.isEmpty() ? new ArrayList<>(named) : at.equals(machine) ? part.faces : ANY_FACE;
                yield hands.insert(at, faces, part, amount, step.where().guiSlot());
            }
            case GROUND -> level.actions().drop(at, part.key, amount);
            case BLOCK -> level.actions().place(at, part.key);
        };
        if (went > 0) {
            part.left -= went;
            hands.placed(part, went);
        }
        return went;
    }

    private boolean take(Flow.Step step, List<Pos> places, long now) {
        Flow.How how = Flow.How.values()[step.mode()];
        long amount = forAllRuns(step.amount());
        long[] taken = {feed.progress.getOrDefault(0, 0L)};
        for (Pos at : places) {
            long left = amount == 0 ? Long.MAX_VALUE : amount - taken[0];
            if (left <= 0)
                break;
            java.util.function.BiConsumer<Key, Long> into = (key, n) -> {
                if (wanted.test(key))
                    taken[0] += n;
                hands.took(key, n);
            };
            takeAt(step, how, at, wanted, left, (now - feed.stepSince) % HAND_EVERY_TICKS == 0, into);
        }
        feed.progress.put(0, taken[0]);
        return amount == 0 || taken[0] >= amount;
    }

    /** @param byHand an empty hand may click now, where there is no other way */
    private void takeAt(Flow.Step step, Flow.How how, Pos at, Predicate<Key> wanted, long most, boolean byHand,
                        java.util.function.BiConsumer<Key, Long> into) {
        if (how != Flow.How.INSIDE)
            level.actions().take(at, wanted, most, how == Flow.How.BLOCK, into);
        else if (step.where().guiSlot() > 0)
            level.actions().extractViaGui(at, clicked(step.where(), at), inGuiSlot(step), into, hands::took);
        else if (level.storage().hasItemStorage(at) || step.thing().key() != null && step.thing().key().kind() != Key.Kind.ITEM)
            level.storage().take(at, wanted, most, into);
        else if (byHand)
            level.actions().emptyClick(at, clicked(step.where(), at), into);
    }

    /** A step that takes everything, once its flow is over. */
    private record Late(Flow.Step step, List<Pos> places, Predicate<Key> wanted) {
    }

    private @Nullable List<Late> late;
    private long lateAt;

    /**
     * What the steps that take everything are for and had not come out yet when they were done: taken for as long as runs are in
     * the machine. Not the materials, which may still be waiting there for their turn.
     */
    void takeLate() {
        long now = level.getGameTime();
        if (late == null || now - lateAt >= NEAR_EVERY_TICKS) {
            late = new ArrayList<>();
            lateAt = now;
            for (Flow.Step step : pattern.flow.steps()) {
                if (!Flow.takesAll(step))
                    continue;
                Predicate<Key> about = wanted(step.thing());
                late.add(new Late(step, places(step.where()), key -> about.test(key) && !allInputs().contains(key)));
            }
        }
        // opening a GUI or clicking is not done every tick
        boolean byHand = (now - lateAt) % HAND_EVERY_TICKS == 0;
        for (Late l : late) {
            Flow.How how = Flow.How.values()[l.step.mode()];
            for (Pos at : l.places) {
                boolean gui = how == Flow.How.INSIDE && l.step.where().guiSlot() > 0;
                // the machine's own products are taken out of it anyway
                boolean usual = how == Flow.How.INSIDE && !gui && at.equals(machine) && l.step.thing().what() == Flow.What.PRODUCTS;
                if (!usual && (!gui || byHand) && level.isLoaded(at))
                    takeAt(l.step, how, at, l.wanted, Long.MAX_VALUE, byHand, hands::took);
            }
        }
    }

    /** The keys a step may take out of its GUI slot. */
    private Map<Key, Integer> inGuiSlot(Flow.Step step) {
        Set<Key> keys = new HashSet<>();
        if (step.thing().key() != null)
            keys.add(step.thing().key());
        else if (step.thing().what() == Flow.What.INPUTS)
            keys.addAll(allInputs());
        else if (step.thing().what() == Flow.What.SLOT)
            keys.addAll(inputs(step.thing().slot()));
        else
            for (int o = 0; o < pattern.outputCount(); o++)
                add(keys, pattern.outputItem(o));
        Map<Key, Integer> out = new HashMap<>();
        for (Key key : keys)
            out.put(key, step.where().guiSlot());
        return out;
    }

    private boolean isOver(Flow.Step step, List<Pos> places) {
        long value = 0;
        switch (Flow.WaitFor.values()[step.mode()]) {
            case THINGS -> {
                for (Pos at : places) {
                    value += level.storage().count(at, wanted);
                    if (!at.equals(machine))
                        value += level.actions().count(at, wanted);     // what lies there: nothing does inside the machine
                }
            }
            case SIGNAL -> {
                for (Pos at : places)
                    value = Math.max(value, level.signalAt(at));
            }
            case IDLE -> {
                return !level.isWorking(machine) && !level.storage().holdsAny(machine, allInputs());
            }
        }
        // "at least one product" is meant for one run; "none of the material left" is not
        boolean perRun = step.mode() == Flow.WaitFor.THINGS.ordinal() && step.compare() != Flow.Compare.LESS && isOfRecipe(step.thing());
        return step.compare().test(value, perRun ? forAllRuns(step.amount()) : step.amount());
    }

    private boolean click(Flow.Step step, List<Pos> places, long now) {
        long made = feed.progress.getOrDefault(0, 0L);
        // the machine first gets a moment to take in what it was fed (see ExecutionSettings#toolDelayTicks)
        long next = feed.stepSince + ExecutionSettings.toolDelayTicks() + made * CLICK_EVERY_TICKS;
        if (made < step.amount() && now >= next) {
            Key tool = step.thing().key();
            for (Pos at : places) {
                int held = tool == null ? -1 : toolAt(tool);
                if (tool != null && held < 0)
                    return true;        // it wore out: nothing is left to click with
                Flow.Click how = Flow.Click.values()[step.mode()];
                Key back = level.actions().click(at, clicked(step.where(), at), held < 0 ? null : feed.tools.get(held),
                        how == Flow.Click.LEFT, how == Flow.Click.SNEAK_RIGHT, hands::took);
                if (held >= 0) {
                    feed.tools.remove(held);
                    if (back != null)
                        feed.tools.add(held, back);
                }
            }
            feed.progress.put(0, ++made);
        }
        return made >= step.amount();
    }

    /** The run's copy of {@code tool}, in whatever state of wear it is by now. */
    private int toolAt(Key tool) {
        for (int i = 0; i < feed.tools.size(); i++)
            if (feed.tools.get(i).id().equals(tool.id()))
                return i;
        return -1;
    }

    private boolean signal(Flow.Step step, List<Pos> places, long now) {
        if (feed.progress.isEmpty()) {
            for (Pos at : places)
                level.actions().signal(at, (int) Math.max(0, Math.min(15, step.amount())), step.ticks());
            feed.progress.put(0, 1L);
        }
        return now >= feed.stepSince + step.ticks();
    }
}
