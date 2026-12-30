package com.lumina.twinstar.algorithm.model;

import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What the hub does at a machine for one run of a pattern, step by step from the top. A pattern without one is fed
 * and emptied as usual; so is whatever a flow does not mention (a material no step puts anywhere).
 */
public record Flow(List<Step> steps) {
    public enum Op {PUT, TAKE, WAIT, CLICK, SIGNAL}

    /** Which things a step is about. */
    public enum What {
        /** every material */
        INPUTS,
        /** the material of one slot of the pattern, whichever it is there */
        SLOT,
        PRODUCTS,
        /** whatever is no product of the pattern */
        BYPRODUCTS,
        KEY,
        TAG
    }

    /** PUT and TAKE: into (out of) the block's own storage, as an item lying there, or as the block itself. */
    public enum How {INSIDE, GROUND, BLOCK}

    public enum WaitFor {THINGS, SIGNAL, IDLE}

    public enum Click {RIGHT, SNEAK_RIGHT, LEFT}

    public enum Compare {
        AT_LEAST, LESS, EQUAL;

        public boolean test(long value, long than) {
            return switch (this) {
                case AT_LEAST -> value >= than;
                case LESS -> value < than;
                case EQUAL -> value == than;
            };
        }
    }

    /** @param slot {@link What#SLOT}: the pattern's input, from 0 */
    public record Thing(What what, int slot, @Nullable Key key, String tag) {
        public static final Thing NONE = new Thing(What.KEY, 0, null, "");

        public static Thing of(What what) {
            return new Thing(what, 0, null, "");
        }

        public static Thing slot(int slot) {
            return new Thing(What.SLOT, slot, null, "");
        }

        public static Thing of(Key key) {
            return new Thing(What.KEY, 0, key, "");
        }
    }

    /**
     * Places seen from the machine, never fixed blocks of the world.
     *
     * @param near    the item id of a kind of block looked for around the machine; empty = {@code cells}
     * @param cells   three numbers a place: blocks to the right, up and in front of the machine
     * @param faces   bits by {@link Side}; 0 = any
     * @param guiSlot a slot of the block's GUI, from 1; 0 = none
     */
    public record Where(String near, List<Integer> cells, int faces, int guiSlot) {
        public static final Where MACHINE = new Where("", List.of(0, 0, 0), 0, 0);

        public static Where at(int right, int up, int front) {
            return new Where("", List.of(right, up, front), 0, 0);
        }

        public Where {
            cells = List.copyOf(cells);
        }
    }

    /** The sides of a block as somebody standing behind the machine sees them. */
    public enum Side {UP, FRONT, LEFT, DOWN, BACK, RIGHT}

    /**
     * @param amount PUT: at each place, TAKE: in all (0 = everything); WAIT: to compare with; CLICK: how often; SIGNAL: its strength
     * @param mode   the ordinal of the {@link How}, {@link WaitFor} or {@link Click} of the step
     * @param ticks  SIGNAL: how long it lasts
     */
    public record Step(Op op, Thing thing, long amount, Where where, int mode, Compare compare, int ticks) {
        public static Step put(Thing thing, long amount, Where where, How how) {
            return new Step(Op.PUT, thing, amount, where, how.ordinal(), Compare.AT_LEAST, 0);
        }

        public static Step take(Thing thing, long amount, Where where, How how) {
            return new Step(Op.TAKE, thing, amount, where, how.ordinal(), Compare.AT_LEAST, 0);
        }

        public static Step await(WaitFor what, Thing thing, Where where, Compare compare, long amount) {
            return new Step(Op.WAIT, thing, amount, where, what.ordinal(), compare, 0);
        }

        /** @param tool what is held; {@link Thing#NONE} = an empty hand */
        public static Step click(Click click, Thing tool, Where where, long times) {
            return new Step(Op.CLICK, tool, times, where, click.ordinal(), Compare.AT_LEAST, 0);
        }

        public static Step signal(Where where, int strength, int ticks) {
            return new Step(Op.SIGNAL, Thing.NONE, strength, where, 0, Compare.AT_LEAST, ticks);
        }
    }

    public Flow {
        steps = List.copyOf(steps);
    }

    /** Nothing in it waits for the machine: any number of runs can be put in one after another, or all at once. */
    public boolean isInstant() {
        return steps.stream().allMatch(s -> !isByHand(s) && (s.op() == Op.PUT || s.op() == Op.TAKE && s.amount() == 0));
    }

    /** Something in it is done once for one run: a click, a signal, a block set down. */
    public boolean isByHand() {
        return steps.stream().anyMatch(Flow::isByHand);
    }

    private static boolean isByHand(Step s) {
        return s.op() == Op.CLICK || s.op() == Op.SIGNAL
                || (s.op() == Op.PUT || s.op() == Op.TAKE) && (s.mode() == How.BLOCK.ordinal() || s.where().guiSlot() > 0);
    }

    /** Takes everything of something: that is not over with the step, as what it is for may come out only later. */
    public boolean takesAll() {
        return steps.stream().anyMatch(Flow::takesAll);
    }

    public static boolean takesAll(Step s) {
        return s.op() == Op.TAKE && s.amount() == 0;
    }

    /**
     * From step {@code from} on it says itself when products are waited for or taken. One that waits for nothing does not mind
     * them being taken at any time, and must not keep a full machine from being emptied.
     */
    public boolean collects(int from) {
        return !isInstant() && steps.subList(from, steps.size()).stream().anyMatch(s -> s.op() == Op.TAKE || s.op() == Op.WAIT);
    }
}
