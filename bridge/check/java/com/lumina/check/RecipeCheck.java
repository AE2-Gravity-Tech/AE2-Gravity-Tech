package com.lumina.check;

import com.lumina.ae2_gvt.factory.FactoryRecipe;
import com.lumina.ae2_gvt.factory.FactoryRecipes;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.recipe.RecipePage;
import com.lumina.bridge.recipe.RecipeShelf;
import com.lumina.bridge.recipe.Synced;

import java.util.List;

/** What recipe viewers are given, and what the factories borrow of AE2's own recipes. */
final class RecipeCheck {
    private static int passed;

    private RecipeCheck() {
    }

    private static void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    static int run(OrderCheck.Stage stage) {
        passed = 0;
        int borrowed = 0;
        FactoryRecipe print = null;
        for (FactoryRecipe each : FactoryRecipes.all())
            if (each.id().startsWith("ae2_gvt:/borrowed/ae2/")) {
                borrowed++;
                if (each.inputs().size() == 1 && each.catalysts().isEmpty() && each.inputs().get(0).count() == 1)
                    print = each;
            }
        same(borrowed > 10, true, "recipes of AE2's inscriber: " + borrowed);
        same(print != null, true, "one prints a circuit");
        Key metal = print.inputs().get(0).options().get(0);
        java.util.Map<Key, Long> have = new java.util.HashMap<>();
        have.put(metal, 5L);
        same(print.most(have, 100), 5L, "five of five ingots");
        same(print.gravitons(), 2L, "for two gravitons");
        StringBuilder sizes = new StringBuilder();
        for (RecipePage page : RecipeShelf.PAGES) {
            List<RecipePage.Shown> shown = page.recipes().get();
            sizes.append(' ').append(page.id()).append(' ').append(shown.size());
            for (RecipePage.Shown each : shown)
                for (RecipePage.Slot slot : each.slots())
                    if (slot.options().isEmpty() || slot.x() + 18 > page.width() || slot.y() + 18 > page.height())
                        throw new AssertionError(page.id() + " " + each.id() + ": a place " + slot);
            // the elevator's are only told to players
            same(shown.isEmpty(), page.id().equals("space_mining"), "recipes on the page " + page.id());
        }
        long told = 0;
        int messages = 0;
        for (Data each : Synced.messages()) {
            told += each.toString().length();
            messages++;
            Synced.told(each);
        }
        System.out.println("recipe pages:" + sizes + "; borrowed " + borrowed + "; told in " + messages + " messages, " + told + " letters");
        for (RecipePage page : RecipeShelf.PAGES)
            if (page.id().equals("space_mining"))
                same(page.recipes().get().size() > 5, true, "what the elevator mines, once it is told");
        Synced.told(null);
        return passed;
    }
}
