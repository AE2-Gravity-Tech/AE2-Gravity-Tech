package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.Face;
import com.lumina.bridge.effect.Effect.Layer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HubEffectTest {
    private static final int BLACK_HOLE = 0;

    /** x, y, z, mode, and the length of the normal, for each corner. */
    private static List<float[]> corners(Layer layer, Face front, float seconds) {
        List<float[]> out = new ArrayList<>();
        HubEffect.SPEC.draw(layer, front, seconds, false, 0, 30, 70, -40, (x, y, z, rgb, alpha, u, v, mode, value, nx, ny, nz) ->
                out.add(new float[]{x, y, z, mode, nx * nx + ny * ny + nz * nz, value, alpha}));
        return out;
    }

    /** The black hole is where the structure leaves room for it, whichever way the hub looks: on its dark side, west of the middle when it looks south. */
    @ParameterizedTest
    @EnumSource(value = Face.class, names = {"NORTH", "SOUTH", "WEST", "EAST"})
    void theHolesTurnWithTheStructure(Face front) {
        float x = 0, z = 0, y = 0;
        int all = 0;
        for (float[] c : corners(Layer.SOLID, front, 1))
            if (c[3] == BLACK_HOLE) {
                x += c[0];
                y += c[1];
                z += c[2];
                all++;
            }
        // as HubStructure turns its cells: (x, z) to (-z, x) for west
        float bx = -28, wantX = front == Face.SOUTH ? bx : front == Face.NORTH ? -bx : 0, wantZ = front == Face.WEST ? bx : front == Face.EAST ? -bx : 0;
        assertEquals(wantX, x / all, 0.3);
        assertEquals(wantZ, z / all, 0.3);
        assertEquals(HubShape.CY, y / all, 0.3);
    }

    @Test
    void allOfItStaysInItsBoxAndInWhatACornerCanCarry() {
        for (Layer layer : Layer.values())
            for (float seconds : new float[]{0, 86_399}) {
                List<float[]> corners = corners(layer, Face.SOUTH, seconds);
                assertEquals(0, corners.size() % 4);
                for (float[] c : corners) {
                    assertTrue(Math.abs(c[0]) <= HubEffect.SPEC.reach() && Math.abs(c[2]) <= HubEffect.SPEC.reach() && c[1] >= 0 && c[1] <= HubEffect.SPEC.up());
                    assertEquals(1, c[4], 1e-3);
                    assertTrue(c[5] >= 0 && c[5] < 1 << 15 && c[6] >= 0 && c[6] <= 255);
                }
            }
    }
}
