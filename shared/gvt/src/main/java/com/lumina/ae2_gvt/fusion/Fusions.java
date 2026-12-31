package com.lumina.ae2_gvt.fusion;

import com.lumina.ae2_gvt.factory.FactoryRecipe;

import java.util.List;

/** What the fusion generator does, for those who only show it. */
public final class Fusions {
    public record Known(FactoryRecipe makes, int temperature, double power) {
    }

    private Fusions() {
    }

    public static List<Known> all() {
        return Reaction.ALL.all().stream().map(r -> new Known(r.makes(), r.temperature(), r.power())).toList();
    }
}
