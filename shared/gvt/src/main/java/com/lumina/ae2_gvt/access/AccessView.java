package com.lumina.ae2_gvt.access;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;
import com.lumina.twinstar.api.IMachine.BlockMode;
import com.lumina.twinstar.api.IMachine.InsertMode;
import com.lumina.twinstar.api.IMachine.PortRole;
import com.lumina.twinstar.network.Restock;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** The machine access interface's screen as the player sees it. */
final class AccessView implements View {
    static final String GUI = "gui.ae2_gvt.machine_access.";
    private static final int LABEL = 0xFF404040, DIM = 0xFF70707C, FRAME = 0xFF9A9FB4, LIGHT = 0xFFF2F2F2, CHOSEN = 0xFF2F86C8;
    /** Going on: blue; something is missing: orange. In words as well. */
    private static final int ON = 0xFF2F6FB0, OFF = 0xFFB0601C;
    private static final int LEFT = 8, CELLS = 30, CELL = 18, ALSO_X = 13, ALSO_Y = 60, BIN_X = 62, BIN_Y = 17, BIN = 11, BIN_STEP = 13, ARROW_Y = 17, BACK_X = 118, ON_X = 157;
    private static final String[] BINS = {"marked", "same", "all"};

    // no letters: the shape says it
    private static final List<String> FLOWING = List.of("...##...", "...##...", "...##...", ".######.", "..####..", "...##...", "........", "........"),
            HELD = List.of("...##...", "...##...", ".######.", "..####..", "...##...", "........", "########", "########"),
            ONE = List.of("...##...", ".######.", "...##...", "########", "........", "...##...", "...##...", "...##..."),
            RESULT = List.of("...##...", ".######.", "...##...", "########", "........", "..#.....", ".#######", "..#....."),
            FROM_SIDE = List.of("...#####", "...#...#", ".#.#...#", "####...#", ".#.#...#", "...#...#", "...#####", "........"),
            FROM_SIDES = List.of("..#.....", ".###....", "..#.....", "..######", ".##....#", "###....#", ".##....#", "..######"),
            ANYWHERE = List.of("...##...", "..#..#..", ".#.##.#.", "#.####.#", "#.####.#", ".#.##.#.", "..#..#..", "...##..."),
            OUT = List.of("#####...", "#...#...", "#...#.#.", "#...####", "#...#.#.", "#...#...", "#####...", "........"),
            PULSE = List.of("...##...", "...##...", "...##...", "...##...", "####.###", "........", "........", "........"),
            NO_PULSE = List.of("........", "........", "........", "########", "........", "........", "........", "........"),
            ALONE = List.of("........", ".######.", ".#....#.", ".#....#.", ".#....#.", ".#....#.", ".######.", "........"),
            // a box with an arrow into it, and one with a level
            SENDS = List.of("...##...", ".######.", "..####..", "...##...", "#......#", "#......#", "#......#", "########"),
            KEEPS = List.of("########", "#......#", "#......#", "########", "########", "########", "########", "########"),
            BACK = List.of("..#.....", ".##.....", "######..", ".##...#.", "..#...#.", "......#.", "..####..", "........"),
            NOT_BACK = List.of("........", ".#....#.", "..#..#..", "...##...", "...##...", "..#..#..", ".#....#.", "........"),
            TOGETHER = List.of("####....", "#..#....", "#..#....", "####.###", "..#..#.#", "..####.#", ".....###", "........");

    private Controls controls;
    private Data shown = new Data();

    private final class Setting implements Button {
        private final String asks;
        private final BooleanSupplier there;
        private final Supplier<List<Text>> hint;
        private Supplier<List<String>> icon = List::of;
        private Supplier<@Nullable String> label = () -> null;
        private Supplier<@Nullable Key> thing = () -> null;

        Setting(String asks, BooleanSupplier there, Supplier<List<Text>> hint) {
            this.asks = asks;
            this.there = there;
            this.hint = hint;
        }

        @Override
        public List<String> icon() {
            return icon.get();
        }

        @Override
        public @Nullable String label() {
            return label.get();
        }

