package com.lumina.ae2_gvt.building;

import com.lumina.bridge.Face;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.recipe.Live;
import com.lumina.bridge.screen.Canvas;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A structure to be looked at from all sides: dragging turns it, the wheel brings it nearer, and with shift takes its layers off. The picture is worked out here, one ray
 * through the cells for each pixel, and only when something has changed: so it is the same whatever the game draws with.
 */
final class StructureView implements Live {
    private static final int BACK = 0xFF2A2A33, SIDE = 16, FINE = 2, BUTTON = 9, CLEAR = 128;
    private static final double TURN = 0.02, NEARER = 1.15, MOST_PITCH = 1.5;
    private static final long REST_MILLIS = 150;
    private static final String SAYS = "gui.ae2_gvt.structures.";
    /** How bright each side is: bottom, top, north, south, west, east. */
    private static final double[] LIGHT = {0.5, 1, 0.8, 0.8, 0.6, 0.6};

    private final Definition<Block> def;
    private final int left, top, width, height;

    private RoleField<Block> field;
    /** What is where: 0 for nothing, else the number of a block from 1 on. */
    private byte[] cells;
    private List<Block> blocks;
    private int[][] sides;
    private int @Nullable [] place;

    private double yaw = 0.7, pitch = 0.5, zoom = 1;
    private int layers;
    private boolean wasDown, turns, rough, changed = true;
    private double lastX, lastY;
    private long moved;
    private int version;
    private Canvas.@Nullable Pixels picture;

    StructureView(Definition<Block> def, int left, int top, int width, int height) {
        this.def = def;
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
    }

    /** Its controller as it stands unturned. */
    static @Nullable Block controller(Definition<Block> def) {
        for (String id : new String[]{"twin_star_hub", "fusion_controller", "large_gravity_factory", "graviton_collider", "space_elevator"}) {
            Block block = new Block(GravityTech.ID + ":" + id, Face.SOUTH, Half.WHOLE);
            if (def.anchorMatches(block))
                return block;
        }
        return null;
    }

