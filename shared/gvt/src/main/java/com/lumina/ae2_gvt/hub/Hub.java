package com.lumina.ae2_gvt.hub;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.BlockSpec.Material;
import com.lumina.bridge.content.BlockSpec.Turn;
import com.lumina.bridge.content.Items;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Twin-Star Hub's blocks: the controller, and the units that go into it. Black-hole crafting units give capacity, white-hole
 * computing units parallel runs, each in four tiers.
 */
public final class Hub {
    public static final List<String> TIERS = List.of("singular", "imaginary", "paradox", "planck");
    private static final String TAB = GravityTech.ID, CRAFTING = "_crafting_unit", COMPUTING = "_computing_unit";

    public static Items items;

    private Hub() {
    }

    public static void register(Registrar registrar) {
        registrar.block(new BlockSpec("twin_star_hub", TAB, Material.METAL, 2.2f, 11f, 15, Turn.FRONT, true, TwinStarHub::new));
        for (String tier : TIERS) {
            registrar.block(unit(tier + CRAFTING));
            registrar.block(unit(tier + COMPUTING));
        }
    }

    private static BlockSpec unit(String id) {
        return new BlockSpec(id, TAB, Material.METAL, 2.2f, 11f, 0, Turn.NONE, false, null);
    }

    /** Tier of a black-hole crafting unit (0 = singular … 3 = planck), −1 for anything else. */
    public static int craftingTier(Key key) {
        return tier(key, CRAFTING);
    }

    /** Tier of a white-hole computing unit, −1 for anything else. */
    public static int computingTier(Key key) {
        return tier(key, COMPUTING);
    }

    private static int tier(Key key, String kind) {
        for (int i = 0; i < TIERS.size(); i++)
            if (key.equals(unit(i, kind)))
                return i;
        return -1;
    }

    private static @Nullable Key unit(int tier, String kind) {
        return items.named(GravityTech.ID + ":" + TIERS.get(tier) + kind);
    }

    public static Key craftingUnit(int tier) {
        return unit(tier, CRAFTING);
    }

    public static Key computingUnit(int tier) {
        return unit(tier, COMPUTING);
    }
}