        @Override
        public @Nullable Key thing() {
            return thing.get();
        }

        @Override
        public boolean isThere() {
            return there.getAsBoolean();
        }

        @Override
        public List<Text> hint() {
            return hint.get();
        }

        @Override
        public void pressed() {
            controls.act(asks, controls.isShiftDown() ? 10 : 1);
        }

        @Override
        public void pressedBack() {
            controls.act(asks, controls.isShiftDown() ? -10 : -1);
        }
    }

    private static Text gui(String key, Object... with) {
        return Text.of(GUI + key, with);
    }

    private boolean has() {
        return shown.getInt(AccessPanel.ALL) > 0;
    }

    /** What the selected block is. It may stand on another page. */
    private @Nullable Data chosen() {
        DataList machines = shown.getList(AccessPanel.MACHINES);
        int i = shown.getInt(AccessPanel.SELECTED) - shown.getInt(AccessPanel.FIRST);
        return i >= 0 && i < machines.size() ? machines.getData(i) : null;
    }

    private PortRole role() {
        Data chosen = chosen();
        return chosen == null ? PortRole.MACHINE : PortRole.values()[chosen.getInt(AccessPanel.ROLE)];
    }

    private boolean isMachine() {
        return has() && role() == PortRole.MACHINE;
    }

    private boolean stocks() {
        return shown.getBoolean(AccessPanel.MODE);
    }

    /** One the hub works. */
    private boolean isWorked() {
        return isMachine() && !stocks();
    }

    /** One that is linked can be a hatch; what a part sits on is the machine. */
    private boolean isLinked() {
        return has() && shown.getBoolean(AccessPanel.LINKED);
    }

    private boolean isInput() {
        return has() && (role() == PortRole.ITEM_IN || role() == PortRole.FLUID_IN);
    }

