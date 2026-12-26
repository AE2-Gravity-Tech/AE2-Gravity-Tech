package com.lumina.ae2_gvt.recipes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.stacks.GenericStack;
import appeng.util.ConfigInventory;
import com.lumina.twinstar.algorithm.ae2.RecipeHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Whether what a pattern provider hands over is some number of reactions of a fusion recipe, as
 * {@link PatternMatch} does for the factory: a pattern the player multiplied is that many reactions of the same recipe.
 */
public final class FusionPatternMatch {
    private static final int SCRATCH_SLOTS = 64;
    private static final ThreadLocal<ConfigInventory> SCRATCH = ThreadLocal.withInitial(() -> {
        ConfigInventory slots = ConfigInventory.configStacks(null, SCRATCH_SLOTS, () -> {
        }, true);
        for (AEKeyType type : AEKeyTypes.getAll())
            slots.setCapacity(type, Long.MAX_VALUE);
        return slots;
    });

    private FusionPatternMatch() {
    }

    /** The fusion recipes that make what the pattern says. */
    public static List<RecipeHolder<FusionRecipe>> candidates(Level level, List<GenericStack> outputs) {
        List<RecipeHolder<FusionRecipe>> found = new ArrayList<>();
        for (var holder : RecipeHolder.allOf(level.getRecipeManager().getAllRecipesFor(Recipes.FUSION.get())))
            if (outputRuns(holder.value(), outputs) > 0)
                found.add(holder);
        return found;
    }

    public static @Nullable RecipeHolder<FusionRecipe> byId(Level level, ResourceLocation id) {
        for (var holder : RecipeHolder.allOf(level.getRecipeManager().getAllRecipesFor(Recipes.FUSION.get())))
            if (holder.id().equals(id))
                return holder;
        return null;
    }

    /** The reactions of the recipe that make exactly those outputs, or 0. */
    private static long outputRuns(FusionRecipe recipe, List<GenericStack> patternOutputs) {
        Map<AEKey, Long> made = new LinkedHashMap<>();
        for (var out : recipe.results())
            made.merge(AEItemKey.of(out), (long) out.getCount(), Long::sum);
        Map<AEKey, Long> wanted = new LinkedHashMap<>();
        for (GenericStack out : patternOutputs)
            wanted.merge(out.what(), out.amount(), Long::sum);
        if (wanted.isEmpty() || made.isEmpty())
            return 0;
        var first = wanted.entrySet().iterator().next();
        Long once = made.get(first.getKey());
        if (once == null || first.getValue() % once != 0)
            return 0;
        long runs = first.getValue() / once;
        for (var want : wanted.entrySet()) {
            Long each = made.get(want.getKey());
            if (each == null || !RecipeAmounts.fits(each, runs) || each * runs != want.getValue())
                return 0;
        }
        return runs;
    }

    /** The reactions of the recipe that make what the pattern says out of exactly what was pushed, or 0. */
    public static long runs(FusionRecipe recipe, List<GenericStack> patternOutputs, Map<AEKey, Long> pushed) {
        long runs = outputRuns(recipe, patternOutputs);
        if (runs == 0 || pushed.isEmpty() || pushed.size() > SCRATCH_SLOTS)
            return 0;
        ConfigInventory test = SCRATCH.get();
        test.clear();
        int slot = 0;
        for (var entry : pushed.entrySet())
            test.setStack(slot++, new GenericStack(entry.getKey(), entry.getValue()));
        long[] taken = recipe.take(new FusionRecipe.Input(test), runs);
        if (taken == null)
            return 0;
        // nothing pushed may be left over
        int i = 0;
        for (var entry : pushed.entrySet())
            if (taken[i++] < entry.getValue())
                return 0;
        return runs;
    }

    /** The recipes that amounts like these cover alone; the ones with more materials first. */
    public static List<RecipeHolder<FusionRecipe>> covered(Level level, Map<AEKey, Long> have) {
        List<RecipeHolder<FusionRecipe>> found = new ArrayList<>();
        for (var holder : RecipeHolder.allOf(level.getRecipeManager().getAllRecipesFor(Recipes.FUSION.get())))
            if (most(holder.value(), have, 1) > 0)
                found.add(holder);
        found.sort(Comparator.<RecipeHolder<FusionRecipe>>comparingInt(h -> -h.value().ingredients().size() - h.value().keys().size())
                .thenComparing(h -> h.id().toString()));
        return found;
    }

    /** The reactions, up to {@code limit}, that these amounts cover alone. */
    public static long most(FusionRecipe recipe, Map<AEKey, Long> have, long limit) {
        if (have.size() > SCRATCH_SLOTS || recipe.ingredients().isEmpty() && recipe.keys().isEmpty())
            return 0;
        // a reaction uses up something, so there are no more of them than things
        long things = 0;
        for (long amount : have.values())
            things = amount > Long.MAX_VALUE - things ? Long.MAX_VALUE : things + amount;
        var input = layOut(have);
        long low = 0, high = Math.min(limit, things);
        if (high <= 0 || recipe.take(input, 1) == null)
            return 0;
        while (low < high) {
            long mid = low + (high - low + 1) / 2;
            if (recipe.take(input, mid) != null)
                low = mid;
            else
                high = mid - 1;
        }
        return low;
    }

    /** Of these amounts, what so many reactions (as many as {@link #most} says) use up. */
    public static Map<AEKey, Long> usedUp(FusionRecipe recipe, Map<AEKey, Long> have, long runs) {
        long[] taken = recipe.take(layOut(have), runs);
        Map<AEKey, Long> used = new LinkedHashMap<>();
        int i = 0;
        for (AEKey key : have.keySet()) {
            long amount = taken == null ? 0 : taken[i++];
            if (amount > 0)
                used.put(key, amount);
        }
        return used;
    }

    private static FusionRecipe.Input layOut(Map<AEKey, Long> have) {
        ConfigInventory slots = SCRATCH.get();
        slots.clear();
        int slot = 0;
        for (var entry : have.entrySet())
            slots.setStack(slot++, new GenericStack(entry.getKey(), entry.getValue()));
        return new FusionRecipe.Input(slots);
    }
}
