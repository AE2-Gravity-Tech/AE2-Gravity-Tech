package com.lumina.ae2_gvt.recipes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * Gives the extra costs of a factory recipe (lightning) the amount the recipe needs, when a processing pattern
 * for it is encoded. A recipe viewer's pattern transfer cannot carry that amount: AE2 Lightning Tech's JEI converter turns
 * every lightning into an amount of 1. Nothing else about the pattern is changed, and only for inputs that are a cost of a
 * factory recipe that makes exactly the pattern's outputs from the pattern's materials.
 */
public final class PatternCosts {
    /** A machine holding nothing: the pattern has to carry everything itself. */
    private static final appeng.util.ConfigInventory NOTHING_HELD = appeng.util.ConfigInventory.configStacks(null, 1, () -> {
    }, true);

    private PatternCosts() {
    }

    private static void log(String message, Object... args) {
        if (com.lumina.twinstar.service.EngineLog.enabled())
            com.lumina.twinstar.Twinstar.LOGGER.info("[雙星] 樣板額外消耗：" + message, args);
    }

    /** The inputs with those costs set to what the recipe needs for the runs the pattern's outputs say, or the same list when none. */
    public static List<GenericStack> fixed(List<GenericStack> inputs, List<GenericStack> outputs) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || inputs == null || outputs == null)
            return inputs;
        var level = server.overworld();
        List<GenericStack> wanted = outputs.stream().filter(s -> s != null).toList();
        var candidates = PatternMatch.candidates(level, wanted);
        log("pattern outputs {} inputs {}: {} recipe(s) make exactly the outputs", wanted, inputs, candidates.size());
        for (var holder : candidates) {
            GravityProcessingRecipe recipe = holder.value();
            if (recipe.networkCosts().isEmpty()) {
                log("{}: no extra costs, skipped", holder.id());
                continue;
            }
            long runs = PatternMatch.outputRuns(recipe, wanted);
            if (recipe.networkCosts().stream().anyMatch(cost -> !RecipeAmounts.fits(cost.amount(), runs)))
                continue;
            Map<AEKey, Long> need = new LinkedHashMap<>();
            for (GenericStack cost : recipe.networkCosts())
                need.merge(cost.what(), cost.amount() * runs, Long::sum);
            // this recipe only when the pattern carries its costs (any amount) and nothing the recipe does not use
            Map<AEKey, Long> pushed = new LinkedHashMap<>();
            for (GenericStack in : inputs)
                if (in == null)
                    continue;
                else if (need.containsKey(in.what()))
                    pushed.put(in.what(), need.get(in.what()));      // in two slots it is still paid once
                else
                    pushed.merge(in.what(), in.amount(), Long::sum);
            if (!need.keySet().stream().allMatch(pushed::containsKey)) {
                log("{}: pattern lacks a cost {} (has {})", holder.id(), need.keySet(), pushed.keySet());
                continue;
            }
            long matched = PatternMatch.runs(recipe, wanted, pushed, NOTHING_HELD);
            if (matched <= 0) {
                log("{}: materials do not match (pushed {}, runs of outputs {})", holder.id(), pushed, runs);
                continue;
            }
            log("{}: costs set to {}", holder.id(), need);
            List<GenericStack> result = new ArrayList<>(inputs.size());
            boolean changed = false;
            Set<AEKey> carried = new HashSet<>();
            for (GenericStack in : inputs) {
                if (in == null || !need.containsKey(in.what())) {
                    result.add(in);
                    continue;
                }
                // the first slot of a cost carries all of it; any further slot of the same one is emptied
                GenericStack carry = carried.add(in.what()) ? new GenericStack(in.what(), need.get(in.what())) : null;
                changed |= !in.equals(carry);
                result.add(carry);
            }
            return changed ? result : inputs;
        }
        return inputs;
    }
}
