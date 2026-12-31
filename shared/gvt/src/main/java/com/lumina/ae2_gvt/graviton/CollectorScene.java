package com.lumina.ae2_gvt.graviton;

import com.lumina.ae2_gvt.Options;
import com.lumina.bridge.Pos;
import com.lumina.bridge.effect.Canvas;
import com.lumina.bridge.effect.Pass;
import com.lumina.bridge.effect.Scene;
import com.lumina.bridge.effect.SceneSpec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Gravitons are not to be seen, but in a collector the picture behind swirls towards its two cores: in the open frame below, and in the glass above. */
final class CollectorScene implements Scene {
    private static final Pass BENT = new Pass("collector_lens", Pass.Way.BENT);
    static final SceneSpec SPEC = new SceneSpec(Collections.singletonList(BENT), new CollectorScene());

    /** How high its middle is over the foot, and half its width and height; in blocks. */
    private static final float[][] PLACES = {{15.5f / 16, 0.45f, 0.75f}, {57f / 16, 0.3f, 0.32f}};
    private static final int SEEN = 64, MOST = 6, WHITE = 0xFFFFFF, FULL = 255;

    private record Tower(float x, float y, float z, double far) {
    }

    @Override
    public void draw(View view, Canvas to) {
        if (!Options.collector())
            return;
        List<Tower> towers = new ArrayList<>();
        for (Pos pos : view.seen().apply(Collector.ID)) {
            float x = (float) (pos.x() + 0.5 - view.x()), y = (float) (pos.y() - view.y()), z = (float) (pos.z() + 0.5 - view.z());
            double far = Math.sqrt(x * x + y * y + z * z);
            if (far < SEEN)
                towers.add(new Tower(x, y, z, far));
        }
        // the nearest, from far to near: one bends those behind it
        towers.sort((a, b) -> Double.compare(b.far, a.far));
        float[] r = view.right(), u = view.up();
        for (Tower tower : towers.subList(Math.max(0, towers.size() - MOST), towers.size()))
            for (float[] place : PLACES) {
                float y = tower.y + place[0], wide = place[1], high = place[2];
                to.draw(BENT, tower.x, y, tower.z, Math.max(wide, high), brush -> {
                    for (int k = 0; k < 4; k++) {
                        int a = k == 1 || k == 2 ? 1 : -1, b = k < 2 ? -1 : 1;
                        brush.corner(tower.x + r[0] * a * wide + u[0] * b * high, y + r[1] * a * wide + u[1] * b * high, tower.z + r[2] * a * wide + u[2] * b * high, WHITE, FULL, a, b, 0, 0,
                                0, 0, 1);
                    }
                });
            }
    }
}
