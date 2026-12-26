package com.lumina.ae2_gvt.factory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class CircuitsTest {
    private static Circuits.Recipe recipe(String id, String... materials) {
        // "a|b": either
        return new Circuits.Recipe(id, Arrays.stream(materials).map(m -> Set.<Object>of((Object[]) m.split("\\|"))).toList(), Set.of(id));
    }

    @Test
    void sameMaterialsOrSomeOfAnothersNeedOne() {
        var numbers = Circuits.number(List.of(recipe("probe", "ingot", "processor"), recipe("core", "processor", "ingot"),
                recipe("ingot", "dust"), recipe("window", "dust", "glass"), recipe("alone", "star")), new HashMap<>());
        assertEquals(Set.of("probe", "core", "ingot", "window"), numbers.keySet());
        assertNotEquals(numbers.get("probe"), numbers.get("core"));
        assertNotEquals(numbers.get("ingot"), numbers.get("window"));
    }

    @Test
    void sharingOnlySomeNeedsNone() {
        assertEquals(Map.of(), Circuits.number(List.of(recipe("logic", "silicon", "gold"), recipe("engineering", "silicon", "diamond")), new HashMap<>()));
    }

    @Test
    void tagsCountByWhatIsInThem() {
        assertEquals(Set.of("a", "b"), Circuits.number(List.of(recipe("a", "iron|gold"), recipe("b", "gold", "coal")), new HashMap<>()).keySet());
    }

    @Test
    void twoWaysToTheSameNeedNone() {
        var one = new Circuits.Recipe("one", List.of(Set.of("dust")), Set.of("ingot"));
        var two = new Circuits.Recipe("two", List.of(Set.of("dust"), Set.of("coal")), Set.of("ingot"));
        assertEquals(Map.of(), Circuits.number(List.of(one, two), new HashMap<>()));
    }

    @Test
    void numbersStayWhenRecipesAreAdded() {
        Map<String, Integer> known = new HashMap<>();
        var before = Circuits.number(List.of(recipe("m", "dust"), recipe("n", "dust")), known);
        var after = Circuits.number(List.of(recipe("a", "dust"), recipe("m", "dust"), recipe("n", "dust")), known);
        assertEquals(before.get("m"), after.get("m"));
        assertEquals(before.get("n"), after.get("n"));
        assertEquals(3, Set.copyOf(after.values()).size());
    }

    @Test
    void whatCannotBeMadeIsLeftOut() {
        var never = new Circuits.Recipe("never", List.of(Set.of("dust"), Set.of()), Set.of("x"));
        assertEquals(Map.of(), Circuits.number(List.of(never, recipe("ingot", "dust")), new HashMap<>()));
    }
}
