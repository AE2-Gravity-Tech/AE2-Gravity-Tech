package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.assembly.Assemblies;
import com.lumina.ae2_gvt.assembly.Assembly;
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
import com.lumina.lmb.world.Multiblocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The large gravity factory as a structure, 3 by 3 and four high.
 * <ul>
 *   <li>bottom and top layer: paradox machine casing, the controller in the middle of the bottom layer's front; any casing may be a pattern assembly instead, which
 *   is where the orders come in, or a stock assembly, for work without orders</li>
 *   <li>the two layers between: a ring of paradox windows round two black hole cores</li>
 * </ul>
 * Once it is complete only the two cores are not to be seen, and {@link LargeEffect} draws the black hole between them.
 */
final class LargeStructure {
    static final String ID = GravityTech.ID + ":large_gravity_factory";
    static final int HEIGHT = 4;
    private static final int WIDTH = 3, MIDDLE = 1, FRONT = 2;
    private static final String CASING = GravityTech.ID + ":paradox_machine_casing", WINDOW = GravityTech.ID + ":paradox_window", CORE = GravityTech.ID + ":black_hole_core";
    private static final List<String> KINDS = List.of(Assemblies.PATTERN, Assemblies.STOCK);

    private LargeStructure() {
    }

    static void register() {
        Role<Block> controller = role("controller", ID), window = role("window", WINDOW), core = role("core", CORE);
        Role<Block> casing = Role.of("casing", b -> isOne(b, CASING) || KINDS.stream().anyMatch(kind -> isOne(b, kind)) ? Match.of(b.id()) : null);
        RoleField.Builder<Block> field = RoleField.builder(WIDTH, HEIGHT, WIDTH);
        for (int y = 0; y < HEIGHT; y++)
            for (int z = 0; z < WIDTH; z++)
                for (int x = 0; x < WIDTH; x++)
                    field.set(x, y, z, y == 0 && x == MIDDLE && z == FRONT ? controller : y == 0 || y == HEIGHT - 1 ? casing : x == MIDDLE && z == MIDDLE ? core : window);
        field.anchor(MIDDLE, 0, FRONT);
        // the unturned controller looks south
        Multiblocks.register(Definition.builder(ID, Shape.fixed(field.build()))
                .facing(new int[]{0, 0, 1}, b -> b.front() == null ? null : new int[]{b.front().dx, b.front().dy, b.front().dz})
                .hatchKinds(Assemblies.PATTERN, Assemblies.STOCK).build(), Map.of("casing", CASING, "core", ""));
        Assemblies.serve(ID, FactoryRecipes.FOR_ASSEMBLIES);
    }

    private static Role<Block> role(String name, String id) {
        return Role.of(name, b -> isOne(b, id) ? Match.of(b.id()) : null);
    }

    private static boolean isOne(Block block, String id) {
        return block.id().equals(Multiblocks.game().named(id));
    }

    static boolean isFormed(World world, Pos controller) {
        Instance<Block> factory = Multiblocks.at(world, controller);
        return factory != null && factory.isFormed();
    }

    /** Those built into the factory of that controller. */
    static List<Assembly> assemblies(World world, Pos controller) {
        List<Assembly> out = new ArrayList<>();
        Instance<Block> factory = Multiblocks.at(world, controller);
        for (String kind : factory == null ? List.<String>of() : KINDS)
            for (long at : factory.members(kind))
                if (world.machine(new Pos(at)) instanceof Assembly assembly)
                    out.add(assembly);
        return out;
    }

    /** {@code /gvt factory build}: one whose controller, which looks south, is where the player stands, with a pattern assembly in the middle of its back. */
    static final Command BUILD = (world, at) -> {
        Structures game = Multiblocks.game();
        for (int y = 0; y < HEIGHT; y++)
            for (int z = -FRONT; z <= 0; z++)
                for (int x = -MIDDLE; x <= MIDDLE; x++) {
                    boolean middle = x == 0 && z == -MIDDLE;
                    String id = y == 0 && x == 0 && z == -FRONT ? Assemblies.PATTERN : y == 0 || y == HEIGHT - 1 ? CASING : middle ? CORE : WINDOW;
                    if (x != 0 || y != 0 || z != 0)
                        game.place(world, at.offset(x, y, z), new Block(id, null, Half.WHOLE));
                }
        // last, so that it is complete when it is looked at
        game.place(world, at, new Block(ID, Face.SOUTH, Half.WHOLE));
        return Text.of("message.ae2_gvt.large_gravity_factory.built", at.toShortString());
    };
}
