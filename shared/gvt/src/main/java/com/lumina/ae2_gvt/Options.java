package com.lumina.ae2_gvt;

import com.lumina.bridge.Platform;
import com.lumina.corelib.settings.Setting;
import com.lumina.corelib.settings.SettingsFile;

/** The player's own choices: only what they see, never what a server does. */
public final class Options {
    private static Platform platform;
    private static final SettingsFile FILE = new SettingsFile((what, why) -> platform.warn(what, why));
    static final Setting HUB_DETAIL = FILE.whole("hubDetail", 2, 0, 2, "How detailed the inside of the Twin-Star Hub is drawn: 0 low, 1 medium, 2 high. A computer that is short of memory or slow\n"
            + "when looking at the hub should use 0; the two holes get coarser, and 0 also leaves out the data arcs.");
    static final Setting HOLE_DETAIL = FILE.whole("holeDetail", 2, 0, 2, "How detailed black and white holes are drawn: 0 low, 1 medium, 2 high.\n"
            + "2 bends the background within 64 blocks and adds small ripples within 32, 1 bends it within 40 blocks, 0 bends nothing.\n"
            + "Lower also means a shorter drawing distance and a coarser body and disc.");
    static final Setting HUB = FILE.flag("hubEffects", true, "Whether the black and white hole core inside a formed Twin-Star Hub is drawn. Off leaves only the blocks.\n"
            + "Also switched with the effects button in the hub controller's screen.");
    static final Setting FUSION = FILE.flag("fusionEffects", true, "Whether the plasma inside a formed fusion generator is drawn. Off leaves only the blocks.\n"
            + "Also switched with the effects button in the fusion controller's screen.");
    static final Setting COLLIDER = FILE.flag("colliderEffects", true, "Whether the particles in a graviton collider at work are drawn. Off leaves only the blocks.\n"
            + "Also switched with the effects button in the collider controller's screen.");
    static final Setting COLLECTOR = FILE.flag("collectorEffects", true, "Whether the space around the core of a graviton collector is bent. Off leaves only the blocks.");

    private Options() {
    }

    static void start(Platform game) {
        platform = game;
        FILE.open(game.configFolder().resolve(GravityTech.ID + "-client.toml"));
    }

    /** The black and the white hole of a formed hub are drawn. */
    public static boolean effects() {
        return HUB.on();
    }

    public static void effects(boolean on) {
        HUB.set(on);
    }

    /** The star of a formed fusion generator is drawn. */
    public static boolean fusion() {
        return FUSION.on();
    }

    public static void fusion(boolean on) {
        FUSION.set(on);
    }

    /** What flies in a graviton collider at work is drawn. */
    public static boolean collider() {
        return COLLIDER.on();
    }

    public static void collider(boolean on) {
        COLLIDER.set(on);
    }

    /** Graviton collectors bend the picture round their cores. */
    public static boolean collector() {
        return COLLECTOR.on();
    }

    /** Of the hub: 0 coarse, 1, 2 fine. */
    public static int detail() {
        return HUB_DETAIL.number();
    }

    /** The same of black and white holes. */
    public static int holes() {
        return HOLE_DETAIL.number();
    }
}
