package com.lumina.ae2_gvt.graviton;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.assembly.Assemblies;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Command;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.content.Text;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Shape;
import com.lumina.lmb.world.Multiblocks;

import java.util.HashMap;
import java.util.Map;

/**
 * The graviton collider as a structure, a ring 15 across and three high.
 * <ul>
 *   <li>bottom: gravity machine casing; top: antigravity machine casing</li>
 *   <li>between: a tube of paradox machine casing and windows with two black and two white hole cores in it, the controller in the middle of its front</li>
 *   <li>any casing beside, above or below the controller may be a pattern or a stock assembly instead</li>
 * </ul>
 */
final class Ring {
    static final String ID = GravityTech.ID + ":graviton_collider";
    /** Across, and the middle of that. */
    static final int WIDE = 15, MIDDLE = WIDE / 2, FRONT = WIDE - 1, HIGH = 3, TUBE_Y = 1;
    /** How far from the controller an assembly may be. */
    private static final int NEAR = 3, NEAR_DEEP = 2;
    private static final String BOTTOM = GravityTech.ID + ":gravity_machine_casing", TOP = GravityTech.ID + ":antigravity_machine_casing", CASING = GravityTech.ID + ":paradox_machine_casing",
            WINDOW = GravityTech.ID + ":paradox_window", BLACK = GravityTech.ID + ":black_hole_core", WHITE = GravityTech.ID + ":white_hole_core";

    private static final String[] RING = {
            "...............",
            "......CCC......",
            "....CC...CC....",
            "...C.......C...",
            "..C.........C..",
            "..C.........C..",
            ".C...........C.",
            ".C...........C.",
            ".C...........C.",
            "..C.........C..",
            "..C.........C..",
            "...C.......C...",
            "....CC...CC....",
            "......CCC......",
            "...............",
    };
    /** P casing, G window, B and W the cores, X the controller. */
    private static final String[] TUBE = {
            "......PGP......",
            "....GG...GG....",
            "...P..PGP..P...",
            "..PWPG...GPBP..",
            ".G.P.......P.G.",
            ".G.G.......G.G.",
            "P.P.........P.P",
            "G.G.........G.G",
            "P.P.........P.P",
            ".G.G.......G.G.",
            ".G.P.......P.G.",
            "..PBPG...GPWP..",
            "...P..PGP..P...",
            "....GG...GG....",
            "......PXP......",
    };

    private Ring() {
    }

    /** What belongs there; empty for nothing. */
    private static String block(int x, int y, int z) {
        return switch ((y == TUBE_Y ? TUBE : RING)[z].charAt(x)) {
            case 'C' -> y == 0 ? BOTTOM : TOP;
            case 'P' -> CASING;
            case 'G' -> WINDOW;
            case 'B' -> BLACK;
            case 'W' -> WHITE;
            case 'X' -> ID;
            default -> "";
        };
    }

    private static boolean mayBeAssembly(String block, int x, int z) {
        return (block.equals(BOTTOM) || block.equals(TOP) || block.equals(CASING)) && Math.abs(x - MIDDLE) <= NEAR && z >= FRONT - NEAR_DEEP;
    }

    private interface Cell {
        void at(int x, int y, int z, String block);
    }

    private static void cells(Cell each) {
        for (int y = 0; y < HIGH; y++)
            for (int z = 0; z < WIDE; z++)
                for (int x = 0; x < WIDE; x++)
                    if (!block(x, y, z).isEmpty())
                        each.at(x, y, z, block(x, y, z));
    }

    static void register() {
        Map<String, Role<Block>> roles = new HashMap<>();
        Map<String, String> standsFor = new HashMap<>();
        RoleField.Builder<Block> field = RoleField.builder(WIDE, HIGH, WIDE);
        cells((x, y, z, block) -> {
            boolean part = mayBeAssembly(block, x, z);
            String name = part ? block + "#part" : block;
            if (part)
                standsFor.put(name, block);
            field.set(x, y, z, roles.computeIfAbsent(name, n -> Role.of(n, b -> isOne(b, block) || part && (isOne(b, Assemblies.PATTERN) || isOne(b, Assemblies.STOCK)) ? Match.of(b.id()) : null)));
        });
        field.anchor(MIDDLE, TUBE_Y, FRONT);
        // the unturned controller looks south
        Multiblocks.register(Definition.builder(ID, Shape.fixed(field.build()))
                .facing(new int[]{0, 0, 1}, b -> b.front() == null ? null : new int[]{b.front().dx, b.front().dy, b.front().dz})
                .hatchKinds(Assemblies.PATTERN, Assemblies.STOCK).build(), standsFor);
        Assemblies.serve(ID, Collider.RECIPES);
    }

    private static boolean isOne(Block block, String id) {
        return block.id().equals(Multiblocks.game().named(id));
    }

    /** {@code /gvt collider build}: round the player; the controller looks south, right above it are a pattern assembly, to its right, and a stock assembly. */
    static final Command BUILD = (world, at) -> {
        Structures game = Multiblocks.game();
        Pos corner = at.offset(-MIDDLE, 0, -MIDDLE);
        cells((x, y, z, block) -> {
            if (!block.equals(ID))
                game.place(world, corner.offset(x, y, z), new Block(block, null, Half.WHOLE));
        });
        // the top ring is one block in from the tube
        game.place(world, corner.offset(MIDDLE + 1, HIGH - 1, FRONT - 1), new Block(Assemblies.PATTERN, null, Half.WHOLE));
        game.place(world, corner.offset(MIDDLE - 1, HIGH - 1, FRONT - 1), new Block(Assemblies.STOCK, null, Half.WHOLE));
        // last, so that it is complete when it is looked at
        Pos controller = corner.offset(MIDDLE, TUBE_Y, FRONT);
        game.place(world, controller, new Block(ID, Face.SOUTH, Half.WHOLE));
        return Text.of("message.ae2_gvt.graviton_collider.built", controller.toShortString());
    };
}
