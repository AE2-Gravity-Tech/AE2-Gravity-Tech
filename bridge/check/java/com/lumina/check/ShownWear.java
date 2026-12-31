package com.lumina.check;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;

/** For pictures: the armour, from the head down, with modules in it. */
final class ShownWear {
    private static final String[] PIECES = {"antigravity_helmet", "antigravity_chestplate", "antigravity_leggings", "antigravity_boots"};
    private static final String[][] MODULES = {{"night_vision", "reach"}, {"magnet", "auto_stock", "max_health", "undying", "thorns", "shield"}, {"phase"}, {"dash"}};

    private ShownWear() {
    }

    static Key[] pieces() {
        Key[] out = new Key[PIECES.length];
        for (int i = 0; i < out.length; i++) {
            DataList list = new DataList();
            for (String each : MODULES[i])
                list.add(new Data().putString("id", each).putBoolean("on", !each.equals("magnet")));
            out[i] = Hub.items.with(Hub.items.named("ae2_gvt:" + PIECES[i]), new Data().put("modules", list));
        }
        return out;
    }
}
