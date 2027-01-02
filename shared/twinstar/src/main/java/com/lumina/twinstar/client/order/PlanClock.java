package com.lumina.twinstar.client.order;

import com.lumina.twinstar.order.PlanView;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What the player waits for a plan, from the press to the picture. The server says how long its own steps took; the rest is the way and the screen. */
final class PlanClock {
    private static final String[] STAGES = {"read", "queue", "prepare", "plan", "tick", "tree"};

    private long pressed, arrived, waited, screen;
    private @Nullable PlanView timed;

    void pressed() {
        pressed = System.nanoTime();
    }

    void arrived() {
        arrived = System.nanoTime();
    }

    void drawn(PlanView view) {
        if (view == timed)
            return;
        long now = System.nanoTime();
        screen = now - arrived;
        waited = pressed == 0 ? 0 : now - pressed;
        pressed = 0;
        timed = view;
    }

    String line(Kit kit, PlanView view) {
        return view == timed && waited > 0 ? kit.say("plan.wait", ms(waited)) : kit.say("plan.time", String.format(Locale.ROOT, "%.1f", view.planNanos() / 1e6));
    }

    List<String> steps(Kit kit, PlanView view) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < STAGES.length; i++)
            lines.add(kit.say("plan.stage." + STAGES[i], ms(view.stages()[i])));
        if (view == timed) {
            if (waited > 0)
                lines.add(kit.say("plan.stage.network", ms(Math.max(0, waited - view.planNanos() - view.stages()[5] - screen))));
            lines.add(kit.say("plan.stage.screen", ms(screen)));
        }
        return lines;
    }

    private static String ms(long nanos) {
        double millis = nanos / 1e6;
        return millis >= 1000 ? String.format(Locale.ROOT, "%.2f s", millis / 1000) : String.format(Locale.ROOT, "%.1f ms", millis);
    }
}
