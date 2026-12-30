package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.factory.Amounts;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;

import java.util.List;
import java.util.Map;

/** The pattern assembly's screen, on the server: its patterns, which of them the machine cannot make, and what it holds for its orders. */
final class PatternAssemblyPanel implements Panel {
    static final String PATTERNS = "patterns", STATE = "state", UNKNOWN = "unknown", MATERIALS = "materials", RETURNING = "returning", RETURN = "return";
    /** Things of a list that are sent. */
    private static final int MOST = 256;

    static final ScreenSpec SCREEN = new ScreenSpec("pattern_assembly", "ae2_gvt:textures/gui/pattern_assembly.png", 512, 271, 188,
            List.of(new ScreenSpec.Slots(PATTERNS, 8, 30, 9, 4)), 8, 107, machine -> new PatternAssemblyPanel((PatternAssembly) machine), PatternAssemblyView::new);

    private final PatternAssembly assembly;

    private PatternAssemblyPanel(PatternAssembly assembly) {
        this.assembly = assembly;
    }

    /** Of any assembly: the end of a lang key. */
    static String state(Assembly assembly) {
        return !assembly.isAttached() ? "detached" : assembly.network() == null ? "offline" : "ready";
    }

    @Override
    public ItemSlots slots(String name) {
        return assembly.patterns;
    }

    @Override
    public void show(Data out) {
        out.putString(STATE, state(assembly)).putLong(UNKNOWN, assembly.unknown()).put(MATERIALS, list(assembly.held(true))).put(RETURNING, list(assembly.held(false)));
    }

    private static DataList list(List<Map.Entry<Key, Long>> held) {
        DataList out = new DataList();
        for (Map.Entry<Key, Long> each : held.subList(0, Math.min(MOST, held.size())))
            out.add(Amounts.write(each.getKey(), each.getValue()));
        return out;
    }

    @Override
    public void act(Player player, String what, int value) {
        if (what.equals(RETURN))
            assembly.returnMaterials();
    }

    @Override
    public int quickMove(Key key, int count) {
        return assembly.patterns.insert(key, count, false);
    }
}
