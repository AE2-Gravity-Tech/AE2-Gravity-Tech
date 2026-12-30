package com.lumina.twinstar.client.graph;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Field;
import com.lumina.twinstar.graph.GraphNode;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static com.lumina.twinstar.client.graph.GraphText.window;

/** A small window over the graph in which one setting is changed. A press outside of it closes it. */
abstract class GraphPopup {
    int x, y, w, h;
    /** what the player types into, if anything; the screen owns its focus */
    @Nullable Field box;
    /** its left edge, as last drawn */
    int boxX;
    boolean closed;

    void place(int atX, int atY, int screenW, int screenH) {
        x = Math.max(4, Math.min(atX, screenW - w - 4));
        y = Math.max(4, Math.min(atY, screenH - h - 4));
    }

    boolean has(double mx, double my) {
        return mx >= x - 1 && mx < x + w + 1 && my >= y - 1 && my < y + h + 1;
    }

    abstract void draw(Brush g, int mx, int my);

    abstract void click(double mx, double my);

    void scroll(double by) {
    }

    /** Enter. */
    void accept() {
    }

    /** What the pointer is over, to name it. */
    @Nullable String hint(double mx, double my) {
        return null;
    }

    static Field field(int max, String hint, Predicate<String> allowed, String value) {
        Field f = new Field(window(), max, hint, allowed);
        f.text(value);
        return f;
    }

    void drawBox(Brush g, int bx, int by, int bw) {
        GraphPaint.framed(g, bx, by, bw, 16, 3, GraphPaint.FIELD, box != null && box.isFocused() ? GraphPaint.ACCENT : GraphPaint.LINE);
        if (box != null) {
            boxX = bx + 5;
            box.draw(g, boxX, by + 4, bw - 10);
        }
    }

    static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    void button(Brush g, String text, int bx, int by, int bw, boolean main, int mx, int my) {
        boolean hot = in(mx, my, bx, by, bw, 16);
        GraphPaint.round(g, bx, by, bw, 16, 3, main ? hot ? 0xFF8BBAFF : GraphPaint.ACCENT : hot ? GraphPaint.CARD_HOT : GraphPaint.CARD);
        text = window().cut(text, bw - 4);
        g.text(text, bx + (bw - window().width(text)) / 2, by + 4, main ? GraphPaint.ON_ACCENT : GraphPaint.TEXT);
    }

    /** One line of a list, with an item in front when it stands for one. */
    record Option(String text, @Nullable Key icon, Runnable pick) {
    }

    /** A list to pick one line from. */
    static final class Options extends GraphPopup {
        private static final int ROW = 16, MOST = 12;
        private final List<Option> options;
        private int first;

        Options(List<Option> options) {
            this.options = options;
            w = 60;
            for (Option o : options)
                w = Math.min(200, Math.max(w, window().width(o.text) + (o.icon != null ? 30 : 14)));
            h = Math.min(MOST, options.size()) * ROW + 6;
        }

        @Override
        void draw(Brush g, int mx, int my) {
            for (int i = 0; i < Math.min(MOST, options.size()); i++) {
                Option o = options.get(first + i);
                int top = y + 3 + i * ROW;
                if (in(mx, my, x + 3, top, w - 6, ROW))
                    GraphPaint.round(g, x + 3, top, w - 6, ROW, 3, GraphPaint.CARD_HOT);
                if (o.icon != null)
                    g.key(o.icon, x + 6, top + 2, 12);
                int tx = x + (o.icon != null ? 22 : 7);
                g.text(window().cut(o.text, x + w - 6 - tx), tx, top + 4, GraphPaint.TEXT);
            }
            if (options.size() > MOST) {
                int bar = Math.max(8, (h - 6) * MOST / options.size());
                int at = (h - 6 - bar) * first / (options.size() - MOST);
                GraphPaint.box(g, x + w - 3, y + 3 + at, x + w - 1, y + 3 + at + bar, GraphPaint.LINE);
            }
        }

