package com.lumina.ae2_gvt.building;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Canvas;
import com.lumina.bridge.effect.Mark;
import com.lumina.bridge.effect.Pass;
import com.lumina.bridge.effect.Scene;
import com.lumina.bridge.port.World;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Instance;
import com.lumina.lmb.core.Placement;
import com.lumina.lmb.world.Multiblocks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What a structure still lacks, shown where it goes: with an empty hand and sneaking, a right click on its controller shows the whole of it for ten seconds, and
 * each more click its next layer from the bottom up. The blocks are drawn smaller, so one that is put there hides its own. What is in the way is boxed.
 */
public final class Projection implements Scene {
    static final Pass PASS = new Pass("projection", Pass.Way.BLOCKS);
    private static final String SAYS = "gui.ae2_gvt.projection.", WHAT = "projection", CELLS = "cells", KINDS = "kinds", BLOCKS = "blocks", ID = "id", FRONT = "front", HALF = "half";
    private static final int TICKS = 200, WRONG = 0xFF9A1A, MOST_WRONG = 200, OFF = 512;
    /** More are not drawn at once: the nearest are. */
    private static final int MOST = 5000, SORT_TICKS = 10;
    private static final float SIZE = 0.4f;

    // ── on the server ──

    private record Shown(Pos controller, int layer) {
    }

    /** By player: what they were shown last; -1 for all layers. */
    private static final Map<UUID, Shown> SHOWN = new HashMap<>();

    /** True when that was what the click meant. */
    public static boolean asked(Player player, World world, Pos controller) {
        if (!player.isSneaking() || player.inHand() != null)
            return false;
        Instance<Block> structure = Multiblocks.at(world, controller);
        if (structure == null || structure.isFormed())
            return false;
        Structures game = Multiblocks.game();
        Definition<Block> definition = structure.definition();
        Placement<Block> placement = structure.state() == Instance.State.PENDING ? Multiblocks.likeliest(world, structure, player.looks()) : structure.placement();
        int[] bounds = placement.bounds();
        int high = bounds[4] - bounds[1] + 1;
        Shown last = SHOWN.get(player.id());
        int layer = last == null || !last.controller.equals(controller) ? -1 : last.layer + 1 >= high ? -1 : last.layer + 1;
        SHOWN.put(player.id(), new Shown(controller, layer));
        List<int[]> cells = new ArrayList<>();
        Map<Block, Integer> kinds = new HashMap<>();
        List<Block> blocks = new ArrayList<>();
        List<Mark> wrong = new ArrayList<>();
        placement.forEachCell((packed, role) -> {
            Pos at = new Pos(packed);
            Block there = layer >= 0 && at.y() - bounds[1] != layer ? null : game.at(world, at);
            if (there == null || role.matcher().test(there) != null)
                return;
            Block block = Choices.plain(definition, role, false);
            if (block == null)
                return;
            if (!game.isOpen(world, at)) {
                if (wrong.size() < MOST_WRONG)
                    wrong.add(Mark.block(at, WRONG));
                return;
            }
            int kind = kinds.computeIfAbsent(block, b -> {
                blocks.add(b);
                return blocks.size() - 1;
            });
            cells.add(new int[]{at.x() - controller.x() + OFF << 20 | at.y() - controller.y() + OFF << 10 | at.z() - controller.z() + OFF, kind});
        });
        int[] places = new int[cells.size()], of = new int[cells.size()];
        for (int i = 0; i < places.length; i++) {
            places[i] = cells.get(i)[0];
            of[i] = cells.get(i)[1];
        }
        DataList all = new DataList();
        for (Block each : blocks)
            all.add(new Data().putString(ID, each.id()).putInt(FRONT, each.front() == null ? -1 : each.front().ordinal()).putInt(HALF, each.half().ordinal()));
        player.show(controller, new Data().put(WHAT, new Data().putIntArray(CELLS, places).putIntArray(KINDS, of).put(BLOCKS, all)));
        player.mark(WHAT, wrong, TICKS);
        player.hint(layer < 0 ? Text.of(SAYS + "all") : Text.of(SAYS + "layer", layer + 1, high));
        return true;
    }

    // ── on the player's computer ──

    private Pos from;
    private int[] places = new int[0], kinds;
    private Block[] blocks;
    private double until;
    private int[] nearest = new int[0];
    private double sorted = Double.NEGATIVE_INFINITY;

