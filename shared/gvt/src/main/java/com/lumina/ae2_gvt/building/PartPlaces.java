package com.lumina.ae2_gvt.building;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.HeldBlock;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.effect.Mark;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Placement;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Transform;
import com.lumina.lmb.world.Multiblocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the parts of large structures go, shown while one is in the hand.
 * <ul>
 *   <li>A controller: the cell it would go in and every one the structure reaches down below it, through the ground as well. A cell with a block in it already is red and filled. It can be
 *       put down in mid-air, as most belong some way off the ground.</li>
 *   <li>A block that may stand in for the usual one of a structure (a port for a pillar of the hub, an assembly for a casing of the large factory): the cells it may go in, in every such
 *       structure near the player, finished or not. The one a click would fill, or the block looked at if it is such a cell, is filled in more.</li>
 * </ul>
 */
public final class PartPlaces implements HeldBlock {
    /** Blue: the projection's boxes round what is in the way are orange. */
    private static final int BLUE = 0x1E78FF, RED = 0xFF1414;
    private static final int LINE = 230, FAINT = 90, TAKEN = 110, CELL = 40, AIMED = 120;
    /** How far from the player cells are shown, and through other blocks; and how far off a controller may be. */
    private static final int SHOWN = 40, HIDDEN_SHOWN = 5, CONTROLLERS = 88;
    /** Ticks between two looks for cells. */
    private static final int REFRESH = 10;

    /** An edge of a block, from its low corner along an axis. */
    private record Edge(int x, int y, int z, int axis) {
        Mark mark() {
            return new Mark(true, x, y, z, x + (axis == 0 ? 1 : 0), y + (axis == 1 ? 1 : 0), z + (axis == 2 ? 1 : 0), BLUE);
        }
    }

    /** How many layers a structure has below its controller; -1 for a block that is none. By its id. */
    private static final Map<String, Integer> BELOW = new ConcurrentHashMap<>();

    private static int layersBelow(String id) {
        return BELOW.computeIfAbsent(id, i -> {
            for (Definition<Block> def : Multiblocks.definitions())
                for (Face front : Face.values()) {
                    Block controller = new Block(i, front, Half.WHOLE);
                    if (!def.anchorMatches(controller))
                        continue;
                    for (int[] params : def.paramCombos()) {
                        RoleField<Block> field = def.field(params);
                        for (Transform turn : def.orientations(field, controller))
                            return -new Placement<>(def, field, turn, Pos.of(0, 0, 0).packed(), params).bounds()[1];
                    }
                }
            return -1;
        });
    }

    @Override
    public boolean goesInAir(String id) {
        return layersBelow(id) >= 0;
    }

    // ── on the player's computer ──

    private String held = "";
    private int wait;
    private Set<Pos> cells = Set.of();
    private List<Mark> lines = List.of();

    @Override
    public List<Mark> marks(Sight sight) {
        int below = layersBelow(sight.held());
        if (below >= 0)
            return height(sight, below);
        if (!sight.held().equals(held) || --wait <= 0) {
            held = sight.held();
            wait = REFRESH;
            cells = find(sight);
            lines = lines(cells);
        }
        if (cells.isEmpty())
            return List.of();
        List<Mark> out = new ArrayList<>();
        Pos me = sight.player();
        for (Mark line : lines) {
            out.add(line.with(0, LINE, false));
            double x = line.x0() - me.x(), y = line.y0() - me.y(), z = line.z0() - me.z();
            if (x * x + y * y + z * z < HIDDEN_SHOWN * HIDDEN_SHOWN)
                out.add(line.with(0, FAINT, true));
        }
        Pos aimed = sight.aimed() == null ? null : cells.contains(sight.goesTo()) ? sight.goesTo() : cells.contains(sight.aimed()) ? sight.aimed() : null;
        for (Pos cell : cells)
            for (Face side : Face.values())
                if (cell.equals(aimed) || !cells.contains(cell.relative(side, 1)))
                    out.add(Mark.face(cell, side, BLUE).with(cell.equals(aimed) ? AIMED : CELL, 0, false));
        return out;
    }

    private static List<Mark> height(Sight sight, int below) {
        List<Mark> out = new ArrayList<>();
        for (int i = 0; i <= below; i++) {
            Pos cell = sight.goesTo().offset(0, -i, 0);
            boolean free = sight.isFree(cell);
            out.add(Mark.block(cell, free ? BLUE : RED).with(free ? 0 : TAKEN, LINE, true));
        }
        return out;
    }

    /** Each edge once, however many of the cells it is of. */
    private static List<Mark> lines(Set<Pos> cells) {
        Set<Edge> edges = new HashSet<>();
        for (Pos p : cells)
            for (int i = 0; i < 4; i++) {
                int a = i & 1, b = i >> 1;
                edges.add(new Edge(p.x(), p.y() + a, p.z() + b, 0));
                edges.add(new Edge(p.x() + a, p.y(), p.z() + b, 1));
                edges.add(new Edge(p.x() + a, p.y() + b, p.z(), 2));
            }
        return edges.stream().map(Edge::mark).toList();
    }

    private static Set<Pos> find(Sight sight) {
        Block block = new Block(sight.held(), null, Half.WHOLE);
        List<Definition<Block>> takes = new ArrayList<>();
        for (Definition<Block> def : Multiblocks.definitions())
            if (standsIn(def, block))
                takes.add(def);
        Set<Pos> found = new HashSet<>();
        if (takes.isEmpty())
            return found;
        Pos me = sight.player();
        for (Pos controller : sight.machines()) {
            if (Math.abs(controller.x() - me.x()) > CONTROLLERS || Math.abs(controller.z() - me.z()) > CONTROLLERS)
                continue;
            Block there = sight.at(controller);
            for (Definition<Block> def : takes)
                if (there != null && def.anchorMatches(there))
                    cellsOf(def, sight, controller, there, block, found);
        }
        return found;
    }

    private static boolean standsIn(Definition<Block> def, Block block) {
        for (int[] params : def.paramCombos()) {
            RoleField<Block> field = def.field(params);
            for (int id = 1; id < field.paletteSize(); id++)
                if (standsIn(def, field.paletteRole(id), block))
                    return true;
        }
        return false;
    }

    /** Whether the role takes the block, but usually is another one. */
    private static boolean standsIn(Definition<Block> def, @Nullable Role<Block> role, Block block) {
        if (role == null || role.matcher().test(block) == null)
            return false;
        Block usual = Choices.plain(def, role, false);
        return usual != null && !usual.id().equals(block.id());
    }

    private static void cellsOf(Definition<Block> def, Sight sight, Pos controller, Block state, Block block, Set<Pos> found) {
        Map<Role<Block>, Boolean> fits = new HashMap<>();
        Pos me = sight.player();
        for (int[] params : def.paramCombos()) {
            RoleField<Block> field = def.field(params);
            for (Transform turn : def.orientations(field, state))
                new Placement<>(def, field, turn, controller.packed(), params).forEachCell((packed, role) -> {
                    if (!fits.computeIfAbsent(role, r -> standsIn(def, r, block)))
                        return;
                    Pos p = new Pos(packed);
                    double x = p.x() - me.x(), y = p.y() - me.y(), z = p.z() - me.z();
                    Block there = x * x + y * y + z * z > SHOWN * SHOWN ? null : sight.at(p);
                    if (there != null && !there.id().equals(block.id()))
                        found.add(p);
                });
        }
    }
}
