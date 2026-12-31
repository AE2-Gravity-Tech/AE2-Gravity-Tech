package com.lumina.ae2_gvt.hole;

import com.lumina.ae2_gvt.annihilation.Aftermath;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.ExplosionWatch.Spared;
import com.lumina.bridge.content.Life.Lying;
import com.lumina.bridge.port.World;

import java.util.List;

/**
 * What an explosion makes of the items that lie together in it. With the mod's own recipes chaos matter, a singularity and 64 gravity dust fall in on
 * themselves: a black hole; with an anti-singularity a white one.
 */
final class Collapses {
    private Collapses() {
    }

    static Spared exploded(World world, List<Lying> items) {
        Spared spared = Spared.NOTHING;
        if (items.isEmpty())
            return spared;
        for (HoleRecipes.Collapse recipe : HoleRecipes.collapses()) {
            boolean made = false;
            for (Lying core : items)
                if (core.count() > 0 && recipe.center().is(core.key()))
                    made |= make(world, recipe, core, items);
            if (made && recipe.spares().equals("all"))
                return Spared.ALL;      // and no other recipe is tried
            if (made && recipe.spares().equals("items"))
                spared = Spared.ITEMS;
        }
        return spared;
    }

    private static boolean make(World world, HoleRecipes.Collapse recipe, Lying core, List<Lying> items) {
        List<Lying> near = items.stream().filter(i -> i.count() > 0 && i.distanceSqr(core) <= recipe.radius() * recipe.radius()).toList();
        int times = count(near, recipe.center()) / recipe.center().count();
        for (HoleRecipes.Part part : recipe.parts())
            times = Math.min(times, count(near, part) / part.count());
        if (times <= 0)
            return false;
        if (!recipe.repeat())
            times = 1;
        double x = core.x(), y = core.y(), z = core.z();
        take(near, recipe.center(), times);
        for (HoleRecipes.Part part : recipe.parts())
            take(near, part, times);
        for (HoleRecipes.Made made : recipe.results())
            world.life().drop(x, y, z, made.key(), (long) made.count() * times, 0);
        // once the explosion is over: AE2's tiny TNT asks first and only then picks the blocks it breaks
        if (!recipe.block().isEmpty())
            Aftermath.of(world).placeSoon(Pos.of((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)), recipe.block());
        return true;
    }

    private static int count(List<Lying> items, HoleRecipes.Part part) {
        return items.stream().filter(i -> i.count() > 0 && part.is(i.key())).mapToInt(Lying::count).sum();
    }

    private static void take(List<Lying> items, HoleRecipes.Part part, int times) {
        int left = part.count() * times;
        for (Lying item : items) {
            if (left <= 0)
                return;
            if (item.count() <= 0 || !part.is(item.key()))
                continue;
            int out = Math.min(left, item.count());
            item.take(out);
            left -= out;
        }
    }
}
