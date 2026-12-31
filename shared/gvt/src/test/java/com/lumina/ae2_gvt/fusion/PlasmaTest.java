package com.lumina.ae2_gvt.fusion;

import com.lumina.ae2_gvt.factory.FactoryRecipe;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlasmaTest {
    private static Reaction reaction(int kelvin, double power) {
        return new Reaction(new FactoryRecipe("", List.of(), List.of(), List.of(), 40, 0, 0, 0), kelvin, power);
    }

    @Test
    void settlesWhereItIsSet() {
        assertEquals(27_000_000, Plasma.burntFor(15_000));
        assertEquals(15_000, Plasma.settles(27_000_000), 1e-6);
        double kelvin = Plasma.ambient();
        for (int i = 0; i < 2000; i++)
            kelvin = Plasma.next(kelvin, 15_000);
        assertEquals(15_000, kelvin, "all the way, or a reaction that needs just that never starts");
    }

    @Test
    void givesMoreForMoreReactionsUpToALimit() {
        long burnt = Plasma.burntFor(15_000);
        assertEquals(burnt * 3 / 2, Plasma.given(burnt, 1, reaction(15_000, 1.5)));
        assertEquals(burnt * 2, Plasma.given(burnt, 2, reaction(15_000, 1.5)));
        assertEquals(burnt * 6, Plasma.given(burnt, 1_000_000, reaction(15_000, 1.5)), "four times one and a half");
        assertEquals(0, Plasma.given(burnt, 5, reaction(15_000, 0)), "one that only costs");
    }

    @Test
    void coloursGoFromRedToViolet() {
        assertEquals(0xC81E0A, Plasma.colour(0));
        assertEquals(0x96DCFF, Plasma.colour(12_000));
        assertEquals(0xAA28FF, Plasma.colour(5e9));
    }

    @Test
    void theTowerIsTheSameFromAllSides() {
        int cells = 0;
        for (int y = 0; y < TowerShape.H; y++)
            for (int z = -TowerShape.R; z <= TowerShape.R; z++)
                for (int x = -TowerShape.R; x <= TowerShape.R; x++) {
                    int role = TowerShape.role(x, y, z);
                    cells += role == 0 ? 0 : 1;
                    if (role < TowerShape.STAIRS)
                        assertEquals(role, TowerShape.role(-z, y, x));
                    else
                        assertTrue(TowerShape.role(-z, y, x) >= TowerShape.STAIRS);
                }
        assertTrue(cells > 4000, "blocks: " + cells);
    }
}