    @Override
    public void opened(Controls controls) {
        this.controls = controls;
        Setting blocking = new Setting(AccessPanel.BLOCK, this::isWorked, () -> List.of(gui("blocking"), gui(switch (BlockMode.values()[shown.getInt(AccessPanel.BLOCK)]) {
            case NONE -> "blocking_off";
            case BLOCKING -> "blocking_on";
            case FULL -> "blocking_full";
            case RESULT -> "blocking_result";
        })));
        blocking.icon = () -> List.of(FLOWING, HELD, ONE, RESULT).get(shown.getInt(AccessPanel.BLOCK));
        Setting insert = new Setting(AccessPanel.INSERT, this::isWorked,
                () -> List.of(gui("insert"), gui("insert." + InsertMode.values()[shown.getInt(AccessPanel.INSERT)].name().toLowerCase(Locale.ROOT))));
        insert.icon = () -> List.of(FROM_SIDE, FROM_SIDES, ANYWHERE, OUT).get(shown.getInt(AccessPanel.INSERT));
        Setting role = new Setting(AccessPanel.ROLE, this::isLinked, () -> {
            String is = "role." + role().name().toLowerCase(Locale.ROOT);
            return List.of(gui("role"), gui(is), gui(is + ".desc"), gui("role_click"));
        });
        role.thing = () -> roleThing(role());
        Setting slot = new Setting(AccessPanel.SLOT, this::isInput,
                () -> List.of(gui("slot"), gui(shown.getInt(AccessPanel.SLOT) > 0 ? "slot_set" : "slot_auto", number()), gui("slot_click")));
        slot.label = () -> String.valueOf(number());
        Setting together = new Setting(AccessPanel.SAME, () -> isMachine() && isLinked(), () -> {
            String is = "edit_same." + (shown.getBoolean(AccessPanel.TOGETHER) ? "together" : "single");
            return List.of(gui("edit_same"), gui(is), gui(is + ".desc"), gui("edit_same_hint"));
        });
        together.icon = () -> shown.getBoolean(AccessPanel.TOGETHER) ? TOGETHER : ALONE;
        Setting group = new Setting(AccessPanel.GROUP, this::isWorked,
                () -> List.of(gui("group"), shown.getInt(AccessPanel.GROUP) == 0 ? gui("group_off") : gui("group_on", shown.getInt(AccessPanel.GROUP))));
        group.label = () -> shown.getInt(AccessPanel.GROUP) == 0 ? "-" : String.valueOf(shown.getInt(AccessPanel.GROUP));
        Setting range = new Setting(AccessPanel.RANGE, this::isWorked,
                () -> List.of(gui("sub_range"), gui("sub_range_on", shown.getInt(AccessPanel.RANGE)), gui("sub_range_click")));
        range.label = () -> String.valueOf(shown.getInt(AccessPanel.RANGE));
        Setting pulse = new Setting(AccessPanel.PULSE, this::isWorked, () -> List.of(gui("pulse"), gui(shown.getBoolean(AccessPanel.PULSE) ? "pulse_on" : "pulse_off")));
        pulse.icon = () -> shown.getBoolean(AccessPanel.PULSE) ? PULSE : NO_PULSE;
        Setting mode = new Setting(AccessPanel.MODE, () -> true, () -> {
            String is = "mode." + (stocks() ? "interface" : "provider");
            return List.of(gui("mode"), gui(is), gui(is + ".desc"));
        });
        mode.icon = () -> stocks() ? KEEPS : SENDS;
        Setting recover = new Setting(AccessPanel.RECOVER, () -> isMachine() && stocks(),
                () -> List.of(gui("recover"), gui(shown.getBoolean(AccessPanel.RECOVER) ? "recover_on" : "recover_off")));
        recover.icon = () -> shown.getBoolean(AccessPanel.RECOVER) ? BACK : NOT_BACK;
        Setting energy = new Setting(AccessPanel.ENERGY, () -> isMachine() && stocks() && shown.getBoolean(AccessPanel.RECOVER),
                () -> List.of(gui("recover_energy"), gui(shown.getBoolean(AccessPanel.ENERGY) ? "recover_energy_on" : "recover_energy_off")));
        energy.icon = () -> shown.getBoolean(AccessPanel.ENERGY) ? List.of() : NOT_BACK;
        energy.thing = () -> shown.getBoolean(AccessPanel.ENERGY) ? com.lumina.ae2_gvt.storage.Fe.key() : null;
        for (Setting each : List.of(mode, recover, energy, role, slot, blocking, insert, together, group, range, pulse))
            controls.button(each);
    }

    private int number() {
        Data chosen = chosen();
        return chosen == null ? 0 : chosen.getInt(AccessPanel.SLOT);
    }

    /** Something that does the same. */
    private static @Nullable Key roleThing(PortRole role) {
        return Access.items.named(switch (role) {
            case MACHINE -> "minecraft:furnace";
            case ITEM_IN -> "minecraft:hopper";
            case FLUID_IN -> "minecraft:bucket";
            case OUTPUT -> "minecraft:dropper";
            case ENERGY -> "minecraft:redstone";
        });
    }

    @Override
    public void update(Data shown) {
        this.shown = shown;
        controls.slots(AccessPanel.CARD, stocks() ? 1 : 0);
    }

    // ── drawing ──

    @Override
    public void draw(Canvas canvas) {
        canvas.text(Text.of("block.ae2_gvt.machine_access_block"), LEFT, 6, LABEL);
        if (stocks())
            place(canvas, AccessPanel.CARD_X, AccessPanel.CARD_Y);
        canvas.text(gui("machines"), LEFT, 20, BIN_X - LEFT - 3, LABEL);
        if (!has()) {
            canvas.text(gui("none_linked"), LEFT, 60, 160, DIM);
            canvas.text(gui("none_linked.how"), LEFT, 72, 160, DIM);
            return;
        }
        for (int i = 0; isLinked() && i < BINS.length; i++)
            bin(canvas, BIN_X + i * BIN_STEP, i + 1, shown.getInt(AccessPanel.ARMED) == i);
        int pages = (shown.getInt(AccessPanel.ALL) + AccessPanel.PER_PAGE - 1) / AccessPanel.PER_PAGE;
        if (pages > 1) {
            arrow(canvas, BACK_X, true);
            arrow(canvas, ON_X, false);
            Text at = Text.plain(shown.getInt(AccessPanel.FIRST) / AccessPanel.PER_PAGE + 1 + "/" + pages);
            canvas.text(at, (BACK_X + BIN + ON_X - canvas.width(at)) / 2, ARROW_Y + 2, LABEL);
        }
        int i = 0;
        for (Data machine : shown.getList(AccessPanel.MACHINES))
            cell(canvas, machine, LEFT + i * CELL, shown.getInt(AccessPanel.FIRST) + i++ == shown.getInt(AccessPanel.SELECTED));
        Data chosen = chosen();
        if (chosen != null)
            place(canvas, chosen);
        if (stocks())
            stock(canvas);
        else
            state(canvas);
    }