        @Override
        void click(double mx, double my) {
            int i = (int) Math.floor((my - y - 3) / ROW);
            if (i >= 0 && i < Math.min(MOST, options.size())) {
                closed = true;
                options.get(first + i).pick.run();
            }
        }

        @Override
        void scroll(double by) {
            first = Math.max(0, Math.min(options.size() - MOST, first - (int) Math.signum(by) * 2));
        }
    }

    /** One line to type. */
    static final class Typed extends GraphPopup {
        private final Consumer<String> done;

        Typed(String value, int max, @Nullable String allowed, Consumer<String> done) {
            this.done = done;
            w = 120;
            h = 24;
            box = field(max, "", s -> allowed == null || s.matches(allowed), value);
        }

        @Override
        void draw(Brush g, int mx, int my) {
            drawBox(g, x + 4, y + 4, w - 8);
        }

        @Override
        void click(double mx, double my) {
        }

        @Override
        void accept() {
            closed = true;
            done.accept(box.text());
        }
    }

    /** Something out of all there is, found by its name. */
    static final class Keys extends GraphPopup {
        private static final int COLUMNS = 9, ROWS = 6, CELL = 18;
        /** Every item with its name, for one language: tens of thousands in a large pack. */
        private static List<Entry> everything = List.of();
        private static @Nullable String everythingIn;
        private final List<Entry> all = new ArrayList<>();
        private final List<Key> likely = new ArrayList<>();
        private final Consumer<Key> done;
        private final boolean blocksOnly;
        private List<Key> shown = List.of();
        private int first;
        private @Nullable String searched;

        private record Entry(Key key, String name, String id) {
            static Entry of(Key key) {
                return new Entry(key, key.displayName().toLowerCase(Locale.ROOT), key.id());
            }
        }

        /**
         * @param near       what is likely meant: it comes first, and alone while nothing is typed
         * @param blocksOnly machines: only what can stand in the world
         */
        Keys(Collection<Key> near, boolean blocksOnly, Consumer<Key> done) {
            this.done = done;
            w = COLUMNS * CELL + 10;
            h = ROWS * CELL + 30;
            box = field(48, GraphText.of("search_items"), t -> true, "");
            this.blocksOnly = blocksOnly;
            for (Key k : new LinkedHashSet<>(near))
                if (isWanted(k))
                    likely.add(k);
        }

        private boolean isWanted(Key k) {
            return !blocksOnly || window().isBlock(k);
        }

        /** The names are read only once something is typed. */
        private void readNames() {
            String language = window().language();
            if (!language.equals(everythingIn)) {
                List<Entry> read = new ArrayList<>();
                for (Key k : window().everything())
                    read.add(Entry.of(k));
                everything = read;
                everythingIn = language;
            }
            Set<Key> had = new HashSet<>(likely);
            for (Key k : likely)
                all.add(Entry.of(k));
            for (Entry e : everything)
                if (isWanted(e.key) && !had.contains(e.key))
                    all.add(e);
        }

        private void search() {
            String now = box.text().trim().toLowerCase(Locale.ROOT);
            if (now.equals(searched))
                return;
            searched = now;
            first = 0;
            if (now.isEmpty()) {
                shown = likely;
                return;
            }
            if (all.isEmpty())
                readNames();
            List<Key> found = new ArrayList<>();
            for (Entry e : all)
                if (e.name.contains(now) || e.id.contains(now))
                    found.add(e.key);
            shown = found;
        }

        @Override
        void draw(Brush g, int mx, int my) {
            search();
            drawBox(g, x + 5, y + 5, w - 10);
            for (int i = 0; i < COLUMNS * ROWS && first + i < shown.size(); i++) {
                int cx = x + 5 + i % COLUMNS * CELL, cy = y + 25 + i / COLUMNS * CELL;
                if (in(mx, my, cx, cy, CELL, CELL))
                    GraphPaint.round(g, cx, cy, CELL, CELL, 3, GraphPaint.CARD_HOT);
                g.key(shown.get(first + i), cx + 1, cy + 1, 16);
            }
            if (shown.isEmpty())
                g.text(GraphText.of("nothing_found"), x + 8, y + 32, GraphPaint.DIM);
        }

