package com.lumina.ae2_gvt.graviton;

import com.lumina.ae2_gvt.Options;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Effect;
import com.lumina.bridge.effect.EffectSpec;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The graviton collider at work: what {@link Beams} says, as squares that face the eye. */
final class ColliderEffect implements Effect {
    static final EffectSpec SPEC = new EffectSpec("collider_glow", Ring.WIDE, 4, new ColliderEffect());

    /** Ticks it takes to start up, and to die down. */
    private static final int STARTS = 20, TICKS = 20;
    /** The time an effect is told starts anew after so many ticks. */
    private static final int DAY = 1_728_000;
    /** From the controller to the ring's middle. */
    private static final float BACK = -Ring.MIDDLE;
    private static final int KINDS = 3, ON = 4, SHIFT = 3;

    private record Sprite(float x, float y, float z, double far, float radius, int kind, int rgb, int alpha) {
    }

    /** What the machine tells its effect: what it makes, and since when it is at work, or not. */
    static int told(int kinds, boolean on, long since) {
        return (int) (since % DAY) << SHIFT | (on ? ON : 0) | kinds;
    }

    private static double strength(int told, double ticks) {
        double passed = Math.min(1, Math.max(0, ticks - (told >>> SHIFT)) / STARTS);
        return (told & ON) != 0 ? passed : 1 - passed;
    }

    @Override
    public boolean isOn() {
        return Options.collider();
    }

    @Override
    public void draw(Layer layer, Frame frame, Brush to) {
        double ticks = frame.seconds() * TICKS, strength = strength(frame.shown(), ticks);
        if (layer != Layer.OVER || strength <= 0 || (frame.shown() & KINDS) == 0)
            return;
        float ex = frame.x(), ey = frame.y(), ez = frame.z() - BACK;
        List<Sprite> sprites = new ArrayList<>();
        Beams.draw(ticks, frame.shown() & KINDS, strength, (x, y, z, radius, kind, rgb, alpha) ->
                sprites.add(new Sprite((float) x, (float) y, (float) z, (x - ex) * (x - ex) + (y - ey) * (y - ey) + (z - ez) * (z - ez), (float) radius, kind, rgb,
                        (int) Math.round(255 * Math.max(0, Math.min(1, alpha))))));
        // from afar: a dark ball covers what is behind it
        sprites.sort(Comparator.comparingDouble(Sprite::far).reversed());
        for (Sprite s : sprites)
            square(to, s, ex - s.x, ey - s.y, ez - s.z);
    }

    /** Square to the way to the eye. */
    private static void square(Brush to, Sprite s, float dx, float dy, float dz) {
        float flat = (float) Math.max(1e-4, Math.sqrt(dx * dx + dz * dz)), far = (float) Math.sqrt(flat * flat + dy * dy);
        float rx = dz / flat, rz = -dx / flat, ux = -dx * dy / (flat * far), uy = flat / far, uz = -dz * dy / (flat * far);
        for (int k = 0; k < 4; k++) {
            int a = k == 1 || k == 2 ? 1 : -1, b = k < 2 ? -1 : 1;
            to.corner(s.x + (rx * a + ux * b) * s.radius, s.y + uy * b * s.radius, BACK + s.z + (rz * a + uz * b) * s.radius, s.rgb, s.alpha, a, b, s.kind, 0, 0, 1, 0);
        }
    }
}
