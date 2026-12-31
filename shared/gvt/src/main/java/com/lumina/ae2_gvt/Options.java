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
    private static final String EFFECTS = "hubEffects", FUSION = "fusionEffects", DETAIL = "hubDetail";
    private static final int FINEST = 2;
    private static @Nullable Platform platform;
    private static volatile boolean effects = true, fusion = true;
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
        out.setProperty(DETAIL, String.valueOf(detail));
        try {
            Files.createDirectories(file().getParent());
            try (Writer writer = Files.newBufferedWriter(file())) {
                out.store(writer, "hubEffects: whether the holes of a formed Twin-Star Hub are drawn. fusionEffects: the star of a fusion generator. hubDetail: 0 coarse, for slow computers, to 2 fine");
            }
        } catch (IOException e) {
            platform.warn("the options could not be written to " + file(), e);
        }
    }
}
