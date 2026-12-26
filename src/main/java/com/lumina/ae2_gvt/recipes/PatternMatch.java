package com.lumina.ae2_gvt.recipes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.util.ConfigInventory;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;

/**
 * Whether what a pattern provider hands over is some number of runs of a factory recipe. A pattern the
 * player multiplied (×64 of everything) is 64 runs of the same recipe as the plain one.
 */
public final class PatternMatch {
    /** per recipe manager (a reload makes a new one): the recipes that make a pattern's outputs */
    private static final Map<RecipeManager, Map<List<GenericStack>, List<RecipeHolder<GravityProcessingRecipe>>>> CACHE =
            new WeakHashMap<>();
    /** the things being checked, laid out as input slots; kept, not made anew for every push */
    private static final int SCRATCH_SLOTS = 64;
    private static final ThreadLocal<ConfigInventory> SCRATCH = ThreadLocal.withInitial(() -> {
        ConfigInventory slots = slots(SCRATCH_SLOTS);
        for (AEKeyType type : AEKeyTypes.getAll())
            slots.setCapacity(type, Long.MAX_VALUE);
        return slots;
    });

    private PatternMatch() {
    }

    /**
     * The recipes that make what the pattern says (the factory's own first, then borrowed ones): all recipes
     * are looked through once for each different output list, not at every push.
     */
    public static synchronized List<RecipeHolder<GravityProcessingRecipe>> candidates(Level level, List<GenericStack> outputs) {
        return CACHE.computeIfAbsent(level.getRecipeManager(), m -> new HashMap<>())
                .computeIfAbsent(List.copyOf(outputs), wanted -> {
                    List<RecipeHolder<GravityProcessingRecipe>> found = new ArrayList<>();
                    for (var list : List.of(BorrowedRecipes.own(level), BorrowedRecipes.of(level)))
                        for (var holder : list)
                            if (outputRuns(holder.value(), wanted) > 0)
                                found.add(holder);
                    return found;
                });
    }

