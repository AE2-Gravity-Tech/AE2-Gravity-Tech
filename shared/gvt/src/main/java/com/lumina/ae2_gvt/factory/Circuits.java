package com.lumina.ae2_gvt.factory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which recipes need a circuit, and their numbers. Two recipes can be mixed up if the materials of one are all of the other's, or
 * are left when some of the other's are taken away: each such pair gets different numbers. Recipes that nothing can be mixed up
 * with get none, and ones that have nothing to do with each other may share a number.
 */
final class Circuits {
    private Circuits() {
    }

    /** By recipes. */
    static Map<String, Integer> number(List<FactoryRecipe> recipes, Map<String, Integer> known) {
        List<Recipe> all = new ArrayList<>();
        for (FactoryRecipe r : recipes) {
            List<Set<Object>> materials = new ArrayList<>();
            r.inputs().forEach(part -> materials.add(new HashSet<>(part.options())));
            r.catalysts().forEach(part -> materials.add(new HashSet<>(part.options())));
            Set<Object> results = new HashSet<>();
            r.outputs().forEach(out -> results.add(out.key()));
            all.add(new Recipe(r.id(), materials, results));
        }
        return numbers(all, known);
    }

    /** {@code materials}: for each, everything that can serve as it. */
    record Recipe(String id, List<Set<Object>> materials, Set<Object> results) {
        /** With what the other takes this one could run too. */
        private boolean within(Recipe other) {
            return materials.stream().allMatch(mine -> other.materials.stream().anyMatch(its -> !Collections.disjoint(mine, its)));
        }
    }

    /**
     * Id → number of those that need one. {@code known} are the numbers given before: they are kept, so that a stock assembly does
     * not turn to another recipe when mods are added, and the new ones are added to them.
     */
    static Map<String, Integer> numbers(List<Recipe> recipes, Map<String, Integer> known) {
        Map<Object, List<Recipe>> taking = new HashMap<>();
        for (Recipe recipe : recipes) {
            Set<Object> all = new HashSet<>();
            recipe.materials.forEach(all::addAll);
            all.forEach(thing -> taking.computeIfAbsent(thing, k -> new ArrayList<>()).add(recipe));
        }
        Map<String, Set<String>> mixedUp = new HashMap<>();
        for (Recipe recipe : recipes) {
            // no materials, or one that does not exist: it never runs
            if (recipe.materials.isEmpty() || recipe.materials.stream().anyMatch(Set::isEmpty))
                continue;
            Set<Recipe> others = new HashSet<>();
            for (Object thing : recipe.materials.get(0))
                others.addAll(taking.get(thing));
            for (Recipe other : others) {
                // two ways to make the same are no question of what to make
                if (other.id.equals(recipe.id) || other.results.equals(recipe.results) || other.materials.stream().anyMatch(Set::isEmpty)
                        || !recipe.within(other))
                    continue;
                mixedUp.computeIfAbsent(recipe.id, k -> new HashSet<>()).add(other.id);
                mixedUp.computeIfAbsent(other.id, k -> new HashSet<>()).add(recipe.id);
            }
        }
        // the old ones first; then our own before those of other mods, whose ids are "ae2_gvt:/borrowed/…"
        List<String> order = new ArrayList<>(mixedUp.keySet());
        order.sort(Comparator.<String, Boolean>comparing(id -> !known.containsKey(id)).thenComparing(id -> id.contains(":/"))
                .thenComparing(Comparator.naturalOrder()));
        Map<String, Integer> numbers = new HashMap<>();
        for (String id : order) {
            Set<Integer> taken = new HashSet<>();
            for (String other : mixedUp.get(id))
                if (numbers.containsKey(other))
                    taken.add(numbers.get(other));
            int number = known.getOrDefault(id, 1);
            if (taken.contains(number))
                for (number = 1; taken.contains(number); )
                    number++;
            numbers.put(id, number);
        }
        known.putAll(numbers);
        return numbers;
    }
}
