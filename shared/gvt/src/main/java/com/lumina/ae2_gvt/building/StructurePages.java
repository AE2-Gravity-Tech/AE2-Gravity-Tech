package com.lumina.ae2_gvt.building;

import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.recipe.RecipePage;
import com.lumina.bridge.recipe.RecipePage.Line;
import com.lumina.bridge.recipe.RecipePage.Role;
import com.lumina.bridge.recipe.RecipePage.Shown;
import com.lumina.bridge.recipe.RecipePage.Slot;
import com.lumina.lmb.core.CountLimit;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.world.Multiblocks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every large structure in the recipe viewers: a view of it to turn, and what it takes, only the usual block of a cell and what the structure must have (one port). The
 * controller is both what it makes and what it uses, so looking one up either way finds it, as does any block that may be part of it.
 */
public final class StructurePages {
    private static final int SLOT = 18, COLUMNS = 9, ROWS = 2, WIDTH = COLUMNS * SLOT, VIEW_TOP = 20, VIEW_HIGH = 90, GRID = VIEW_TOP + VIEW_HIGH + 2;
    private static final String SAYS = "gui.ae2_gvt.structures.";

    public static final RecipePage PAGE = new RecipePage("structures", Text.of(SAYS + "title"), "minecraft:iron_block", List.of(), WIDTH, GRID + ROWS * SLOT, () -> {
        List<Shown> out = new ArrayList<>();
        for (Definition<Block> def : Multiblocks.definitions())
            out.add(shown(def));
        return out;
    });

    private StructurePages() {
    }

    private static Shown shown(Definition<Block> def) {
        RoleField<Block> field = def.field(def.paramCombos().get(0));
        Map<com.lumina.lmb.core.Role<Block>, Integer> counts = new LinkedHashMap<>();
        for (int i = 0; i < field.volume(); i++)
            if (field.role(i) != null)
                counts.merge(field.role(i), 1, Integer::sum);
        Key controller = item(StructureView.controller(def));
        List<Slot> slots = new ArrayList<>();
        slots.add(new Slot(Role.OUT, 0, 0, List.of(new Stack(controller, 1)), List.of()));
        int n = 0;
        for (Map.Entry<Key, Integer> each : materials(def, new LinkedHashMap<>(counts)).entrySet()) {
            if (n < COLUMNS * ROWS)
                slots.add(new Slot(Role.IN, n % COLUMNS * SLOT, GRID + n / COLUMNS * SLOT, List.of(new Stack(each.getKey(), each.getValue())), List.of()));
            n++;
        }
        Set<Key> parts = new LinkedHashSet<>();
        parts.add(controller);
        for (com.lumina.lmb.core.Role<Block> role : counts.keySet())
            for (Block block : Choices.of(role))
                if (item(block) != null)
                    parts.add(item(block));
        return new Shown(def.id(), slots, List.of(new Line(Text.of("multiblock." + def.id().replace(':', '.')), 24, 6, WIDTH - 24)), -1, 0, 0, 0, 0,
                parts.stream().map(key -> new Stack(key, 1)).toList(), new StructureView(def, 0, VIEW_TOP, WIDTH, VIEW_HIGH));
    }

    private static Key item(Block block) {
        return block == null ? null : Multiblocks.game().item(block.id());
    }

    /** Only what is needed: of a cell's blocks the usual one, and what a limit asks for apart. */
    private static Map<Key, Integer> materials(Definition<Block> def, Map<com.lumina.lmb.core.Role<Block>, Integer> counts) {
        Map<Key, Integer> required = new LinkedHashMap<>(), out = new LinkedHashMap<>();
        for (CountLimit limit : def.limits())
            if (limit.min() > 0)
                for (com.lumina.lmb.core.Role<Block> role : new ArrayList<>(counts.keySet()))
                    for (Block block : Choices.of(role)) {
                        Match match = role.matcher().test(block);
                        if (match != null && match.kind().equals(limit.kind()) && item(block) != null && !required.containsKey(item(block))) {
                            required.put(item(block), limit.min());
                            counts.merge(role, -limit.min(), Integer::sum);
                        }
                    }
        counts.forEach((role, count) -> {
            Key usual = role == def.anchorRole() ? null : item(Choices.plain(def, role, false));
            if (usual != null && count > 0)
                out.merge(usual, count, Integer::sum);
        });
        required.forEach((key, count) -> out.merge(key, count, Integer::sum));
        return out;
    }
}
