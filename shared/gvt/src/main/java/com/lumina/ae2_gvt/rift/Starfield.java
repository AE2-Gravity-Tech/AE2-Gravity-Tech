package com.lumina.ae2_gvt.rift;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.annihilation.Simplex;
import com.lumina.bridge.content.Ground;
import com.lumina.bridge.content.OwnWorldSpec;

import java.util.function.Consumer;

/** The shattered starfield: broken pieces of sky stone adrift among the stars. One noise makes the large masses, a finer one cracks them into shards. */
public final class Starfield {
    static final String ID = "shattered_starfield";
    public static final String NAME = GravityTech.ID + ":" + ID;
    private static final int HEIGHT = 256, MARGIN = 32, NUMBER = 1127;
    /** The masses are where their noise is over this, the cracks where theirs is so near to 0; smooth stone is so much deeper in. */
    private static final double SOLID = 0.42, CRACK = 0.07, DEEP = 0.2;
    private static final String ROCK = "ae2:sky_stone_block", SMOOTH = "ae2:smooth_sky_stone_block";
    static final OwnWorldSpec SPEC = new OwnWorldSpec(ID, HEIGHT, NUMBER, StarfieldSky.SPEC, Starfield::land);

    private Starfield() {
    }

    private static Consumer<Ground> land(long seed) {
        Simplex masses = new Simplex(seed), cracks = new Simplex(~seed);
        return ground -> {
            for (int x = ground.minX(); x <= ground.maxX(); x++)
                for (int z = ground.minZ(); z <= ground.maxZ(); z++)
                    for (int y = 0; y < HEIGHT; y++) {
                        // thins out towards the top and the bottom of the world
                        double edge = Math.min(1, Math.min(y, HEIGHT - 1 - y) / (double) MARGIN);
                        double mass = masses.at(x / 72.0, y / 44.0, z / 72.0) + (edge - 1) * 0.6;
                        if (mass >= SOLID && Math.abs(cracks.at(x / 15.0, y / 15.0, z / 15.0)) >= CRACK)
                            ground.put(x, y, z, mass > SOLID + DEEP ? SMOOTH : ROCK);
                    }
        };
    }
}
