package com.lumina.ae2_gvt.fusion;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.assembly.Assemblies;
import com.lumina.ae2_gvt.hub.HubStructure;
import com.lumina.ae2_gvt.material.Materials;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Command;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.port.World;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Instance;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Shape;
import com.lumina.lmb.core.Transform;
import com.lumina.lmb.world.Multiblocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The fusion generator as a structure: four curved towers round a star, {@link TowerShape}, 61 by 59 by 61.
 * <ul>
 *   <li>frame: antigravity machine casing, with its stairs and slabs; the towers' sides and the foot plate: gravity machine casing; the floor: paradox machine casing</li>
 *   <li>lights: antigravity window, lit once it is complete</li>
 *   <li>the four arms of the cross under the controller and the floor round it may be hub ports, energy ports, pattern or stock assemblies instead; at least one port or
 *   assembly, to reach the ME network by</li>
 *   <li>the controller stands in the middle and may look anywhere</li>
 * </ul>
 */
final class Tower {
    /** That of the chamber this shape replaced: saves carry on. */
    static final String ID = GravityTech.ID + ":fusion_chamber";
    static final String CONTROLLER = GravityTech.ID + ":fusion_controller", ENERGY_PORT = GravityTech.ID + ":energy_port";
    private static final String FRAME = GravityTech.ID + ":antigravity_machine_casing", SIDE = GravityTech.ID + ":gravity_machine_casing", BASE = GravityTech.ID + ":paradox_machine_casing",
            LIGHT = GravityTech.ID + ":antigravity_window";
    private static final List<String> TO_NETWORK = List.of(HubStructure.PORT, Assemblies.PATTERN, Assemblies.STOCK);
    private static final Face[] STAIRS = {Face.WEST, Face.EAST, Face.NORTH, Face.SOUTH};

    private Tower() {
    }

    private interface Cell {
        void at(int x, int y, int z, int role);
    }

    private static void cells(Cell each) {
        int r = TowerShape.R;
        for (int y = 0; y < TowerShape.H; y++)
            for (int z = -r; z <= r; z++)
                for (int x = -r; x <= r; x++)
                    if (TowerShape.role(x, y, z) != 0)
                        each.at(x, y, z, TowerShape.role(x, y, z));
    }

    static void register() {
        @SuppressWarnings("unchecked")
        Role<Block>[] roles = new Role[TowerShape.ROLES];
        for (int i = 1; i < roles.length; i++) {
            Block wanted = block(i);
            roles[i] = i == TowerShape.PART ? Role.of("part", b -> isOne(b, FRAME) || isOne(b, ENERGY_PORT) || TO_NETWORK.stream().anyMatch(id -> isOne(b, id)) ? Match.of(b.id()) : null)
                    : Role.of(i == TowerShape.LIGHT ? "light" : "cell" + i, b -> isOne(b, wanted.id()) && b.half() == wanted.half() && (wanted.front() == null || b.front() == wanted.front())
                    ? Match.of(b.id()) : null);
        }
        int r = TowerShape.R;
        RoleField.Builder<Block> field = RoleField.builder(TowerShape.W, TowerShape.H, TowerShape.W);
        cells((x, y, z, role) -> field.set(x + r, y, z + r, roles[role]));
        field.anchor(r, TowerShape.CTRL_Y, r);
        Multiblocks.register(Definition.builder(ID, Shape.fixed(field.build()))
                // the same from every side
                .transforms(List.of(Transform.IDENTITY)).hatchKinds(HubStructure.PORT, ENERGY_PORT, Assemblies.PATTERN, Assemblies.STOCK)
                .limit(TO_NETWORK, 1, Integer.MAX_VALUE).build(), Map.of("part", FRAME, "light", Materials.full(Materials.LIT_WINDOW)));
        Assemblies.serve(ID, Reaction.ALL);
    }

    private static boolean isOne(Block block, String id) {
        return block.id().equals(Multiblocks.game().named(id));
    }

