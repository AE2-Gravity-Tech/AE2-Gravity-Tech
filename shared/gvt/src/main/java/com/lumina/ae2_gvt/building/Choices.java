package com.lumina.ae2_gvt.building;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hub.HubShape;
import com.lumina.bridge.Face;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.world.Multiblocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** What may be put where a structure has a role. A role only says yes or no to a block, so all that our structures are made of are tried. */
final class Choices {
    private static final Map<Role<Block>, List<Block>> KNOWN = new ConcurrentHashMap<>();
    private static final @Nullable Face[] FRONTS = {null, Face.NORTH, Face.SOUTH, Face.WEST, Face.EAST, Face.UP, Face.DOWN};
    /** The plain ones first: what lets things in and out is only put where it must be. */
    private static final String[] OURS = {"gravity_machine_casing", "antigravity_machine_casing", "paradox_machine_casing", "antigravity_frame", "antigravity_window", "paradox_window", "black_hole_core",
            "white_hole_core", "antigravity_machine_casing_slab", "antigravity_machine_casing_stairs", "hub_pillar", "hub_port", "energy_port", "pattern_assembly", "stock_assembly"};

    private Choices() {
    }

    private static Set<String> ids() {
        Set<String> out = new LinkedHashSet<>();
        for (String id : OURS)
            out.add(GravityTech.ID + ":" + id);
        for (String id : HubShape.BLOCK_IDS)
            if (id != null && !id.isEmpty())
                out.add(id);
        // by the names blocks are seen with here, plain ones before ports
        List<String> named = new ArrayList<>();
        out.forEach(id -> named.add(Multiblocks.game().named(id)));
        return new LinkedHashSet<>(named);
    }

    /** All that fit, the best first; none for a role that has to stay empty. */
    static List<Block> of(Role<Block> role) {
        return KNOWN.computeIfAbsent(role, r -> {
            List<Block> out = new ArrayList<>();
            if (r.matcher().test(Block.AIR) != null)
                return out;
            for (String id : ids())
                fits(r, id, out);
            return out;
        });
    }

    /** The first way it fits: a whole block looks nowhere unless the role wants it to. */
    private static void fits(Role<Block> role, String id, List<Block> to) {
        boolean parted = id.endsWith("_slab") || id.endsWith("_stairs");
        for (Half half : parted ? new Half[]{Half.LOWER, Half.UPPER} : new Half[]{Half.WHOLE})
            for (Face front : FRONTS) {
                Block block = new Block(id, front, half);
                if (role.matcher().test(block) != null) {
                    to.add(block);
                    return;
                }
            }
    }

    /** What to put there: the first that is no way in or out, else the first. */
    static @Nullable Block plain(Definition<Block> of, Role<Block> role, boolean noPorts) {
        List<Block> all = of(role);
        for (Block each : all)
            if (!of.isHatch(role.matcher().test(each)))
                return each;
        return noPorts || all.isEmpty() ? null : all.get(0);
    }

    /** One of a kind that is still wanted; it counts as put there. */
    static @Nullable Block wanted(Role<Block> role, Map<String, Integer> wanted) {
        for (Block each : of(role)) {
            Match match = role.matcher().test(each);
            if (match != null && wanted.getOrDefault(match.kind(), 0) > 0) {
                wanted.merge(match.kind(), -1, Integer::sum);
                return each;
            }
        }
        return null;
    }
}
