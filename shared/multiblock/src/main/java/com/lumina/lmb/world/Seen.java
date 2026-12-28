package com.lumina.lmb.world;

import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.look.Looks;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Placement;
import com.lumina.lmb.core.Role;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The formed structures of the world a player is in. The server tells only where each stands; its blocks follow from the same definition here. Chunks
 * are drawn on other threads: they read an index that is made anew for every change.
 */
public final class Seen implements Looks {
    private final Map<String, Definition<Block>> definitions;
    /** By definition and role: what a stand-in is drawn as. */
    private final Map<String, Map<String, String>> standsFor;
    private final Map<Pos, Placement<Block>> structures = new LinkedHashMap<>();
    private volatile Map<Long, List<Placement<Block>>> byChunk = Map.of();

    Seen(Map<String, Definition<Block>> definitions, Map<String, Map<String, String>> standsFor) {
        this.definitions = definitions;
        this.standsFor = standsFor;
    }

    static Data told(Placement<Block> structure) {
        return new Data().putString("definition", structure.definition().id()).putInt("transform", structure.transform().id()).putIntArray("params", structure.params());
    }

    @Override
    public int @Nullable [] changed(Pos structure, @Nullable Data shown) {
        Placement<Block> old = structures.remove(structure);
        Definition<Block> definition = shown == null ? null : definitions.get(shown.getString("definition"));
        Placement<Block> now = definition == null ? null : Placement.of(definition, shown.getInt("transform"), structure.packed(), shown.getIntArray("params"));
        if (now != null)
            structures.put(structure, now);
        index();
        if (old == null || now == null)
            return old != null ? old.bounds() : now != null ? now.bounds() : null;
        int[] all = old.bounds(), more = now.bounds();
        for (int i = 0; i < 6; i++)
            all[i] = i < 3 ? Math.min(all[i], more[i]) : Math.max(all[i], more[i]);
        return all;
    }

    @Override
    public void cleared() {
        structures.clear();
        index();
    }

    @Override
    public @Nullable String at(Pos pos, String id) {
        Map<Long, List<Placement<Block>>> index = byChunk;
        if (index.isEmpty())
            return null;
        for (Placement<Block> structure : index.getOrDefault(chunk(pos.x() >> 4, pos.z() >> 4), List.of())) {
            Role<Block> role = structure.roleAt(pos.packed());
            // a wrong block looks as it is
            if (role != null && role.matcher().test(new Block(id, null, Half.WHOLE)) != null)
                return standsFor.getOrDefault(structure.definition().id(), Map.of()).getOrDefault(role.name(), id);
        }
        return null;
    }

    private void index() {
        Map<Long, List<Placement<Block>>> index = new HashMap<>();
        for (Placement<Block> structure : structures.values()) {
            int[] b = structure.bounds();
            for (int x = b[0] >> 4; x <= b[3] >> 4; x++)
                for (int z = b[2] >> 4; z <= b[5] >> 4; z++)
                    index.computeIfAbsent(chunk(x, z), k -> new ArrayList<>()).add(structure);
        }
        byChunk = index;
    }

    private static long chunk(int x, int z) {
        return (long) x << 32 | z & 0xffffffffL;
    }
}
