package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.assembly.PatternAssembly;
import com.lumina.ae2_gvt.assembly.StockAssembly;
import com.lumina.ae2_gvt.factory.Factory;
import com.lumina.ae2_gvt.factory.LargeFactory;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;

import java.util.Collections;

/** For pictures: the factories of the world the checks made, at work. */
final class ShownFactories {
    static final Pos LARGE = Pos.of(40, 101, 52), BACK = Pos.of(40, 101, 50), TOP = Pos.of(40, 104, 51), SMALL = Pos.of(26, 101, 40);
    private static final String ID = "ae2_gvt:";

    private ShownFactories() {
    }

    /** Runs that cost no gravitons go on for minutes; the large factory's recipe is one a tick then. */
    static void start(World world, OrderCheck.Stage stage) {
        LargeFactory large = (LargeFactory) world.machine(LARGE);
        LargeFactory.SCREEN.panel().apply(large).act(null, "steps", 0);
        PatternAssembly back = (PatternAssembly) world.machine(BACK);
        String[][] made = {{"gravity_dust", "gravity_crystal"}, {"antigravity_dust", "antigravity_crystal"}, {"paradox_dust", "paradox_crystal"}};
        for (String[] each : made) {
            Key pattern = stage.forMachine(ID + each[0], 1, ID + each[1], 1), dust = Hub.items.named(ID + each[0]);
            back.shelf().insert(pattern, 1, false);
            back.push(Hub.items.pattern(pattern, world), Collections.singletonMap(dust, 1L), 30_000);
        }
        back.shelf().insert(stage.forMachine("iron_ore", 1, "iron_ingot", 1), 1, false);
        DataList marks = new DataList();
        String[] marked = {"antigravity_dust", "gravity_crystal", "graviton"};
        for (int i = 0; i < marked.length; i++) {
            Key key = Hub.items.named(ID + marked[i]);
            marks.add(new Data().putInt("slot", i).put("key", Hub.items.write(key)));
            ((Assembly) back).network().storage().insert(key, 1500, false);
        }
        ((StockAssembly) world.machine(TOP)).settings(new Data().put("marks", marks).putInt("circuit", 2), null);

        Factory small = (Factory) world.machine(SMALL);
        Factory.SCREEN.panel().apply(small).quickMove(Hub.items.named(ID + "chaos_matter"), 2);
        Factory.SCREEN.panel().apply(small).quickMove(Hub.items.speedCard(), 1);
        world.storage().insert(SMALL, Collections.singletonList(com.lumina.bridge.Face.UP), Hub.items.named(ID + "antigravity_dust"), 200_000);
        world.storage().insert(SMALL, Collections.singletonList(com.lumina.bridge.Face.UP), Hub.items.named(ID + "gravity_dust"), 100_000);
        Factory.SCREEN.panel().apply(small).act(null, "stores", 0);
    }
}
