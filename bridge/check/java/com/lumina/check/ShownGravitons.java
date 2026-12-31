package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.assembly.PatternAssembly;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.World;

/** For pictures: the collector and the collider of the world the checks made, at work. */
final class ShownGravitons {
    private ShownGravitons() {
    }

    static void start(World world, OrderCheck.Stage stage) {
        stage.holdsMatter(GravitonCheck.RING_DRIVE);
        PatternAssembly.SCREEN.panel().apply(world.machine(GravitonCheck.PATTERN)).act(null, "return", 0);
        Assembly stock = (Assembly) world.machine(GravitonCheck.STOCK);
        Contents storage = stock.network().storage();
        storage.extract(Gravitons.graviton(), Long.MAX_VALUE, false);
        storage.extract(Gravitons.antigraviton(), Long.MAX_VALUE, false);
        Key[] marked = {Hub.items.named("ae2_gvt:paradox_dust"), stage.item("singularity")};
        DataList marks = new DataList();
        for (int i = 0; i < marked.length; i++) {
            storage.insert(marked[i], 2000, false);
            marks.add(new Data().putInt("slot", i).put("key", Hub.items.write(marked[i])));
        }
        stock.settings(new Data().put("marks", marks), null);
    }

    /** Room for more. */
    static void empty(World world) {
        Contents storage = ((Assembly) world.machine(GravitonCheck.STOCK)).network().storage();
        storage.extract(Gravitons.graviton(), Long.MAX_VALUE, false);
        storage.extract(Gravitons.antigraviton(), Long.MAX_VALUE, false);
    }
}
