package com.lumina.ae2_gvt.hole;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.bridge.content.Ground;
import com.lumina.bridge.content.NaturalSpec;

import java.util.Random;

/**
 * A black hole that fell from the sky, as often as AE2's meteorites: it hangs in the middle of the hollow that it ate into the rock. As those it lies in an
 * open crater, half buried or buried.
 */
final class Crater implements NaturalSpec.Found {
    static final NaturalSpec SPEC = new NaturalSpec("black_hole", Crater::new);

    private enum Kind {
        OPEN, HALF, BURIED
    }

    private static final int SMALLEST = 4, SIZES = 5, DEEPER = 12;
    /** clear of the bedrock */
    private static final int OFF_THE_GROUND = 6;
    /** what stands on the ground over a crater goes with it */
    private static final int ABOVE = 16;

    private final int x, y, z, surface, radius, crater;

    private Crater(int x, int z, int surface, int lowest, Random random) {
        this.x = x;
        this.z = z;
        this.surface = surface;
        radius = SMALLEST + random.nextInt(SIZES);
        Kind kind = Kind.values()[random.nextInt(Kind.values().length)];
        int deep = random.nextInt(DEEPER);
        int middle = kind == Kind.OPEN ? surface - radius + 2 : kind == Kind.HALF ? surface - radius - 1 : surface - radius * 2 - deep;
        y = Math.max(middle, lowest + radius + OFF_THE_GROUND);
        crater = kind == Kind.OPEN ? radius * 2 : kind == Kind.HALF ? radius + 2 : 0;
    }

    @Override
    public NaturalSpec.Box box() {
        int out = Math.max(radius, crater) + 1;
        return new NaturalSpec.Box(x - out, y - radius - 1, z - out, x + out, crater == 0 ? y + radius + 1 : Math.max(y + radius, surface) + ABOVE, z + out);
    }

    @Override
    public void make(Ground ground) {
        NaturalSpec.Box box = box();
        for (int bx = Math.max(box.minX(), ground.minX()); bx <= Math.min(box.maxX(), ground.maxX()); bx++)
            for (int bz = Math.max(box.minZ(), ground.minZ()); bz <= Math.min(box.maxZ(), ground.maxZ()); bz++) {
                int dx = bx - x, dz = bz - z;
                double far = Math.sqrt(dx * dx + dz * dz) / Math.max(1, crater);
                // the bowl: down to the hole in the middle, up to the surface at its rim
                double bowl = far < 1 && crater > 0 ? y + (surface - y) * far * far : Double.MAX_VALUE;
                for (int by = box.minY(); by <= box.maxY(); by++)
                    if (dx * dx + (by - y) * (by - y) + dz * dz <= radius * radius || by >= bowl)
                        ground.dig(bx, by, bz);
            }
        if (x >= ground.minX() && x <= ground.maxX() && z >= ground.minZ() && z <= ground.maxZ())
            ground.put(x, y, z, GravityTech.ID + ":black_hole");
    }
}