    /** On the first look at it: the largest has millions of cells. */
    private void read() {
        if (field != null)
            return;
        field = def.field(def.paramCombos().get(0));
        layers = field.sizeY();
        cells = new byte[field.volume()];
        blocks = new ArrayList<>();
        Map<Role<Block>, Byte> numbers = new HashMap<>();
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < cells.length; i++) {
            Role<Block> role = field.role(i);
            if (role == null)
                continue;
            cells[i] = numbers.computeIfAbsent(role, r -> {
                Block block = r == def.anchorRole() ? controller(def) : Choices.plain(def, r, false);
                if (block == null)
                    return (byte) 0;
                blocks.add(block);
                return (byte) blocks.size();
            });
            if (role == def.anchorRole()) {
                double x = field.x(i) + 0.5 - field.sizeX() / 2.0, y = field.y(i) + 0.5 - field.sizeY() / 2.0, z = field.z(i) + 0.5 - field.sizeZ() / 2.0;
                if (x * x + y * y + z * z < nearest) {
                    nearest = x * x + y * y + z * z;
                    place = new int[]{field.x(i), field.y(i), field.z(i)};
                }
            }
        }
    }

    @Override
    public List<Text> first() {
        read();
        return place == null ? List.of() : List.of(Text.of(SAYS + "controller", place[1] + 1, field.sizeY(), place[0] + 1, place[2] + 1));
    }

    private boolean isOver(double x, double y) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    /** Nearer, farther, a layer fewer, one more: from the right, at the bottom. -1 beside them. */
    private int button(double x, double y) {
        int at = (int) Math.floor((left + width - x) / (BUTTON + 1));
        return x < left + width && y >= top + height - BUTTON - 1 && y < top + height && at >= 0 && at < 4 ? 3 - at : -1;
    }

    private void layer(int by) {
        int now = Math.max(1, Math.min(field.sizeY(), layers + by));
        changed |= now != layers;
        layers = now;
    }

    private void nearer(double by) {
        zoom = Math.max(0.3, Math.min(8, zoom * by));
        changed = true;
    }

    @Override
    public boolean scrolled(double x, double y, double by, boolean shift) {
        if (!isOver(x, y))
            return false;
        read();
        if (shift)
            layer(by > 0 ? 1 : -1);
        else
            nearer(by > 0 ? NEARER : 1 / NEARER);
        return true;
    }

    @Override
    public List<Text> hint(double x, double y, boolean wheel) {
        return isOver(x, y) ? List.of(Text.of(SAYS + (wheel ? "hint" : "buttons"))) : List.of();
    }

    @Override
    public void draw(Canvas to, double x, double y, boolean down, boolean wheel) {
        read();
        if (sides == null)
            sides = blocks.stream().map(to::side).toArray(int[][]::new);
        long now = System.currentTimeMillis();
        if (down && !wasDown) {
            int pressed = wheel ? -1 : button(x, y);
            if (pressed == 0 || pressed == 1)
                nearer(pressed == 0 ? NEARER : 1 / NEARER);
            else if (pressed > 1)
                layer(pressed == 2 ? -1 : 1);
            turns = pressed < 0 && isOver(x, y);
        } else if (down && turns && (x != lastX || y != lastY)) {
            yaw += (x - lastX) * TURN;
            pitch = Math.max(-MOST_PITCH, Math.min(MOST_PITCH, pitch + (y - lastY) * TURN));
            changed = true;
            moved = now;
        }
        wasDown = down;
        lastX = x;
        lastY = y;
        boolean turning = now - moved < REST_MILLIS;
        if (changed || rough && !turning) {     // coarse while it turns, and fine once it rests
            rough = turning;
            changed = false;
            int fine = rough ? 1 : FINE;
            picture = new Canvas.Pixels("structure", ++version * 31 + def.id().hashCode(), width * fine, height * fine, render(width * fine, height * fine));
        }
        to.pixels(picture, left, top, width, height);
        if (layers < field.sizeY())
            to.text(Text.plain(layers + " / " + field.sizeY()), left + 3, top + 3, 0xFFFFFFFF);
        if (!wheel)
            for (int i = 0; i < 4; i++) {
                int bx = left + width - (4 - i) * (BUTTON + 1), by = top + height - BUTTON - 1;
                to.fill(bx, by, BUTTON, BUTTON, button(x, y) == i ? 0xFF5A5A70 : 0xFF404052);
                if (i < 2) {
                    to.fill(bx + 2, by + 4, 5, 1, 0xFFFFFFFF);
                    if (i == 0)
                        to.fill(bx + 4, by + 2, 1, 5, 0xFFFFFFFF);
                } else
                    for (int row = 0; row < 3; row++)
                        to.fill(bx + 4 - row, by + (i == 3 ? 3 + row : 5 - row), 1 + 2 * row, 1, 0xFFFFFFFF);
            }
    }

    private int[] render(int wide, int high) {
        int[] out = new int[wide * high];
        int sx = field.sizeX(), sy = field.sizeY(), sz = field.sizeZ();
        double size = Math.sqrt((double) sx * sx + (double) sy * sy + (double) sz * sz), scale = high / size * zoom;
        double cy = Math.cos(yaw), ny = Math.sin(yaw), cp = Math.cos(pitch), np = Math.sin(pitch);
        // the screen's axes in the structure's: right, up, and towards the eye
        double[] right = {cy, 0, ny}, up = {np * ny, cp, -np * cy}, eye = {-cp * ny, np, cp * cy};
        for (int py = 0; py < high; py++)
            for (int px = 0; px < wide; px++) {
                double a = (px + 0.5 - wide / 2.0) / scale, b = (high / 2.0 - py - 0.5) / scale;
                out[py * wide + px] = ray(sx / 2.0 + a * right[0] + b * up[0] + size * eye[0], sy / 2.0 + a * right[1] + b * up[1] + size * eye[1], sz / 2.0 + a * right[2] + b * up[2] + size * eye[2],
                        -eye[0], -eye[1], -eye[2]);
            }
        return out;
    }

    /** Cell by cell from where it comes in until it meets something. */
    private int ray(double ox, double oy, double oz, double dx, double dy, double dz) {
        double[] o = {ox, oy, oz}, d = {dx, dy, dz};
        int[] most = {field.sizeX(), layers, field.sizeZ()};
        double in = 0, out = Double.MAX_VALUE;
        int axis = 1;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-9) {
                if (o[i] < 0 || o[i] >= most[i])
                    return BACK;
                continue;
            }
            double t0 = -o[i] / d[i], t1 = (most[i] - o[i]) / d[i];
            if (Math.min(t0, t1) > in) {
                in = Math.min(t0, t1);
                axis = i;
            }
            out = Math.min(out, Math.max(t0, t1));
        }
        if (in >= out)
            return BACK;
        int[] at = new int[3], step = new int[3];
        double[] next = new double[3], each = new double[3];
        for (int i = 0; i < 3; i++) {
            at[i] = Math.max(0, Math.min(most[i] - 1, (int) Math.floor(o[i] + d[i] * (in + 1e-7))));
            step[i] = d[i] > 0 ? 1 : -1;
            each[i] = Math.abs(d[i]) < 1e-9 ? Double.MAX_VALUE : Math.abs(1 / d[i]);
            next[i] = Math.abs(d[i]) < 1e-9 ? Double.MAX_VALUE : (at[i] + (d[i] > 0 ? 1 : 0) - o[i]) / d[i];
        }
        double t = in;
        while (true) {
            int what = cells[field.index(at[0], at[1], at[2])];
            if (what != 0) {
                int hit = hit(blocks.get(what - 1).half(), sides[what - 1], o, d, at, step, t, axis, Math.min(next[0], Math.min(next[1], next[2])));
                if (hit != 0)
                    return hit;
            }
            axis = next[0] < next[1] ? next[0] < next[2] ? 0 : 2 : next[1] < next[2] ? 1 : 2;
            t = next[axis];
            at[axis] += step[axis];
            if (at[axis] < 0 || at[axis] >= most[axis])
                return BACK;
            next[axis] += each[axis];
        }
    }

    /** The colour it meets there; 0 when it goes through: beside a half one, or where the picture is clear. */
    private static int hit(Half half, int @Nullable [] side, double[] o, double[] d, int[] at, int[] step, double t, int axis, double leaves) {
        if (half != Half.WHOLE) {
            double low = half == Half.UPPER ? 0.5 : 0, y = o[1] + d[1] * t - at[1];
            if (y < low || y > low + 0.5) {
                double edge = (at[1] + (d[1] > 0 ? low : low + 0.5) - o[1]) / d[1];
                if (!(edge > t && edge < leaves))
                    return 0;
                t = edge;
                axis = 1;
            }
        }
        double x = o[0] + d[0] * t - at[0], y = o[1] + d[1] * t - at[1], z = o[2] + d[2] * t - at[2];
        int u = pixel(axis == 0 ? z : x), v = pixel(axis == 1 ? z : 1 - y);
        int colour = side == null ? 0xFF808080 : side[v * SIDE + u];
        if (colour >>> 24 < CLEAR)
            return 0;
        double light = LIGHT[axis == 1 ? step[1] > 0 ? 0 : 1 : axis == 2 ? 2 : 4];
        return 0xFF000000 | (int) ((colour >> 16 & 255) * light) << 16 | (int) ((colour >> 8 & 255) * light) << 8 | (int) ((colour & 255) * light);
    }

    private static int pixel(double at) {
        return Math.max(0, Math.min(SIDE - 1, (int) (at * SIDE)));
    }
}