        private @Nullable Key at(double mx, double my) {
            int c = (int) Math.floor((mx - x - 5) / CELL), r = (int) Math.floor((my - y - 25) / CELL);
            int i = first + r * COLUMNS + c;
            return c < 0 || c >= COLUMNS || r < 0 || r >= ROWS || i >= shown.size() ? null : shown.get(i);
        }

        @Override
        @Nullable String hint(double mx, double my) {
            Key k = at(mx, my);
            return k == null ? null : k.displayName();
        }

        @Override
        void click(double mx, double my) {
            Key k = at(mx, my);
            if (k != null) {
                closed = true;
                done.accept(k);
            }
        }

        @Override
        void accept() {
            if (!shown.isEmpty()) {
                closed = true;
                done.accept(shown.get(0));
            }
        }

        @Override
        void scroll(double by) {
            int last = Math.max(0, (shown.size() + COLUMNS - 1) / COLUMNS - ROWS) * COLUMNS;
            first = Math.max(0, Math.min(last, first - (int) Math.signum(by) * COLUMNS));
        }
    }

    /** Where something is: blocks picked around the machine seen from above, or the blocks of one kind near it. */
    static final class Place extends GraphPopup {
        private static final int REACH = 3, CELL = 15, SIZE = 2 * REACH + 1;
        private Data place;
        private final Consumer<Data> done;
        private final Consumer<Consumer<Key>> chooseBlock;
        private int level;

        Place(Data now, Consumer<Consumer<Key>> chooseBlock, Consumer<Data> done) {
            this.place = GraphNode.copy(now);
            this.done = done;
            this.chooseBlock = chooseBlock;
            int[] cells = cells();
            level = cells.length >= 3 ? cells[1] : 0;
            w = SIZE * CELL + 112;
            h = SIZE * CELL + 48;
            box = field(3, "", s -> s.matches("[0-9]*"), place.getInt("gui") > 0 ? "" + place.getInt("gui") : "");
        }

        private int[] cells() {
            int[] c = place.getIntArray("cells");
            return c.length < 3 && place.getString("near").isEmpty() ? new int[]{0, 0, 0} : c;
        }

        private boolean isPicked(int right, int front) {
            int[] c = cells();
            for (int i = 0; i + 2 < c.length; i += 3)
                if (c[i] == right && c[i + 1] == level && c[i + 2] == front)
                    return true;
            return false;
        }

        private void toggle(int right, int front) {
            List<Integer> out = new ArrayList<>();
            int[] c = cells();
            boolean was = isPicked(right, front);
            // the machine alone is what stands there by itself: picking another place moves it
            boolean onlyMachine = c.length == 3 && c[0] == 0 && c[1] == 0 && c[2] == 0;
            for (int i = 0; i + 2 < c.length; i += 3)
                if (!(c[i] == right && c[i + 1] == level && c[i + 2] == front) && !(onlyMachine && !was))
                    out.addAll(List.of(c[i], c[i + 1], c[i + 2]));
            if (!was)
                out.addAll(List.of(right, level, front));
            place.putIntArray("cells", out.stream().mapToInt(Integer::intValue).toArray());
            place = GraphNode.without(place, "near", "block");
        }

        private int side() {
            return x + SIZE * CELL + 16;
        }

