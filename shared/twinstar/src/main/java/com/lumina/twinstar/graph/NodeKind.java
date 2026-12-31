package com.lumina.twinstar.graph;

import com.lumina.bridge.data.Data;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** The kinds of node, each saying one thing. The names of their settings are saved: they never change. */
public enum NodeKind {
    COMPARE(Category.CONDITION, Field.choice("source", "item", "ordered", "record"), Field.item("item"), Field.text("name"),
            Field.choice("compare", "at_least", "less", "equal"), Field.number("n", 64)),
    ORDERED(Category.CONDITION, Field.item("item")),
    IN_STOCK(Category.CONDITION),
    CRAFTABLE(Category.CONDITION, Field.item("item")),
    LAST_RESORT(Category.CONDITION),
    MAX_RUNS(Category.LIMIT, Field.number("n", 16)),
    KEEP(Category.LIMIT, Field.item("item"), Field.number("n", 64)),
    PUT(Category.ACTION, Field.thing("thing", "inputs"), Field.amount("n"), Field.place("place"), Field.choice("how", "inside", "ground", "block")),
    TAKE(Category.ACTION, Field.thing("thing", "products"), Field.amount("n"), Field.place("place"), Field.choice("how", "inside", "ground", "block")),
    WAIT(Category.ACTION, Field.choice("for", "things", "signal", "idle"), Field.place("place"), Field.thing("thing", "products"),
            Field.choice("compare", "at_least", "less", "equal"), Field.number("n", 1)),
    CLICK(Category.ACTION, Field.choice("how", "right", "sneak_right", "left"), Field.tool("item"), Field.place("place"), Field.number("n", 1)),
    SIGNAL(Category.ACTION, Field.place("place"), Field.number("n", 15), Field.number("seconds", 1)),
    FLOW(Category.ACTION),
    MACHINE(Category.MACHINE, Field.machine("item")),
    CATALYST(Category.MACHINE, Field.slot("slot")),
    MAX_BATCH(Category.MACHINE, Field.number("n", 16)),
    ONE_BATCH(Category.MACHINE),
    NO_WAIT(Category.MACHINE),
    PRIORITY(Category.OTHER, Field.integer("n", 1)),
    IGNORE_NBT(Category.OTHER, Field.slotOrProduct("slot")),
    RECORD(Category.OTHER, Field.text("name"), Field.choice("how", "add", "subtract", "reset"), Field.number("n", 1)),
    ONLY_THIS(Category.OTHER),
    ALL(Category.OTHER),
    ANY(Category.OTHER);

    public enum Category {CONDITION, LIMIT, ACTION, MACHINE, OTHER}

    /** What a setting is, for the screen that edits it. */
    public enum Input {CHOICE, ITEM, TOOL, MACHINE, TEXT, NUMBER, INTEGER, AMOUNT, SLOT, SLOT_OR_PRODUCT, THING, PLACE}

    /** @param choices {@link Input#CHOICE}: what can be chosen, saved by place */
    public record Field(String name, Input input, List<String> choices, int preset, String thing) {
        static Field choice(String name, String... choices) {
            return new Field(name, Input.CHOICE, List.of(choices), 0, "");
        }

        static Field item(String name) {
            return new Field(name, Input.ITEM, List.of(), 0, "");
        }

        static Field tool(String name) {
            return new Field(name, Input.TOOL, List.of(), 0, "");
        }

        static Field machine(String name) {
            return new Field(name, Input.MACHINE, List.of(), 0, "");
        }

        static Field text(String name) {
            return new Field(name, Input.TEXT, List.of(), 0, "");
        }

        /** from 0 */
        static Field number(String name, int preset) {
            return new Field(name, Input.NUMBER, List.of(), preset, "");
        }

        /** below 0 too */
        static Field integer(String name, int preset) {
            return new Field(name, Input.INTEGER, List.of(), preset, "");
        }

        /** 0 = everything */
        static Field amount(String name) {
            return new Field(name, Input.AMOUNT, List.of(), 0, "");
        }

        static Field slot(String name) {
            return new Field(name, Input.SLOT, List.of(), 0, "");
        }

        /** the product is slot {@link NodeKind#PRODUCT} */
        static Field slotOrProduct(String name) {
            return new Field(name, Input.SLOT_OR_PRODUCT, List.of(), 0, "");
        }

        static Field thing(String name, String preset) {
            return new Field(name, Input.THING, List.of(), 0, preset);
        }

        static Field place(String name) {
            return new Field(name, Input.PLACE, List.of(), 0, "");
        }
    }

    public static final int PRODUCT = -1;

    public final Category category;
    public final List<Field> fields;

    NodeKind(Category category, Field... fields) {
        this.category = category;
        this.fields = List.of(fields);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static @Nullable NodeKind byId(String id) {
        for (NodeKind k : values())
            if (k.id().equals(id))
                return k;
        return null;
    }

    public boolean isGroup() {
        return this == FLOW || this == ALL || this == ANY;
    }

    public boolean isCondition() {
        return category == Category.CONDITION;
    }

    /** Actions stand in a flow and nowhere else; in a flow stand only actions and what is said of the machine. */
    public boolean takes(NodeKind kid) {
        return switch (this) {
            case FLOW -> kid != FLOW && (kid.category == Category.ACTION || kid.category == Category.MACHINE);
            case ALL, ANY -> kid.category != Category.ACTION;
            default -> false;
        };
    }

    /** Can be attached to a pattern by itself. */
    public boolean standsAlone() {
        return this == FLOW || category != Category.ACTION;
    }

    Data defaults() {
        Data t = new Data();
        for (Field f : fields)
            switch (f.input()) {
                case NUMBER, INTEGER -> t.putLong(f.name(), f.preset());
                case THING -> {
                    Data thing = new Data();
                    thing.putString("what", f.thing());
                    t.put(f.name(), thing);
                }
                default -> {
                }
            }
        return t;
    }
}
