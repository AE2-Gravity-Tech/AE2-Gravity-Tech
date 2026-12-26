package com.lumina.ae2_gvt.collider;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.lumina.ae2_gvt.recipes.ColliderRecipe;
import com.lumina.ae2_gvt.recipes.RecipeAmounts;
import com.lumina.ae2_gvt.recipes.Recipes;
import com.lumina.lmb.assembly.AssemblyRecipe;
import com.lumina.lmb.assembly.AssemblyRecipes;

import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;

import net.minecraft.resources.ResourceLocation;
import com.lumina.twinstar.algorithm.ae2.RecipeHolder;
import net.minecraft.world.level.Level;

/** What the graviton collider makes for the assemblies built into it. */
final class ColliderRecipes implements AssemblyRecipes {
    static final ColliderRecipes INSTANCE = new ColliderRecipes();

    private ColliderRecipes() {
    }

    private record Entry(RecipeHolder<ColliderRecipe> holder) implements AssemblyRecipe {
        @Override
        public ResourceLocation id() {
            return holder.id();
        }

        @Override
        public List<GenericStack> outputs() {
            return holder.value().results();
        }

        @Override
        public long most(Map<AEKey, Long> have, long limit) {
            return holder.value().most(have, limit);
        }

        @Override
        public Map<AEKey, Long> usedUp(Map<AEKey, Long> have, long runs) {
            Map<AEKey, Long> used = holder.value().take(have, runs);
            return used == null ? Map.of() : used;
        }

        @Override
        public boolean takes(AEKey key) {
            return key instanceof AEItemKey item && holder.value().ingredients().stream().anyMatch(in -> in.ingredient().test(item.toStack()));
        }
    }

    private static List<RecipeHolder<ColliderRecipe>> holders(Level level) {
        return RecipeHolder.allOf(level.getRecipeManager().getAllRecipesFor(Recipes.COLLIDER.get()));
    }

    /** Null if it is another machine's. */
    static @Nullable ColliderRecipe of(AssemblyRecipe recipe) {
        return recipe instanceof Entry entry ? entry.holder.value() : null;
    }

    @Override
    public @Nullable AssemblyRecipe find(Level level, ResourceLocation id) {
        for (var holder : holders(level))
            if (holder.id().equals(id))
                return new Entry(holder);
        return null;
    }

    @Override
    public @Nullable Match match(Level level, List<GenericStack> outputs, Map<AEKey, Long> pushed, @Nullable MEStorage network,
                                 @Nullable IActionSource by) {
        for (var holder : holders(level)) {
            long runs = runs(holder.value(), outputs);
            // nothing pushed may be left over
            if (runs > 0 && pushed.equals(holder.value().take(pushed, runs)))
                return new Match(new Entry(holder), runs, pushed);
        }
        return null;
    }

    /** The runs that make exactly what a pattern says, of all or some of the recipe's products; 0 if none do. */
    private static long runs(ColliderRecipe recipe, List<GenericStack> outputs) {
        Map<AEKey, Long> wanted = totals(outputs), made = totals(recipe.results());
        long runs = 0;
        for (var want : wanted.entrySet()) {
            long each = made.getOrDefault(want.getKey(), 0L);
            if (each <= 0 || want.getValue() % each != 0 || runs != 0 && runs != want.getValue() / each)
                return 0;
            runs = want.getValue() / each;
        }
        for (GenericStack out : recipe.results())
            if (!RecipeAmounts.fits(out.amount(), runs))
                return 0;
        return runs;
    }

    private static Map<AEKey, Long> totals(List<GenericStack> stacks) {
        Map<AEKey, Long> totals = new LinkedHashMap<>();
        for (GenericStack stack : stacks)
            totals.merge(stack.what(), stack.amount(), Long::sum);
        return totals;
    }

    @Override
    public List<? extends AssemblyRecipe> all(Level level) {
        return holders(level).stream().map(Entry::new).toList();
    }

    @Override
    public List<? extends AssemblyRecipe> covered(Level level, Map<AEKey, Long> have) {
        return holders(level).stream().filter(h -> h.value().most(have, 1) > 0)
                .sorted(Comparator.<RecipeHolder<ColliderRecipe>>comparingInt(h -> -h.value().ingredients().size())
                        .thenComparing(h -> h.id().toString()))
                .map(Entry::new).toList();
    }
}
