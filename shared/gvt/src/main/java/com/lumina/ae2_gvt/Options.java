package com.lumina.ae2_gvt;

import com.lumina.bridge.Platform;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** The player's own choices, in one file for every version: only what they see, never what a server does. */
public final class Options {
    private static final String EFFECTS = "hubEffects", FUSION = "fusionEffects", COLLIDER = "colliderEffects", COLLECTOR = "collectorEffects", DETAIL = "hubDetail";
    private static final int FINEST = 2;
    private static @Nullable Platform platform;
    private static volatile boolean effects = true, fusion = true, collider = true, collector = true;
    private static volatile int detail = FINEST;

    private Options() {
    }

    static void start(Platform game) {
        platform = game;
        if (!Files.exists(file()))
            return;
        Properties in = new Properties();
        try (Reader reader = Files.newBufferedReader(file())) {
            in.load(reader);
            effects = !"false".equals(in.getProperty(EFFECTS));
            fusion = !"false".equals(in.getProperty(FUSION));
            collider = !"false".equals(in.getProperty(COLLIDER));
            collector = !"false".equals(in.getProperty(COLLECTOR));
            detail = Math.max(0, Math.min(FINEST, Integer.parseInt(in.getProperty(DETAIL, String.valueOf(FINEST)).trim())));
        } catch (IOException | IllegalArgumentException e) {
            game.warn("the options in " + file() + " cannot be read; the usual ones are used", e);
        }
    }

    private static Path file() {
        return platform.configFolder().resolve(GravityTech.ID + ".properties");
    }

    /** The black and the white hole of a formed hub are drawn. */
    public static boolean effects() {
        return effects;
    }

    /** The star of a formed fusion generator is drawn. */
    public static boolean fusion() {
        return fusion;
    }

    public static void fusion(boolean on) {
        fusion = on;
        write();
    }

    /** What flies in a graviton collider at work is drawn. */
    public static boolean collider() {
        return collider;
    }

    public static void collider(boolean on) {
        collider = on;
        write();
    }

    /** Graviton collectors bend the picture round their cores. */
    public static boolean collector() {
        return collector;
    }

    /** 0 coarse, 1, 2 fine. */
    public static int detail() {
        return detail;
    }

    public static void effects(boolean on) {
        effects = on;
        write();
    }

    private static void write() {
        Properties out = new Properties();
        out.setProperty(EFFECTS, String.valueOf(effects));
        out.setProperty(FUSION, String.valueOf(fusion));
        out.setProperty(COLLIDER, String.valueOf(collider));
        out.setProperty(COLLECTOR, String.valueOf(collector));
        out.setProperty(DETAIL, String.valueOf(detail));
        try {
            Files.createDirectories(file().getParent());
            try (Writer writer = Files.newBufferedWriter(file())) {
                out.store(writer, "hubEffects: whether the holes of a formed Twin-Star Hub are drawn. fusionEffects: the star of a fusion generator. colliderEffects: what flies in a graviton collider. "
                        + "collectorEffects: what a graviton collector bends. hubDetail: 0 coarse, for slow computers, to 2 fine");
            }
        } catch (IOException e) {
            platform.warn("the options could not be written to " + file(), e);
        }
    }
}