        @Override
        void draw(Brush g, int mx, int my) {
            g.text(GraphText.of("side.front"), x + 8 + (SIZE * CELL - window().width(GraphText.of("side.front"))) / 2, y + 5, GraphPaint.DIM);
            for (int r = 0; r < SIZE; r++)
                for (int c = 0; c < SIZE; c++) {
                    int right = c - REACH, front = REACH - r, cx = x + 8 + c * CELL, cy = y + 16 + r * CELL;
                    boolean picked = isPicked(right, front), machine = right == 0 && front == 0 && level == 0;
                    GraphPaint.round(g, cx, cy, CELL - 2, CELL - 2, 2, picked ? GraphPaint.ACCENT
                            : in(mx, my, cx, cy, CELL, CELL) ? GraphPaint.CARD_HOT : GraphPaint.FIELD);
                    if (machine)
                        GraphPaint.framed(g, cx + 4, cy + 4, 5, 5, 1, picked ? GraphPaint.ACCENT : GraphPaint.FIELD, picked ? GraphPaint.ON_ACCENT : GraphPaint.DIM);
                    else if (picked)
                        GraphPaint.diamond(g, cx + 6, cy + 6, 3, GraphPaint.ON_ACCENT);
                }
            int by = y + 16 + SIZE * CELL + 6;
            button(g, "−", x + 8, by, 16, false, mx, my);
            String height = GraphText.of("place.height", level);
            g.text(height, x + 8 + (SIZE * CELL - 2 - window().width(height)) / 2, by + 4, GraphPaint.TEXT);
            button(g, "+", x + 8 + SIZE * CELL - 18, by, 16, false, mx, my);

            int sx = side(), sw = w - (sx - x) - 8;
            g.text(GraphText.of("place.sides"), sx, y + 5, GraphPaint.DIM);
            for (int i = 0; i < 6; i++) {
                int fx = sx + i % 3 * (sw / 3), fy = y + 16 + i / 3 * 18;
                boolean on = (place.getInt("faces") & 1 << i) != 0;
                button(g, GraphText.of("side." + GraphText.SIDES[i]), fx, fy, sw / 3 - 2, on, mx, my);
            }
            g.text(window().cut(GraphText.of("place.gui_slot"), sw - 34), sx, y + 60, GraphPaint.DIM);
            drawBox(g, sx + sw - 32, y + 56, 30);
            boolean near = !place.getString("near").isEmpty();
            button(g, near ? GraphText.place(place) : GraphText.of("place.choose_near"), sx, y + 78, sw - 2, near, mx, my);
            button(g, GraphText.of("done"), sx, by, sw - 2, true, mx, my);
        }

        @Override
        void click(double mx, double my) {
            int c = (int) Math.floor((mx - x - 8) / CELL), r = (int) Math.floor((my - y - 16) / CELL);
            if (c >= 0 && c < SIZE && r >= 0 && r < SIZE) {
                toggle(c - REACH, REACH - r);
                return;
            }
            int by = y + 16 + SIZE * CELL + 6;
            if (in(mx, my, x + 8, by, 16, 16))
                level = Math.max(-REACH, level - 1);
            if (in(mx, my, x + 8 + SIZE * CELL - 18, by, 16, 16))
                level = Math.min(REACH, level + 1);
            int sx = side(), sw = w - (sx - x) - 8;
            for (int i = 0; i < 6; i++)
                if (in(mx, my, sx + i % 3 * (sw / 3), y + 16 + i / 3 * 18, sw / 3 - 2, 16))
                    place.putInt("faces", place.getInt("faces") ^ 1 << i);
            if (in(mx, my, sx, y + 78, sw - 2, 16)) {
                if (!place.getString("near").isEmpty()) {
                    place = GraphNode.without(place, "near", "block");
                } else {
                    closed = true;
                    chooseBlock.accept(k -> {
                        place = GraphNode.without(place, "cells").putString("near", k.variety()).put("block", window().write(k));
                        accept();
                    });
                }
            }
            if (in(mx, my, sx, by, sw - 2, 16))
                accept();
        }

        @Override
        void accept() {
            closed = true;
            int gui = box.text().isEmpty() ? 0 : Integer.parseInt(box.text());
            if (gui > 0)
                place.putInt("gui", gui);
            else
                place = GraphNode.without(place, "gui");
            if (place.getIntArray("cells").length == 0)
                place = GraphNode.without(place, "cells");
            done.accept(place);
        }
    }
}
