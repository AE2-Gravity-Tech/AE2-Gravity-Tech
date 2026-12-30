package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.key.Key;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which recipes need a circuit, and their numbers. Two recipes can be mixed up if the materials of one are all of the other's, or are left when some of the
 * other's are taken away: each such pair gets different numbers. Recipes that nothing can be mixed up with get none, and ones that have nothing to do with
 * each other may share a number.
 */
final class Circuits {
    private Circuits() {
    }

    /** Id to number, of those that need one. */
    static Map<String, Integer> number(List<FactoryRecipe> recipes) {
        Map<String, Set<String>> mixedUp = new HashMap<>();
        for (FactoryRecipe one : recipes)
            for (FactoryRecipe other : recipes)
                // two ways to make the same are no question of what to make
                if (one != other && !results(one).equals(results(other)) && within(one, other)) {
                    mixedUp.computeIfAbsent(one.id(), k -> new HashSet<>()).add(other.id());
                    mixedUp.computeIfAbsent(other.id(), k -> new HashSet<>()).add(one.id());
                }
        List<String> order = new ArrayList<>(mixedUp.keySet());
        order.sort(null);
        Map<String, Integer> numbers = new HashMap<>();
        for (String id : order) {
            Set<Integer> taken = new HashSet<>();
            for (String other : mixedUp.get(id))
                if (numbers.containsKey(other))
                    taken.add(numbers.get(other));
            int number = 1;
            while (taken.contains(number))
                number++;
            numbers.put(id, number);
        }
        return numbers;
    }

    private static Set<Key> results(FactoryRecipe r) {
        Set<Key> out = new HashSet<>();
        r.outputs().forEach(stack -> out.add(stack.key()));
        return out;
    }

    /** With what the other takes this one could run too. */
    private static boolean within(FactoryRecipe one, FactoryRecipe other) {
        List<FactoryRecipe.Part> its = new ArrayList<>(other.inputs());
        its.addAll(other.catalysts());
        List<FactoryRecipe.Part> mine = new ArrayList<>(one.inputs());
        mine.addAll(one.catalysts());
        return mine.stream().allMatch(m -> its.stream().anyMatch(i -> mayBeOne(m.name, i.name)));
    }

    private static boolean mayBeOne(String one, String other) {
        return one.equals(other) || isOf(one, other) || isOf(other, one);
    }

    private static boolean isOf(String item, String group) {
        Key key = item.startsWith("#") || !group.startsWith("#") ? null : Hub.items.named(item);
        return key != null && Hub.items.matches(key, group);
    }
}
