package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.look.Dress;
import com.lumina.bridge.look.Looks;
import com.lumina.lmb.world.Multiblocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a player's computer makes of a formed hub, from the few words the server sends. */
class HubLooksTest {
    private static final Pos AT = Pos.of(400, 10, 400), PORT = AT.relative(Face.UP, 1);
    private static final Data TOLD = new Data().putString("definition", "ae2_gvt:hexagram_hub").putInt("transform", 0).putIntArray("params", new int[0]);
    private static final Dress.Room ROOM = new Dress.Room();
    private static Looks looks;

    @BeforeAll
    static void start() {
        Multiblocks.start((Structures) Proxy.newProxyInstance(HubLooksTest.class.getClassLoader(), new Class<?>[]{Structures.class}, (game, method, with) -> {
            if (method.getName().equals("looks"))
                looks = (Looks) with[0];
            return method.getName().equals("named") ? with[0] : null;
        }));
        HubStructure.register();
        Registrar registrar = (Registrar) Proxy.newProxyInstance(HubLooksTest.class.getClassLoader(), new Class<?>[]{Registrar.class}, (game, method, with) -> {
            if (with[0] instanceof BlockSpec spec)
                ROOM.add("ae2_gvt:" + spec.id(), spec);
            return null;
        });
        Hub.register(registrar);
        com.lumina.ae2_gvt.material.Materials.register(registrar);
        ROOM.set(looks);
    }

    @BeforeEach
    void none() {
        looks.cleared();
    }

    private static Dress dress(Pos at, String id) {
        return ROOM.of(id, at.x(), at.y(), at.z(), (x, y, z) -> null);
    }

    @Test
    void onlyAFormedOneLooksFormed() {
        assertNull(dress(AT, HubStructure.CONTROLLER));
        assertArrayEquals(new int[]{400 - 117, 10, 400 - 117, 400 + 117, 130, 400 + 117}, looks.changed(AT, TOLD));
        Dress lit = dress(AT, HubStructure.CONTROLLER);
        assertEquals("twin_star_hub", lit.model().id());
        assertTrue(lit.own() && lit.layers().isEmpty());
        assertNotNull(looks.changed(AT, null));
        assertNull(dress(AT, HubStructure.CONTROLLER));
    }

    @Test
    void aPortLooksLikeThePillarItStandsInFor() {
        looks.changed(AT, TOLD);
        Dress port = dress(PORT, HubStructure.PORT);
        assertEquals("hub_pillar", port.model().id());
        assertFalse(port.own());
        assertEquals("hub_port_overlay", port.layers().get(0).picture());
        assertTrue(dress(PORT, HubStructure.PILLAR).own());
    }

    @Test
    void aWrongBlockOrOneOutsideLooksAsItIs() {
        looks.changed(AT, TOLD);
        assertNull(dress(AT, "ae2_gvt:gravity_block"));
        assertNull(dress(AT.relative(Face.DOWN, 1), "ae2_gvt:gravity_block"));
    }

    /** Whichever block of ours the hub is built of, it has a look of its own once formed. */
    @Test
    void everyBlockOfOursChanges() {
        looks.changed(AT, TOLD);
        int r = HubShape.R, seen = 0;
        for (int y = 0; y < HubShape.H; y++)
            for (int z = -r; z <= r; z++)
                for (int x = -r; x <= r; x++) {
                    int role = HubShape.cell(x, y, z) & HubShape.ROLE_MASK;
                    String id = role == 0 || role == HubShape.CTRL ? "" : HubShape.BLOCK_IDS[role];
                    if (!id.startsWith("ae2_gvt:"))
                        continue;
                    assertNotNull(dress(AT.offset(x, y, z), id), id);
                    seen++;
                    if (System.getenv("WHERE") != null)
                        System.out.println("cell " + id + " " + x + " " + y + " " + z);
                }
        assertTrue(seen > 1000);
    }
}
