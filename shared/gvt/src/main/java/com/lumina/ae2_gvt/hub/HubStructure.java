package com.lumina.ae2_gvt.hub;

import com.lumina.ae2_gvt.GravityTech;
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
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The hub as a structure, {@link HubShape}: 235 x 121 x 235, about 16,500 blocks.
 * <ul>
 *   <li>the controller is the tip of the lower anchor; its screen looks out and the structure turns with it;</li>
 *   <li>slabs count only in their own half: a lower one where an upper one belongs, or a double one, is wrong;</li>
 *   <li>cables come in through hub ports, which may stand in for any pillar of the lower anchor, at least one.</li>
 * </ul>
 */
public final class HubStructure {
    /** That of the hexagram this shape replaced: saves carry on. */
    private static final String ID = GravityTech.ID + ":hexagram_hub";
    /** Lets cables into other structures too. */
    public static final String PORT = GravityTech.ID + ":hub_port";
    static final String CONTROLLER = GravityTech.ID + ":twin_star_hub", PILLAR = GravityTech.ID + ":hub_pillar";
    private static final String PORT_PLACE = "rim";
    /** Pillars up to this height may be ports instead. */
    private static final int PORT_TOP = HubShape.CY - 32;
    private static final String SAYS = "message.ae2_gvt.hexagram_hub.";

    private HubStructure() {
    }

    public static void register() {
        Map<Block, Role<Block>> roles = new HashMap<>();
        Role<Block> portPlace = Role.of(PORT_PLACE, b -> isOne(b, PILLAR) || isOne(b, PORT) ? Match.of(b.id()) : null);
        int r = HubShape.R;
        RoleField.Builder<Block> field = RoleField.builder(HubShape.W, HubShape.H, HubShape.W);
        cells((x, y, z, cell) -> field.set(x + r, y, z + r, isPortPlace(cell, y) ? portPlace : roles.computeIfAbsent(block(cell), HubStructure::role)));
        field.anchor(r, 0, r);
        // the unturned controller looks south
        Multiblocks.register(Definition.builder(ID, Shape.fixed(field.build())).facing(new int[]{0, 0, 1}, HubStructure::frontOf)
                .hatchKinds(PORT).limit(PORT, 1, Integer.MAX_VALUE).build(), Map.of(PORT_PLACE, PILLAR));
    }

    /** The hub whose controller is at {@code pos} is formed. */
    static boolean isFormed(World world, Pos pos) {
        Instance<Block> hub = Multiblocks.at(world, pos);
        return hub != null && hub.isFormed();
    }

    /** Where the ports of the hub are whose controller is at {@code pos}. */
    static List<Pos> ports(World world, Pos pos) {
        Instance<Block> hub = Multiblocks.at(world, pos);
        List<Pos> out = new ArrayList<>();
        for (long port : hub == null ? Set.<Long>of() : hub.members(PORT))
            out.add(new Pos(port));
        return out;
    }

    // ── its cells ──

    private interface Cell {
        void at(int x, int y, int z, int cell);
    }

    private static void cells(Cell each) {
        int r = HubShape.R;
        for (int y = 0; y < HubShape.H; y++)
            for (int z = -r; z <= r; z++)
                for (int x = -r; x <= r; x++)
                    if (HubShape.cell(x, y, z) != 0)
                        each.at(x, y, z, HubShape.cell(x, y, z));
    }

    /** What belongs in a cell, by the newest version's names. */
    private static Block block(int cell) {
        int role = cell & HubShape.ROLE_MASK;
        String id = role == HubShape.CTRL ? CONTROLLER : HubShape.BLOCK_IDS[role];
        return new Block(id, null, !id.endsWith("_slab") ? Half.WHOLE : (cell & HubShape.TOP) != 0 ? Half.UPPER : Half.LOWER);
    }

    private static Role<Block> role(Block wanted) {
        String name = wanted.half() == Half.WHOLE ? wanted.id() : wanted.id() + (wanted.half() == Half.UPPER ? "#top" : "#bottom");
        return Role.of(name, b -> b.half() == wanted.half() && isOne(b, wanted.id()) ? Match.of(b.id()) : null);
    }

    private static boolean isOne(Block block, String id) {
        return block.id().equals(Multiblocks.game().named(id));
    }

    private static boolean isPortPlace(int cell, int y) {
        return y <= PORT_TOP && PILLAR.equals(HubShape.BLOCK_IDS[cell & HubShape.ROLE_MASK]);
    }

    private static int @Nullable [] frontOf(Block controller) {
        Face front = controller.front();
        return front == null ? null : new int[]{front.dx, front.dy, front.dz};
    }

    // ── for operators ──

    /**
     * {@code /gvt hub build}: the whole hub with its controller, which looks south, where the player stands, and one port right above it, where a
     * cable reaches it from any side. The controller goes in last, so that the structure is complete when it is looked at.
     */
    static final Command BUILD = (world, at) -> {
        Structures game = Multiblocks.game();
        int lowest = game.lowest(world), highest = game.highest(world) - HubShape.H;
        if (at.y() < lowest || at.y() > highest)
            return Text.of(SAYS + "too_high", at.y(), lowest, highest);
        int[] placed = {1};
        cells((x, y, z, cell) -> {
            if (cell != HubShape.CTRL && game.place(world, at.offset(x, y, z), named(game, block(cell))))
                placed[0]++;
        });
        game.place(world, at.relative(Face.UP, 1), new Block(PORT, null, Half.WHOLE));
        game.place(world, at, new Block(CONTROLLER, Face.SOUTH, Half.WHOLE));
        return Text.of(SAYS + "built", placed[0], at.toShortString());
    };

    private static Block named(Structures game, Block block) {
        return new Block(game.named(block.id()), block.front(), block.half());
    }

    /** {@code /gvt hub clear}: takes down the nearest one. Only what is still the structure's own goes. */
    static final Command CLEAR = (world, at) -> {
        Structures game = Multiblocks.game();
        Pos nearest = null;
        for (Instance<Block> hub : Multiblocks.all(world)) {
            Pos pos = new Pos(hub.anchor());
            if (hub.definition().id().equals(ID) && game.at(world, pos) != null && (nearest == null || pos.distSqr(at) < nearest.distSqr(at)))
                nearest = pos;
        }
        if (nearest == null)
            return Text.of(SAYS + "none");
        Pos controller = nearest;
        Face front = game.at(world, controller).front();
        // the controller first, so that the structure ends instead of missing every block
        game.place(world, controller, Block.AIR);
        int[] removed = {1};
        cells((x, y, z, cell) -> {
            Pos pos = front == Face.WEST ? controller.offset(-z, y, x) : front == Face.NORTH ? controller.offset(-x, y, -z)
                    : front == Face.EAST ? controller.offset(z, y, -x) : controller.offset(x, y, z);
            Block here = cell == HubShape.CTRL ? null : game.at(world, pos);
            Block wanted = block(cell);
            if (here != null && (isOne(here, wanted.id()) && here.half() == wanted.half() || isPortPlace(cell, y) && isOne(here, PORT))) {
                game.place(world, pos, Block.AIR);
                removed[0]++;
            }
        });
        return Text.of(SAYS + "cleared", removed[0], controller.toShortString());
    };
}