    @Override
    public void told(Pos at, Data what, double time) {
        if (!what.contains(WHAT))
            return;
        Data in = what.getData(WHAT);
        from = at;
        places = in.getIntArray(CELLS);
        kinds = in.getIntArray(KINDS);
        List<Block> all = new ArrayList<>();
        for (Data each : in.getList(BLOCKS))
            all.add(new Block(each.getString(ID), each.getInt(FRONT) < 0 ? null : Face.values()[each.getInt(FRONT)], Half.values()[each.getInt(HALF)]));
        blocks = all.toArray(new Block[0]);
        until = time + TICKS;
        sorted = Double.NEGATIVE_INFINITY;
    }

    private static int x(int place) {
        return (place >> 20 & 1023) - OFF;
    }

    private static int y(int place) {
        return (place >> 10 & 1023) - OFF;
    }

    private static int z(int place) {
        return (place & 1023) - OFF;
    }

    private void sort(View view) {
        if (Math.abs(view.time() - sorted) < SORT_TICKS)
            return;
        sorted = view.time();
        if (places.length <= MOST) {
            nearest = new int[places.length];
            for (int i = 0; i < nearest.length; i++)
                nearest[i] = i;
            return;
        }
        double ex = view.x() - from.x(), ey = view.y() - from.y(), ez = view.z() - from.z();
        long[] far = new long[places.length];
        for (int i = 0; i < far.length; i++) {
            double dx = x(places[i]) - ex, dy = y(places[i]) - ey, dz = z(places[i]) - ez;
            far[i] = (long) Math.min(1 << 30, dx * dx + dy * dy + dz * dz) << 32 | i;
        }
        java.util.Arrays.sort(far);
        nearest = new int[MOST];
        for (int i = 0; i < MOST; i++)
            nearest[i] = (int) far[i];
    }

    @Override
    public void draw(View view, Canvas to) {
        if (places.length == 0)
            return;
        if (view.time() > until || view.time() < until - 2 * TICKS) {
            places = new int[0];
            return;
        }
        sort(view);
        float[][] pictures = new float[blocks.length][];
        for (int i = 0; i < pictures.length; i++)
            pictures[i] = view.picture().apply(blocks[i]);
        float bx = (float) (from.x() + 0.5 - view.x()), by = (float) (from.y() + 0.5 - view.y()), bz = (float) (from.z() + 0.5 - view.z());
        to.draw(PASS, bx, by, bz, OFF, brush -> {
            for (int i : nearest) {
                Block block = blocks[kinds[i]];
                float[] uv = pictures[kinds[i]];
                if (uv != null)
                    cube(brush, bx + x(places[i]), by + y(places[i]), bz + z(places[i]), block.half() == Half.UPPER ? 0 : -SIZE, block.half() == Half.LOWER ? 0 : SIZE, uv);
            }
        });
    }

    /** Six faces round a middle; a half one from {@code low} to {@code high}. */
    private static void cube(Brush to, float x, float y, float z, float low, float high, float[] uv) {
        float s = SIZE, y0 = y + low, y1 = y + high, u0 = uv[0], v0 = uv[1], u1 = uv[2], v1 = uv[3];
        face(to, x - s, y1, z - s, x - s, y1, z + s, x + s, y1, z + s, x + s, y1, z - s, u0, v0, u1, v1, 0, 1, 0);
        face(to, x - s, y0, z - s, x + s, y0, z - s, x + s, y0, z + s, x - s, y0, z + s, u0, v0, u1, v1, 0, -1, 0);
        face(to, x - s, y1, z + s, x - s, y0, z + s, x + s, y0, z + s, x + s, y1, z + s, u0, v0, u1, v1, 0, 0, 1);
        face(to, x + s, y1, z - s, x + s, y0, z - s, x - s, y0, z - s, x - s, y1, z - s, u0, v0, u1, v1, 0, 0, -1);
        face(to, x + s, y1, z + s, x + s, y0, z + s, x + s, y0, z - s, x + s, y1, z - s, u0, v0, u1, v1, 1, 0, 0);
        face(to, x - s, y1, z - s, x - s, y0, z - s, x - s, y0, z + s, x - s, y1, z + s, u0, v0, u1, v1, -1, 0, 0);
    }

    private static void face(Brush to, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float u0, float v0, float u1, float v1,
                             float nx, float ny, float nz) {
        to.corner(ax, ay, az, 0xFFFFFF, 255, u0, v0, 0, 0, nx, ny, nz);
        to.corner(bx, by, bz, 0xFFFFFF, 255, u0, v1, 0, 0, nx, ny, nz);
        to.corner(cx, cy, cz, 0xFFFFFF, 255, u1, v1, 0, 0, nx, ny, nz);
        to.corner(dx, dy, dz, 0xFFFFFF, 255, u1, v0, 0, 0, nx, ny, nz);
    }
}
