package com.lumina.ae2_gvt.recipes;

import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.lumina.lmb.assembly.AssemblyOrder;
import com.lumina.lmb.assembly.AssemblyRecipe;
import com.lumina.lmb.assembly.AssemblyRecipes;
import com.lumina.twinstar.algorithm.ae2.RecipeHolder;

import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** What the fusion tower makes for the assemblies built into it. */
public final class FusionReactions implements AssemblyRecipes {
    public static final FusionReactions INSTANCE = new FusionReactions();

    private FusionReactions() {
    }

    private record Entry(RecipeHolder<FusionRecipe> holder) implements AssemblyRecipe {
        @Override
        public ResourceLocation id() {
            return holder.id();
        }

        @Override
        public List<GenericStack> outputs() {
            return holder.value().outputs();
        }

        @Override
        public long most(Map<AEKey, Long> have, long limit) {
            return FusionPatternMatch.most(holder.value(), have, limit);
        }

        @Override
        public Map<AEKey, Long> usedUp(Map<AEKey, Long> have, long runs) {
            return FusionPatternMatch.usedUp(holder.value(), have, runs);
        }

        @Override
        public boolean takes(AEKey key) {
            FusionRecipe r = holder.value();
            return key instanceof AEItemKey item && r.ingredients().stream().anyMatch(in -> in.ingredient().test(item.toStack()))
                    || r.keys().stream().anyMatch(cost -> cost.what().equals(key));
        }
    }

    /** The recipe of an order; null if it is another machine's, or gone. */
    public static @Nullable RecipeHolder<FusionRecipe> of(AssemblyOrder order, Level level) {
        return order.recipe(level) instanceof Entry entry ? entry.holder : null;
    }

    /** Whether a reaction runs at that temperature. */
    public static boolean hotEnough(AssemblyRecipe recipe, double temperature) {
        return recipe instanceof Entry entry && temperature >= entry.holder.value().temperature();
    }

    @Override
    public @Nullable AssemblyRecipe find(Level level, ResourceLocation id) {
        var holder = FusionPatternMatch.byId(level, id);
        return holder == null ? null : new Entry(holder);
    }

    @Override
    public @Nullable Match match(Level level, List<GenericStack> outputs, Map<AEKey, Long> pushed, @Nullable MEStorage network,
                                 @Nullable IActionSource by) {
        for (var holder : FusionPatternMatch.candidates(level, outputs)) {
            long runs = FusionPatternMatch.runs(holder.value(), outputs, pushed);
            if (runs > 0)
                return new Match(new Entry(holder), runs, pushed);
        }
        return null;
    }

    @Override
    public List<? extends AssemblyRecipe> all(Level level) {
        return RecipeHolder.allOf(level.getRecipeManager().getAllRecipesFor(Recipes.FUSION.get())).stream().map(Entry::new).toList();
    }

    @Override
    public List<? extends AssemblyRecipe> covered(Level level, Map<AEKey, Long> have) {
        return FusionPatternMatch.covered(level, have).stream().map(Entry::new).toList();
    }
}
