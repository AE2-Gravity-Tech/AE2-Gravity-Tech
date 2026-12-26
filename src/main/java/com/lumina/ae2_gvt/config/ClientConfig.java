package com.lumina.ae2_gvt.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** What a player sets for the look of the game on their own computer (the file is config/ae2_gvt-client.toml). */
public class ClientConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    /** 0 low, 1 medium, 2 high. */
    public static final ForgeConfigSpec.IntValue HUB_DETAIL = BUILDER
            .comment("How detailed the inside of the Twin-Star Hub is drawn: 0 low, 1 medium, 2 high. A computer that is short of memory or slow",
                    "when looking at the hub should use 0; the two holes get coarser, and 0 also leaves out the data arcs.")
            .defineInRange("hubDetail", 2, 0, 2);

    /** 0 low, 1 medium, 2 high. */
    public static final ForgeConfigSpec.IntValue HOLE_DETAIL = BUILDER
            .comment("How detailed black and white holes are drawn: 0 low, 1 medium, 2 high. Every hole in range is drawn, but the effects are staged",
                    "by distance, since a far hole's warp is a few pixels: 2 bends the background within 64 blocks and adds small ripples within 32,",
                    "1 bends it within 40 blocks, 0 bends nothing (the hole is a plain sphere and disc with its rings). Farther holes keep the",
                    "rings. Lower also means a shorter drawing distance and a coarser body and disc.")
            .defineInRange("holeDetail", 2, 0, 2);

    /** Switched in the hub controller's screen too. */
    public static final ForgeConfigSpec.BooleanValue HUB_EFFECTS = BUILDER
            .comment("Whether the black and white hole core inside a formed Twin-Star Hub is drawn. Off leaves only the blocks.",
                    "Also switched with the effects button in the hub controller's screen.")
            .define("hubEffects", true);

    /** Switched in the fusion controller's screen too. */
    public static final ForgeConfigSpec.BooleanValue FUSION_EFFECTS = BUILDER
            .comment("Whether the plasma inside a formed fusion generator is drawn. Off leaves only the blocks.",
                    "Also switched with the effects button in the fusion controller's screen.")
            .define("fusionEffects", true);

    /** Switched in the collider controller's screen too. */
    public static final ForgeConfigSpec.BooleanValue COLLIDER_EFFECTS = BUILDER
            .comment("Whether the particles in a graviton collider at work are drawn. Off leaves only the blocks.",
                    "Also switched with the effects button in the collider controller's screen.")
            .define("colliderEffects", true);

    public static final ForgeConfigSpec.BooleanValue COLLECTOR_EFFECTS = BUILDER
            .comment("Whether the space around the core of a graviton collector is bent. Off leaves only the blocks.")
            .define("collectorEffects", true);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }
}