    private static final int STOCK_Y = 89, FACES_X = 90, FACES_Y = 119, FACE_STEP = 13;

    /** What is kept in the machine, how much of it under it; and the faces its products are taken from. */
    private void stock(Canvas canvas) {
        int i = 0;
        for (Data each : shown.getList(AccessPanel.KEPT)) {
            int x = LEFT + i++ * CELL;
            place(canvas, x, STOCK_Y);
            Key is = controls.read(each.getData("is"));
            if (is == null)
                continue;
            canvas.key(is, x, STOCK_Y, 16);
            crafting(canvas, x, each.getInt(AccessPanel.CRAFTING));
            Text amount = Text.plain(brief(each.getLong("amount"), is.kind() == Key.Kind.FLUID));
            canvas.text(amount, x + 8 - canvas.width(amount) / 2, STOCK_Y + 18, each.getLong("network") > 0 ? LABEL : OFF);
        }
        if (!shown.getBoolean(AccessPanel.RECOVER))
            return;
        canvas.text(gui("recover_faces"), LEFT, FACES_Y + 2, FACES_X - LEFT - 4, LABEL);
        for (int f = 0; f < 6; f++) {
            boolean on = (shown.getInt(AccessPanel.FROM) & 1 << f) != 0;
            int x = FACES_X + f * FACE_STEP;
            canvas.fill(x, FACES_Y, BIN, BIN, 0xFF413F54);
            canvas.fill(x + 1, FACES_Y + 1, BIN - 2, BIN - 2, on ? CHOSEN : 0xFFCBCCD4);
            face(canvas, f, x, on ? 0xFFFFFFFF : 0xFF7A7E92);
        }
    }

    /** Room for one thing. */
    private static void place(Canvas canvas, int x, int y) {
        canvas.fill(x - 1, y - 1, 18, 18, LIGHT);
        canvas.fill(x, y, 16, 16, 0xFFADB0C4);
        canvas.fill(x, y, 16, 1, FRAME);
    }

    /** In the corner of what is made with the card: a plus while it is, a bar while it cannot be. */
    private static void crafting(Canvas canvas, int x, int state) {
        if (state == Restock.State.IDLE.ordinal())
            return;
        boolean works = state == Restock.State.WORKING.ordinal();
        canvas.fill(x + 9, STOCK_Y, 7, 7, 0xFF282C3C);
        canvas.fill(x + 10, STOCK_Y + 3, 5, 1, works ? 0xFFFFFFFF : 0xFFFFB347);
        if (works)
            canvas.fill(x + 12, STOCK_Y + 1, 1, 5, 0xFFFFFFFF);
    }

    /** Down and up as arrows; the others as on a map, with north on top. */
    private static void face(Canvas canvas, int face, int x, int ink) {
        if (face < 2) {
            for (int i = 0; i < 4; i++)
                canvas.fill(x + 5 - i, FACES_Y + (face == 0 ? 7 - i : 3 + i), 1 + 2 * i, 1, ink);
            return;
        }
        canvas.fill(x + 4, FACES_Y + 4, 3, 3, ink);
        switch (face) {
            case 2 -> canvas.fill(x + 3, FACES_Y + 2, 5, 1, ink);
            case 3 -> canvas.fill(x + 3, FACES_Y + 8, 5, 1, ink);
            case 4 -> canvas.fill(x + 2, FACES_Y + 3, 1, 5, ink);
            default -> canvas.fill(x + 8, FACES_Y + 3, 1, 5, ink);
        }
    }

