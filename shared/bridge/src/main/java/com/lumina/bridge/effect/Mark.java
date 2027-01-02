package com.lumina.bridge.effect;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Something pointed out in the world: a box from one corner to the other, or a line between two places.
 *
 * @param fill    how much its faces cover, to 255; {@code edge} its lines
 * @param through seen through walls
 */
public record Mark(boolean line, double x0, double y0, double z0, double x1, double y1, double z1, int rgb, int fill, int edge, boolean through) {
    private static final double OUT = 0.004;
    private static final int FILL = 0x38, EDGE = 0xE6;

    public Mark(boolean line, double x0, double y0, double z0, double x1, double y1, double z1, int rgb) {
        this(line, x0, y0, z0, x1, y1, z1, rgb, FILL, EDGE, true);
    }

    public Mark with(int fill, int edge, boolean through) {
        return new Mark(line, x0, y0, z0, x1, y1, z1, rgb, fill, edge, through);
    }

    /** One side of a block. */
    public static Mark face(Pos at, Face side, int rgb) {
        int x = Math.max(side.dx, 0), y = Math.max(side.dy, 0), z = Math.max(side.dz, 0);
        return new Mark(false, at.x() + x, at.y() + y, at.z() + z, at.x() + (side.dx == 0 ? 1 : x), at.y() + (side.dy == 0 ? 1 : y), at.z() + (side.dz == 0 ? 1 : z), rgb);
    }

    /** The whole block. */
    public static Mark block(Pos at, int rgb) {
        return new Mark(false, at.x() - OUT, at.y() - OUT, at.z() - OUT, at.x() + 1 + OUT, at.y() + 1 + OUT, at.z() + 1 + OUT, rgb);
    }

    /** What sits on one side within the block, {@code deep} into it and {@code in} from its edges. */
    public static Mark side(Pos at, Face side, double in, double deep, int rgb) {
        double[] from = {in, in, in}, to = {1 - in, 1 - in, 1 - in};
        int axis = side.dx != 0 ? 0 : side.dy != 0 ? 1 : 2;
        boolean far = side.dx + side.dy + side.dz > 0;
        from[axis] = far ? 1 - deep : -OUT;
        to[axis] = far ? 1 + OUT : deep;
        return new Mark(false, at.x() + from[0], at.y() + from[1], at.z() + from[2], at.x() + to[0], at.y() + to[1], at.z() + to[2], rgb);
    }

    /** From the middle of one block, or of a side of it, to that of another; null for the block's own middle. */
    public static Mark line(Pos from, Face fromSide, Pos to, Face toSide, int rgb) {
        return new Mark(true, middle(from.x(), fromSide == null ? 0 : fromSide.dx), middle(from.y(), fromSide == null ? 0 : fromSide.dy),
                middle(from.z(), fromSide == null ? 0 : fromSide.dz), middle(to.x(), toSide == null ? 0 : toSide.dx), middle(to.y(), toSide == null ? 0 : toSide.dy),
                middle(to.z(), toSide == null ? 0 : toSide.dz), rgb);
    }

    private static double middle(int at, int side) {
        return at + 0.5 + side * 0.5;
    }

    // ── from the server to the player's computer ──

    public static Data write(String name, List<Mark> marks, int ticks) {
        DataList all = new DataList();
        for (Mark m : marks)
            all.add(new Data().putBoolean("line", m.line).putDouble("a", m.x0).putDouble("b", m.y0).putDouble("c", m.z0).putDouble("d", m.x1).putDouble("e", m.y1)
                    .putDouble("f", m.z1).putInt("rgb", m.rgb));
        return new Data().putString("name", name).put("marks", all).putInt("ticks", ticks);
    }

    private static final int MILLIS_PER_TICK = 50;
    private record Shown(List<Mark> marks, long until) {
    }

    private static final Map<String, Shown> SHOWN = new LinkedHashMap<>();

    /** They take the place of those of the same name. On the player's computer, as is {@link #shown}. */
    public static void read(Data data) {
        List<Mark> now = new ArrayList<>();
        for (Data m : data.getList("marks"))
            now.add(new Mark(m.getBoolean("line"), m.getDouble("a"), m.getDouble("b"), m.getDouble("c"), m.getDouble("d"), m.getDouble("e"), m.getDouble("f"), m.getInt("rgb")));
        SHOWN.put(data.getString("name"), new Shown(now, System.currentTimeMillis() + (long) data.getInt("ticks") * MILLIS_PER_TICK));
    }

    private static List<Mark> held = List.of();

    /** Besides those the server told of, until the next call. */
    public static void now(List<Mark> marks) {
        held = marks;
    }

    public static List<Mark> shown() {
        if (SHOWN.isEmpty())
            return held;
        long now = System.currentTimeMillis();
        SHOWN.values().removeIf(s -> now >= s.until);
        List<Mark> out = new ArrayList<>();
        SHOWN.values().forEach(s -> out.addAll(s.marks));
        out.addAll(held);
        return out;
    }

    // ── what a version draws ──

    /** The corners of its faces, four for each, as x, y, z. */
    public double[][] faces() {
        double[][] c = corners();
        if (!line && (x0 == x1 || y0 == y1 || z0 == z1))        // flat: the one face
            return x0 == x1 ? new double[][]{c[0], c[3], c[7], c[4]} : y0 == y1 ? new double[][]{c[0], c[1], c[5], c[4]} : new double[][]{c[0], c[1], c[2], c[3]};
        int[] order = {0, 1, 2, 3, 5, 4, 7, 6, 4, 0, 3, 7, 1, 5, 6, 2, 3, 2, 6, 7, 4, 5, 1, 0};
        double[][] out = new double[line ? 0 : order.length][];
        for (int i = 0; i < out.length; i++)
            out[i] = c[order[i]];
        return out;
    }

    /** The ends of its edges, two for each; of a line itself. */
    public double[][] edges() {
        if (line)
            return new double[][]{{x0, y0, z0}, {x1, y1, z1}};
        double[][] c = corners();
        int[] order = {0, 1, 1, 2, 2, 3, 3, 0, 4, 5, 5, 6, 6, 7, 7, 4, 0, 4, 1, 5, 2, 6, 3, 7};
        double[][] out = new double[order.length][];
        for (int i = 0; i < out.length; i++)
            out[i] = c[order[i]];
        return out;
    }

    private double[][] corners() {
        return new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
    }
}
