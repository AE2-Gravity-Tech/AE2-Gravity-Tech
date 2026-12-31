package com.lumina.bridge.recipe;

import java.util.ArrayList;
import java.util.List;

/** The pages of recipes there are: a recipe viewer makes its plugins itself, and they look here. */
public final class RecipeShelf {
    public static final List<RecipePage> PAGES = new ArrayList<>();

    /** Set by a viewer that reads recipes only once: it adds those of a page that came late. */
    public static java.util.function.Consumer<RecipePage> late = page -> { };

    private RecipeShelf() {
    }

    /** What a page shows has come from the server. */
    public static void told(String id) {
        for (RecipePage page : PAGES)
            if (page.id().equals(id))
                late.accept(page);
    }
}