    private static Block block(int role) {
        return switch (role) {
            case TowerShape.FRAME, TowerShape.PART -> new Block(FRAME, null, Half.WHOLE);
            case TowerShape.SIDE -> new Block(SIDE, null, Half.WHOLE);
            case TowerShape.BASE -> new Block(BASE, null, Half.WHOLE);
            case TowerShape.LIGHT -> new Block(LIGHT, null, Half.WHOLE);
            case TowerShape.CTRL -> new Block(CONTROLLER, null, Half.WHOLE);
            case TowerShape.SLAB_BOTTOM -> new Block(FRAME + "_slab", null, Half.LOWER);
            case TowerShape.SLAB_TOP -> new Block(FRAME + "_slab", null, Half.UPPER);
            default -> new Block(FRAME + "_stairs", STAIRS[role - TowerShape.STAIRS & 3], role - TowerShape.STAIRS >= 4 ? Half.UPPER : Half.LOWER);
        };
    }

    private static @Nullable Instance<Block> formed(World world, Pos controller) {
        Instance<Block> tower = Multiblocks.at(world, controller);
        return tower != null && tower.isFormed() ? tower : null;
    }

    static boolean isFormed(World world, Pos controller) {
        return formed(world, controller) != null;
    }

    /** Where the blocks of these kinds are in the complete tower of that controller. */
    static List<Pos> members(World world, Pos controller, String... kinds) {
        List<Pos> out = new ArrayList<>();
        Instance<Block> tower = formed(world, controller);
        for (String kind : tower == null ? new String[0] : kinds)
            for (long at : tower.members(kind))
                out.add(new Pos(at));
        return out;
    }

    /** The controller of the complete tower that has the block there as a part. */
    static @Nullable FusionController controllerOf(World world, Pos part) {
        for (Instance<Block> tower : Multiblocks.owners(world, part))
            if (tower.isFormed() && tower.definition().id().equals(ID) && world.machine(new Pos(tower.anchor())) instanceof FusionController controller)
                return controller;
        return null;
    }

    // ── for operators ──

    private static final int REACH = 64;
    private static final String SAYS = "message.ae2_gvt.fusion.";

    /** {@code /gvt fusion build}: the middle of its foot plate is where the player stands, and there is a hub port at the edge of the cross, between two towers. */
    static final Command BUILD = (world, at) -> {
        Structures game = Multiblocks.game();
        int lowest = game.lowest(world), highest = game.highest(world) - TowerShape.H;
        if (at.y() < lowest || at.y() > highest)
            return Text.of("message.ae2_gvt.hexagram_hub.too_high", at.y(), lowest, highest);
        cells((x, y, z, role) -> {
            if (role != TowerShape.CTRL)
                game.place(world, at.offset(x, y, z), block(role));
        });
        game.place(world, at.offset(0, TowerShape.CTRL_Y - 1, 1), new Block(HubStructure.PORT, null, Half.WHOLE));
        // last, so that it is complete when it is looked at
        game.place(world, at.offset(0, TowerShape.CTRL_Y, 0), new Block(CONTROLLER, Face.SOUTH, Half.WHOLE));
        return Text.of(SAYS + "built");
    };

    private static @Nullable FusionController nearest(World world, Pos at) {
        Pos best = null;
        for (Instance<Block> tower : Multiblocks.all(world)) {
            Pos pos = new Pos(tower.anchor());
            if (tower.definition().id().equals(ID) && pos.distSqr(at) <= REACH * REACH && (best == null || pos.distSqr(at) < best.distSqr(at)))
                best = pos;
        }
        return best != null && world.machine(best) instanceof FusionController controller ? controller : null;
    }

    /** {@code /gvt fusion free}: all the energy it may burn, for nothing, until the server ends. No test world has a source of that much. */
    static final Command FREE = (world, at) -> {
        FusionController controller = nearest(world, at);
        return controller == null ? Text.of(SAYS + "no_controller", REACH) : Text.of(SAYS + (controller.toggleFree() ? "free_on" : "free_off"));
    };

    /** {@code /gvt fusion info} */
    static final Command INFO = (world, at) -> {
        FusionController controller = nearest(world, at);
        return controller == null ? Text.of(SAYS + "no_controller", REACH) : controller.describe();
    };
}
