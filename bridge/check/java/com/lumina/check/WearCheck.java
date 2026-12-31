package com.lumina.check;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Wear;
import com.lumina.bridge.content.Wearer;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;

/** The antigravity armour on a player nobody sees. */
final class WearCheck {
    private static final String ID = "ae2_gvt:", MODULES = "modules";
    private static final String[] PIECES = {"antigravity_helmet", "antigravity_chestplate", "antigravity_leggings", "antigravity_boots"};
    private static int passed;

    private WearCheck() {
    }

    private static void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    private static Data with(String... modules) {
        DataList list = new DataList();
        for (String each : modules)
            list.add(new Data().putString("id", each).putBoolean("on", true));
        return new Data().put(MODULES, list);
    }

    static int run(World world, OrderCheck.Stage stage) {
        passed = 0;
        Pos at = Pos.of(60, 101, 90);
        Key[] pieces = new Key[4];
        for (int i = 0; i < 4; i++)
            same((pieces[i] = Hub.items.named(ID + PIECES[i])) != null, true, PIECES[i]);
        Wearer who = stage.wearer(at, pieces);
        same(who.piece(Wear.Piece.CHEST) != null && who.piece(Wear.Piece.FEET) != null, true, "it is worn");
        float health = who.maxHealth();
        who.piece(Wear.Piece.CHEST, with("max_health", "damage_reduction", "fire_resistance", "undying", "thorns"));
        who.piece(Wear.Piece.LEGS, with("move_speed"));
        who.piece(Wear.Piece.HEAD, with("night_vision"));
        same(who.piece(Wear.Piece.CHEST).getList(MODULES).size(), 5, "the modules are kept on the piece");
        for (int i = 0; i < 20; i++)
            stage.wearerTick();
        same(who.maxHealth(), health + 8, "eight more health");
        who.health(health);
        same(stage.strike("fall", 10), 0f, "falling does not hurt");
        same(stage.strike("fire", 5), 0f, "nor does fire");
        same(stage.strike("magic", 5) == 2f, true, "three less of any other blow");
        same(stage.strike("magic", 1000), 0f, "a deadly one is none");
        same(who.health(), who.maxHealth() / 2, "and leaves half");
        same(stage.strike("magic", 6), 3f, "once");
        who.piece(Wear.Piece.CHEST, with());
        for (int i = 0; i < 20; i++)
            stage.wearerTick();
        same(who.maxHealth(), health, "without the module no more than before");
        stage.wearer(at);
        for (int i = 0; i < 20; i++)
            stage.wearerTick();
        same(who.piece(Wear.Piece.HEAD) == null, true, "it is off");
        Pos found = com.lumina.ae2_gvt.hole.Detector.nearest(world, at);
        System.out.println("the nearest hole that fell is at " + found);
        same(found == null || Math.abs(found.x() - at.x()) <= 1024 && Math.abs(found.z() - at.z()) <= 1024, true, "no farther than that");
        return passed;
    }
}