    /** In three signs or so. */
    private static String brief(long amount, boolean fluid) {
        if (fluid)
            return amount < 1000 ? amount + "m" : brief(amount / 1000, false) + "B";
        return amount < 1000 ? String.valueOf(amount) : amount < 1_000_000 ? amount / 1000 + "K" : amount < 1_000_000_000 ? amount / 1_000_000 + "M" : amount / 1_000_000_000 + "G";
    }

    private void cell(Canvas canvas, Data machine, int x, boolean chosen) {
        Key is = controls.read(machine.getData("is"));
        if (is != null)
            canvas.key(is, x, CELLS, 16);
        PortRole role = PortRole.values()[machine.getInt(AccessPanel.ROLE)];
        Key small = role == PortRole.MACHINE ? controls.read(machine.getData(AccessPanel.ALSO)) : roleThing(role);
        if (small != null)
            canvas.key(small, x + 8, CELLS + 8, 8);
        if (chosen) {       // a line under it and one on each side
            canvas.fill(x - 1, CELLS + 17, 18, 2, CHOSEN);
            canvas.fill(x - 1, CELLS - 1, 1, 18, CHOSEN);
            canvas.fill(x + 16, CELLS - 1, 1, 18, CHOSEN);
        }
        if (machine.getBoolean(AccessPanel.MARK)) {     // a cross
            for (int d = 0; d < 7; d++) {
                canvas.fill(x + 1 + d, CELLS + 1 + d, 2, 1, OFF);
                canvas.fill(x + 7 - d, CELLS + 1 + d, 2, 1, OFF);
            }
        }
    }

    /** A bin with as many dots under it as it takes: some, more, all. */
    private static void bin(Canvas canvas, int x, int dots, boolean armed) {
        canvas.fill(x, BIN_Y, BIN, BIN, armed ? 0xFF7A4A00 : 0xFF413F54);
        canvas.fill(x + 1, BIN_Y + 1, BIN - 2, BIN - 2, armed ? 0xFFF0A020 : 0xFFCBCCD4);
        int ink = armed ? 0xFF2A1800 : 0xFF282C3C;
        canvas.fill(x + 4, BIN_Y + 1, 3, 1, ink);
        canvas.fill(x + 2, BIN_Y + 2, 7, 1, ink);
        canvas.fill(x + 3, BIN_Y + 3, 5, 4, ink);
        for (int d = 0; d < dots; d++)
            canvas.fill(x + 2 + d * 3, BIN_Y + 8, 1, 1, ink);
    }

    private static void arrow(Canvas canvas, int x, boolean back) {
        canvas.fill(x, ARROW_Y, BIN, BIN, 0xFF413F54);
        canvas.fill(x + 1, ARROW_Y + 1, BIN - 2, BIN - 2, 0xFFCBCCD4);
        for (int i = 0; i < 4; i++)
            canvas.fill(x + (back ? 3 + i : 7 - i), ARROW_Y + 5 - i, 1, 1 + 2 * i, 0xFF282C3C);
    }

