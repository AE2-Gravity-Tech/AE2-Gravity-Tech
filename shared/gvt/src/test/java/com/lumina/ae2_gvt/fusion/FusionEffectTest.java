package com.lumina.ae2_gvt.fusion;

import com.lumina.bridge.Face;
import com.lumina.bridge.effect.Effect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FusionEffectTest {
    /** The shader takes the eye's direction by the world's axes: told by the controller's, the star stands beside its rings, cut off at the square's edge. */
    @Test
    void theShaderLooksTheWayTheEyeDoesWhicheverWayTheControllerFaces() {
        float x = 9, y = 3, z = -14, up = (float) (TowerShape.STAR_Y - TowerShape.CTRL_Y - 0.5);
        double far = Math.sqrt(x * x + (y - up) * (y - up) + z * z);
        for (Face front : new Face[]{Face.SOUTH, Face.WEST, Face.NORTH, Face.EAST}) {
            int[] seen = {0};
            FusionEffect.SPEC.draw(Effect.Layer.OVER, front, 0, true, 9000, x, y, z, (cx, cy, cz, rgb, alpha, u, v, mode, value, nx, ny, nz) -> {
                seen[0]++;
                // as fusion_plasma.fsh reads it, for an eye below the star
                double ty = 1 - Math.abs(u) - Math.abs(v), tx = (1 - Math.abs(v)) * (u < 0 ? -1 : 1), tz = (1 - Math.abs(u)) * (v < 0 ? -1 : 1), l = Math.sqrt(tx * tx + ty * ty + tz * tz);
                assertEquals(x / far, tx / l, 1e-4, front + " x");
                assertEquals((y - up) / far, ty / l, 1e-4, front + " y");
                assertEquals(z / far, tz / l, 1e-4, front + " z");
            });
            assertEquals(4, seen[0]);
        }
    }
}
