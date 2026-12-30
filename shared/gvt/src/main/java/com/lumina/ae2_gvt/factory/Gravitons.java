package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.content.MatterSpec;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.key.Key;

/** What holes let go and machines run on: only in ME networks. */
public final class Gravitons {
    private static final String GRAVITON = "graviton", ANTIGRAVITON = "antigraviton", KIND = "graviton";

    private Gravitons() {
    }

    public static void register(Registrar registrar) {
        registrar.matter(new MatterSpec(GRAVITON, KIND));
        registrar.matter(new MatterSpec(ANTIGRAVITON, KIND));
    }

    public static Key graviton() {
        return Hub.items.named(GravityTech.ID + ":" + GRAVITON);
    }

    public static Key antigraviton() {
        return Hub.items.named(GravityTech.ID + ":" + ANTIGRAVITON);
    }
}