    /** The machine it also stands for, and where it is. */
    private void place(Canvas canvas, Data chosen) {
        canvas.fill(LEFT, 54, 160, 30, FRAME);
        canvas.fill(LEFT + 1, 55, 158, 28, 0xFFD3D4DD);
        Text at = Text.plain(chosen.getString("at")), face = gui("face." + chosen.getString("face"));
        int left = 166 - Math.max(canvas.width(at), canvas.width(face));
        canvas.text(at, 166 - canvas.width(at), 60, DIM);
        canvas.text(face, 166 - canvas.width(face), 72, DIM);
        if (role() != PortRole.MACHINE) {
            canvas.text(gui("role." + role().name().toLowerCase(Locale.ROOT)), 14, 60, left - 18, LABEL);
            if (isInput())
                canvas.text(gui("slot_is", number()), 14, 72, left - 18, DIM);
            return;
        }
        canvas.fill(ALSO_X - 1, ALSO_Y - 1, 18, 18, LIGHT);
        canvas.fill(ALSO_X, ALSO_Y, 16, 16, 0xFFADB0C4);
        canvas.fill(ALSO_X, ALSO_Y, 16, 1, FRAME);
        Key also = controls.read(chosen.getData(AccessPanel.ALSO));
        if (also == null) {     // a plus: something may be put there
            canvas.fill(17, 67, 8, 2, 0xFF8A8FA6);
            canvas.fill(20, 64, 2, 8, 0xFF8A8FA6);
        } else {
            canvas.key(also, ALSO_X, ALSO_Y, 16);
        }
        canvas.text(gui("also_label"), 36, 60, left - 40, LABEL);
        canvas.text(also == null ? gui("not_set") : Text.plain(also.displayName()), 36, 72, left - 40, also == null ? DIM : LABEL);
    }

    private void state(Canvas canvas) {
        String state = shown.getString(AccessPanel.STATE);
        if (state.isEmpty())
            return;
        canvas.fill(LEFT, 88, 161, 1, FRAME);
        canvas.fill(LEFT, 89, 161, 1, LIGHT);
        long fed = shown.getLong(AccessPanel.FED), total = shown.getLong(AccessPanel.TOTAL);
        boolean feeding = state.equals("feeding"), working = state.equals("working");
        Key output = controls.read(shown.getData(AccessPanel.OUTPUT));
        if (output != null) {
            Text count = feeding ? gui("progress", fed, total) : gui("runs", shown.getLong(AccessPanel.RUNS));
            int right = 168 - canvas.width(count);
            canvas.key(output, LEFT, 92, 14);
            canvas.text(count, right, 95, LABEL);
            canvas.text(Text.plain(output.displayName()), 26, 95, right - 30, LABEL);
        }
        canvas.fill(LEFT, 108, 160, 6, FRAME);
        if (feeding && total > 0)
            canvas.fill(LEFT, 108, (int) Math.round(160 * Math.min(1.0, (double) fed / total)), 6, CHOSEN);
        canvas.text(gui("state." + state), LEFT, 118, 160, feeding || working ? ON : state.equals("idle") ? DIM : OFF);
    }

    // ── the mouse ──

