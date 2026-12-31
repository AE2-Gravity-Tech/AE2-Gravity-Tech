package com.lumina.ae2_gvt.storage;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.content.MatterSpec;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import org.jetbrains.annotations.Nullable;

/** FE that lies in an ME network as items do, beside the power the network runs on. */
public final class Fe {
    /** A byte holds 10,000: a 1k cell about ten million. As much moves at once as with Applied Flux. */
    static final MatterSpec SPEC = new MatterSpec("fe_energy", "fe", 10_000, 16_384, true);

    private Fe() {
    }

    public static Key key() {
        return Hub.items.named(GravityTech.ID + ":" + SPEC.id());
    }

    /** Up to {@code most} of what is stored; returns how much. */
    public static long take(@Nullable Network from, long most) {
        return from == null || most <= 0 ? 0 : from.storage().extract(key(), most, false);
    }

    /** Returns how much found room. */
    public static long store(@Nullable Network in, long amount) {
        return in == null || amount <= 0 ? 0 : in.storage().insert(key(), amount, false);
    }
}
