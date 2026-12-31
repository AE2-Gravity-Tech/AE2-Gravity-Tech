package com.lumina.ae2_gvt.elevator;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.assembly.Assemblies;
import com.lumina.ae2_gvt.elevator.Minerals.Mineral;
import com.lumina.ae2_gvt.material.Materials;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Command;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.content.Text;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Instance;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Shape;
import com.lumina.lmb.world.Multiblocks;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The space elevator as a structure, {@link ElevatorShape}: 160 tall and 81 across, about 27,600 blocks.
 * <ul>
 *   <li>antigravity machine casing with its slab and frame, gravity machine casing, antigravity windows, which are lit once it is complete</li>
 *   <li>the casings on either side of the controller, up to two blocks higher, may be pattern or stock assemblies instead</li>
 *   <li>the controller is on the core's face at the top of a ramp and looks out; all else is the same from every side</li>
 * </ul>
 */
final class ElevatorStructure {
    static final String ID = GravityTech.ID + ":space_elevator";
    private static final String SAYS = "message.ae2_gvt.space_elevator.";

    private ElevatorStructure() {
    }

    private interface Cell {
        void at(int x, int y, int z, int role);
    }

    private static void cells(Cell each) {
        int r = ElevatorShape.R;
        for (int y = 0; y < ElevatorShape.H; y++)
            for (int z = -r; z <= r; z++)
                for (int x = -r; x <= r; x++)
                    if (ElevatorShape.role(x, y, z) != 0)
                        each.at(x, y, z, ElevatorShape.role(x, y, z));
    }

    private static Block block(int role) {
        return switch (role) {
            case ElevatorShape.SHELL -> new Block(GravityTech.ID + ":antigravity_machine_casing", null, Half.WHOLE);
            case ElevatorShape.DARK -> new Block(GravityTech.ID + ":gravity_machine_casing", null, Half.WHOLE);
            case ElevatorShape.FRAME -> new Block(GravityTech.ID + ":antigravity_frame", null, Half.WHOLE);
            case ElevatorShape.LIGHT -> new Block(GravityTech.ID + ":antigravity_window", null, Half.WHOLE);
            case ElevatorShape.SLAB -> new Block(GravityTech.ID + ":antigravity_machine_casing_slab", null, Half.LOWER);
            default -> new Block(ID, Face.SOUTH, Half.WHOLE);
        };
    }

    static void register() {
        @SuppressWarnings("unchecked")
        Role<Block>[] roles = new Role[ElevatorShape.ROLE_NAMES.length];
        for (int i = 1; i < roles.length; i++) {
            Block wanted = block(i);
            roles[i] = Role.of(ElevatorShape.ROLE_NAMES[i], b -> isOne(b, wanted.id()) && b.half() == wanted.half() ? Match.of(b.id()) : null);
        }
        String casing = block(ElevatorShape.DARK).id();
        Role<Block> part = Role.of("part", b -> isOne(b, casing) || isOne(b, Assemblies.PATTERN) || isOne(b, Assemblies.STOCK) ? Match.of(b.id()) : null);
        int r = ElevatorShape.R;
        RoleField.Builder<Block> field = RoleField.builder(ElevatorShape.W, ElevatorShape.H, ElevatorShape.W);
        cells((x, y, z, role) -> field.set(x + r, y, z + r, ElevatorShape.takesAssembly(x, y, z) ? part : roles[role]));
        field.anchor(ElevatorShape.CTRL_X + r, ElevatorShape.CTRL_Y, ElevatorShape.CTRL_Z + r);
        // the unturned controller looks south
        Multiblocks.register(Definition.builder(ID, Shape.fixed(field.build()))
                .facing(new int[]{0, 0, 1}, b -> b.front() == null ? null : new int[]{b.front().dx, b.front().dy, b.front().dz})
                .hatchKinds(Assemblies.PATTERN, Assemblies.STOCK).build(), Map.of("part", casing, ElevatorShape.ROLE_NAMES[ElevatorShape.LIGHT], Materials.full(Materials.LIT_WINDOW)));
        Assemblies.serve(ID, Mining.ALL);
    }

    private static boolean isOne(Block block, String id) {
        return block.id().equals(Multiblocks.game().named(id));
    }

    // ── for operators ──

    /** {@code /gvt elevator build}: the middle of its lowest layer is where the player stands; a pattern and a stock assembly beside the controller, which looks south. */
    static final Command BUILD = (world, at) -> {
        Structures game = Multiblocks.game();
        int highest = game.highest(world) - ElevatorShape.H;
        if (at.y() < game.lowest(world) || at.y() > highest)
            return Text.of(SAYS + "too_high", at.y(), highest);
        int[] placed = {1};
        cells((x, y, z, role) -> {
            if (role != ElevatorShape.CTRL && game.place(world, at.offset(x, y, z), block(role)))
                placed[0]++;
        });
        Pos controller = at.offset(ElevatorShape.CTRL_X, ElevatorShape.CTRL_Y, ElevatorShape.CTRL_Z);
        game.place(world, controller.offset(2, 0, 0), new Block(Assemblies.PATTERN, null, Half.WHOLE));
        game.place(world, controller.offset(-2, 0, 0), new Block(Assemblies.STOCK, null, Half.WHOLE));
        // last, so that it is complete when it is looked at
        game.place(world, controller, block(ElevatorShape.CTRL));
        return Text.of(SAYS + "built", placed[0], controller.toShortString());
    };

    /** {@code /gvt elevator clear}: takes down the nearest. Only what is still its own goes. */
    static final Command CLEAR = (world, at) -> {
        Structures game = Multiblocks.game();
        Pos nearest = null;
        for (Instance<Block> each : Multiblocks.all(world)) {
            Pos pos = new Pos(each.anchor());
            if (each.definition().id().equals(ID) && game.at(world, pos) != null && (nearest == null || pos.distSqr(at) < nearest.distSqr(at)))
                nearest = pos;
        }
        if (nearest == null)
            return Text.of(SAYS + "none");
        // but for the controller it is the same from all sides
        Pos controller = nearest, middle = controller.relative(game.at(world, controller).front(), -ElevatorShape.CTRL_Z).offset(0, -ElevatorShape.CTRL_Y, 0);
        game.place(world, controller, Block.AIR);       // first, so that the structure ends instead of missing every block
        int[] removed = {1};
        cells((x, y, z, role) -> {
            Pos pos = middle.offset(x, y, z);
            Block here = game.at(world, pos);
            if (here != null && (isOne(here, block(role).id()) || isOne(here, Assemblies.PATTERN) || isOne(here, Assemblies.STOCK))) {
                game.place(world, pos, Block.AIR);
                removed[0]++;
            }
        });
        return Text.of(SAYS + "cleared", removed[0], controller.toShortString());
    };

    /** {@code /gvt elevator ores}: each with its circuit, how much of it there is, and the probe and rock it takes; the commonest first. */
    static final Command ORES = (world, at) -> lines(Mining.ALL.minerals(), 0, Mining.ALL.minerals().size());

    private static Text lines(List<Mineral> of, int from, int to) {
        if (to - from == 0)
            return Text.plain("-");
        if (to - from > 1) {
            int middle = (from + to) / 2;
            return Text.of("%s\n%s", lines(of, from, middle), lines(of, middle, to));
        }
        Mineral m = of.get(from);
        return Text.of(SAYS + "ore", m.number(), m.block(), String.format(Locale.ROOT, "%.1f", m.blocks()), m.level(), m.rock());
    }
}