    private static boolean in(int x, int y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    /** Which machine of the page is there, or -1. */
    private int cellAt(int x, int y) {
        int i = Math.floorDiv(x - LEFT, CELL);
        return y >= CELLS && y < CELLS + 16 && i >= 0 && i < shown.getList(AccessPanel.MACHINES).size() ? i : -1;
    }

    private int binAt(int x, int y) {
        for (int i = 0; i < BINS.length; i++)
            if (isLinked() && in(x, y, BIN_X + i * BIN_STEP, BIN_Y, BIN, BIN))
                return i;
        return -1;
    }

    private int stockAt(int x, int y) {
        int i = Math.floorDiv(x - LEFT, CELL);
        return isMachine() && stocks() && y >= STOCK_Y && y < STOCK_Y + 27 && i >= 0 && i < Stock.SLOTS ? i : -1;
    }

    private int faceAt(int x, int y) {
        for (int f = 0; f < 6; f++)
            if (isMachine() && stocks() && shown.getBoolean(AccessPanel.RECOVER) && in(x, y, FACES_X + f * FACE_STEP, FACES_Y, BIN, BIN))
                return f;
        return -1;
    }

    /** The machine clicked last, and when: twice shows it in the world. */
    private int before = -1;
    private long clickedAt;

    private void twice(int machine) {
        long now = System.currentTimeMillis();
        if (machine == before && now - clickedAt < 400)
            controls.act(AccessPanel.POINT, machine);
        before = machine;
        clickedAt = now;
    }

    @Override
    public boolean clicked(int x, int y, int button) {
        int cell = cellAt(x, y), bin = binAt(x, y), kept = stockAt(x, y), face = faceAt(x, y);
        if (kept >= 0) {
            controls.act(AccessPanel.STOCK, kept * AccessPanel.WAYS + (button == 1 ? AccessPanel.RIGHT : AccessPanel.LEFT) + (controls.isShiftDown() ? AccessPanel.SHIFT_LEFT : 0));
            return true;
        }
        if (face >= 0) {
            controls.act(AccessPanel.FACE, face);
            return true;
        }
        if (cell >= 0 && !controls.isShiftDown())
            twice(shown.getInt(AccessPanel.FIRST) + cell);
        if (cell >= 0)
            controls.act(controls.isShiftDown() ? AccessPanel.MARK : AccessPanel.SELECT, shown.getInt(AccessPanel.FIRST) + cell);
        else if (bin >= 0)
            controls.act(AccessPanel.REMOVE, bin);
        else if (in(x, y, BACK_X, ARROW_Y, BIN, BIN))
            controls.act(AccessPanel.PAGE, -1);
        else if (in(x, y, ON_X, ARROW_Y, BIN, BIN))
            controls.act(AccessPanel.PAGE, 1);
        else if (isMachine() && in(x, y, ALSO_X, ALSO_Y, 16, 16))
            controls.act(AccessPanel.ALSO, 0);
        else
            return false;
        return true;
    }

    @Override
    public List<Text> hint(int x, int y) {
        int cell = cellAt(x, y), bin = binAt(x, y);
        if (cell >= 0) {
            Data machine = shown.getList(AccessPanel.MACHINES).getData(cell);
            Key is = controls.read(machine.getData("is")), also = controls.read(machine.getData(AccessPanel.ALSO));
            List<Text> out = new ArrayList<>();
            out.add(is == null ? gui("unloaded") : Text.plain(is.displayName()));
            out.add(Text.plain(machine.getString("at")));
            PortRole role = PortRole.values()[machine.getInt(AccessPanel.ROLE)];
            if (role != PortRole.MACHINE)
                out.add(gui("role." + role.name().toLowerCase(Locale.ROOT)));
            if (also != null)
                out.add(gui("also", also.displayName()));
            if (machine.getBoolean(AccessPanel.MARK))
                out.add(gui("marked"));
            out.add(gui("cell_hint"));
            if (isLinked())
                out.add(gui("mark_hint"));
            return out;
        }
        int kept = stockAt(x, y), face = faceAt(x, y);
        if (kept >= 0) {
            Data each = shown.getList(AccessPanel.KEPT).size() > kept ? shown.getList(AccessPanel.KEPT).getData(kept) : new Data();
            Key is = controls.read(each.getData("is"));
            if (is == null)
                return List.of(gui("stock"), gui("stock_empty"), gui("stock_fluid"));
            List<Text> out = new ArrayList<>(List.of(Text.plain(is.displayName()), gui("keep", each.getLong("amount")), gui("in_network", each.getLong("network"))));
            int state = each.getInt(AccessPanel.CRAFTING);
            if (state != Restock.State.IDLE.ordinal()) {
                String craft = "craft." + (state == Restock.State.WORKING.ordinal() ? "running" : "retry");
                out.add(gui(craft));
                out.add(gui(craft + "_desc"));
            }
            out.add(gui("stock_change"));
            out.add(gui("stock_double"));
            return out;
        }
        if (face >= 0)
            return List.of(gui("recover_face", gui("face." + com.lumina.bridge.Face.values()[face].getName())),
                    gui((shown.getInt(AccessPanel.FROM) & 1 << face) != 0 ? "recover_face_on" : "recover_face_off"));
        if (stocks() && in(x, y, AccessPanel.CARD_X, AccessPanel.CARD_Y, 16, 16))
            return List.of(gui("card"), gui("card_hint"));
        if (bin >= 0)
            return List.of(gui("remove." + BINS[bin]), gui("remove." + BINS[bin] + ".desc"), gui(shown.getInt(AccessPanel.ARMED) == bin ? "remove_armed" : "remove_twice"));
        if (isMachine() && in(x, y, ALSO_X, ALSO_Y, 16, 16))
            return List.of(gui("also_label"), gui("also_hint"));
        return List.of();
    }
}