    /** The runs of the recipe that make exactly those outputs (by-products may be left out), or 0. */
    static long outputRuns(GravityProcessingRecipe recipe, List<GenericStack> patternOutputs) {
        Map<AEKey, Long> made = new LinkedHashMap<>();
        for (GenericStack out : recipe.outputs())
            made.merge(out.what(), out.amount(), Long::sum);
        Map<AEKey, Long> wanted = new LinkedHashMap<>();
        for (GenericStack out : patternOutputs)
            wanted.merge(out.what(), out.amount(), Long::sum);
        if (wanted.isEmpty())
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

    /** The amounts by key; the same key in several places is added up. */
    public static Map<AEKey, Long> sum(KeyCounter[] counters) {
        Map<AEKey, Long> all = new LinkedHashMap<>();
        for (KeyCounter counter : counters)
            for (var entry : counter)
                if (entry.getLongValue() > 0)
                    all.merge(entry.getKey(), entry.getLongValue(), Long::sum);
        return all;
    }

    /**
     * The runs of the recipe that make what the pattern says out of exactly what was pushed, or 0 if it is
     * not this recipe. The pattern may leave by-products out. A catalyst may be pushed along (it stays in
     * the machine); one that is not pushed has to be among {@code present} already.
     */
    public static long runs(GravityProcessingRecipe recipe, List<GenericStack> patternOutputs,
                            Map<AEKey, Long> pushed, ConfigInventory present) {
        long runs = outputRuns(recipe, patternOutputs);
        if (runs == 0 || pushed.isEmpty() || pushed.size() + recipe.catalysts().size() > SCRATCH_SLOTS)
            return 0;

        long[] taken = recipe.take(layOut(recipe, pushed, present), runs);
        if (taken == null)
            return 0;
        // the costs of the recipe (lightning, data streams) come with the pattern or are in the machine already; a recipe that
        // lacks them would be taken for a pattern of the same materials that has none, and then wait for ever
        for (GenericStack cost : recipe.networkCosts()) {
            long have = pushed.getOrDefault(cost.what(), 0L);
            for (int s = 0; s < present.size(); s++)
                if (cost.what().equals(present.getKey(s)))
                    have += present.getAmount(s);
            if (!RecipeAmounts.fits(cost.amount(), runs) || have < cost.amount() * runs)
                return 0;
        }
        // nothing pushed may be left over, except catalysts and the recipe's network costs (lightning, data streams: the
        // factory uses those up from its own inputs, so a pattern carries them, and take() does not count them)
        int i = 0;
        for (var entry : pushed.entrySet()) {
            if (taken[i++] < entry.getValue()
                    && !(entry.getKey() instanceof AEItemKey item
                    && recipe.catalysts().stream().anyMatch(c -> c.test(item.toStack())))
                    && recipe.networkCosts().stream().noneMatch(cost -> cost.what().equals(entry.getKey())))
                return 0;
        }
        return runs;
    }

    /** Of what was pushed, what those runs (as many as {@link #runs} says) use up; the rest are catalysts, to be given back. */
    public static Map<AEKey, Long> usedUp(GravityProcessingRecipe recipe, Map<AEKey, Long> pushed, ConfigInventory present, long runs) {
        long[] taken = recipe.take(layOut(recipe, pushed, present), runs);
        Map<AEKey, Long> used = new LinkedHashMap<>();
        int i = 0;
        for (AEKey key : pushed.keySet()) {
            long amount = taken == null ? 0 : taken[i++];
            if (amount > 0)
                used.put(key, amount);
        }
        for (GenericStack cost : recipe.networkCosts())
            if (pushed.containsKey(cost.what()))
                used.merge(cost.what(), cost.amount() * runs, Long::sum);
        return used;
    }

    private static GravityProcessingRecipe.Input layOut(GravityProcessingRecipe recipe, Map<AEKey, Long> pushed, ConfigInventory present) {
        // the pushed things, then what is in the machine that can serve as a catalyst
        ConfigInventory test = SCRATCH.get();
        test.clear();
        int slot = 0;
        for (var entry : pushed.entrySet())
            test.setStack(slot++, new GenericStack(entry.getKey(), entry.getValue()));
        for (var catalyst : recipe.catalysts()) {
            for (int i = 0; i < present.size(); i++)
                if (present.getKey(i) instanceof AEItemKey item && catalyst.test(item.toStack())) {
                    test.setStack(slot++, new GenericStack(item, 1));
                    break;
                }
        }
        return new GravityProcessingRecipe.Input(test);
    }

    /** The recipes that amounts like these cover alone, catalysts and network costs too; the ones with more materials first. */
    public static List<RecipeHolder<GravityProcessingRecipe>> covered(Level level, Map<AEKey, Long> have) {
        List<RecipeHolder<GravityProcessingRecipe>> found = new ArrayList<>();
        if (have.size() > SCRATCH_SLOTS)
            return found;
        ConfigInventory slots = layOut(have);
        for (var list : List.of(BorrowedRecipes.own(level), BorrowedRecipes.of(level)))
            for (var holder : list)
                if (most(holder.value(), slots, have, 1) > 0)
                    found.add(holder);
        return found;
    }

    /** The runs, up to {@code limit}, that these amounts cover alone. */
    public static long most(GravityProcessingRecipe recipe, Map<AEKey, Long> have, long limit) {
        return have.size() > SCRATCH_SLOTS ? 0 : most(recipe, layOut(have), have, limit);
    }

    private static long most(GravityProcessingRecipe recipe, ConfigInventory slots, Map<AEKey, Long> have, long limit) {
        // a run uses up something, so there are no more runs than things; and no more than can be counted
        long each = 1, things = 0;
        for (var ingredient : recipe.ingredients())
            each = Math.max(each, ingredient.count());
        for (var ingredient : recipe.fluidIngredients())
            each = Math.max(each, ingredient.amount());
        for (GenericStack cost : recipe.networkCosts())
            each = Math.max(each, cost.amount());
        for (long amount : have.values())
            things = amount > Long.MAX_VALUE - things ? Long.MAX_VALUE : things + amount;
        if (recipe.ingredients().isEmpty() && recipe.fluidIngredients().isEmpty())
            return 0;
        long high = Math.min(Math.min(limit, things), Long.MAX_VALUE / each);
        var input = new GravityProcessingRecipe.Input(slots);
        if (high <= 0 || !covers(recipe, input, have, 1))
            return 0;
        long low = 1;
        while (low < high) {
            long mid = low + (high - low + 1) / 2;
            if (covers(recipe, input, have, mid))
                low = mid;
            else
                high = mid - 1;
        }
        return low;
    }

    private static boolean covers(GravityProcessingRecipe recipe, GravityProcessingRecipe.Input input, Map<AEKey, Long> have, long runs) {
        long[] taken = recipe.take(input, runs);
        if (taken == null)
            return false;
        for (GenericStack cost : recipe.networkCosts()) {
            long left = have.getOrDefault(cost.what(), 0L);
            for (int i = 0; i < taken.length; i++)
                if (cost.what().equals(input.slots().getKey(i)))
                    left -= taken[i];
            if (left < cost.amount() * runs)
                return false;
        }
        return true;
    }

    /** What a run needs of these: the things it uses up, and its catalysts. */
    public static Set<AEKey> uses(GravityProcessingRecipe recipe, Map<AEKey, Long> have) {
        Set<AEKey> keys = new HashSet<>(usedUp(recipe, have, slots(1), 1).keySet());
        for (AEKey key : have.keySet())
            if (key instanceof AEItemKey item && recipe.catalysts().stream().anyMatch(c -> c.test(item.toStack())))
                keys.add(key);
        return keys;
    }

    /** Whether the recipe has any use for it. */
    public static boolean takes(GravityProcessingRecipe recipe, AEKey key) {
        if (key instanceof AEItemKey item) {
            var stack = item.toStack();
            if (recipe.ingredients().stream().anyMatch(in -> in.ingredient().test(stack)) || recipe.catalysts().stream().anyMatch(c -> c.test(stack)))
                return true;
        } else if (key instanceof AEFluidKey fluid && recipe.fluidIngredients().stream().anyMatch(in -> in.ingredient().test(fluid.toStack(1)))) {
            return true;
        }
        return recipe.networkCosts().stream().anyMatch(cost -> cost.what().equals(key));
    }

    private static ConfigInventory layOut(Map<AEKey, Long> have) {
        ConfigInventory slots = SCRATCH.get();
        slots.clear();
        int slot = 0;
        for (var entry : have.entrySet())
            slots.setStack(slot++, new GenericStack(entry.getKey(), entry.getValue()));
        return slots;
    }

    /** Plain slots without a limit worth the name. */
    public static ConfigInventory slots(int size) {
        return ConfigInventory.storage(size).allowOverstacking(true).build();
    }
}
