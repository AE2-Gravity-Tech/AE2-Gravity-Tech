package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Registrar;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The pattern assembly and the stock assembly, and the machines they work for. To let a structure use them: allow both in one of its roles, register
 * here what it can make, and let its controller work on the {@link Assembly#orders} of those it finds in itself.
 */
public final class Assemblies {
    public static final String PATTERN = GravityTech.ID + ":pattern_assembly", STOCK = GravityTech.ID + ":stock_assembly";
    /** By the id of the structure. */
    private static final Map<String, AssemblyRecipes> MACHINES = new LinkedHashMap<>();

    private Assemblies() {
    }

    public static void register(Registrar registrar) {
        registrar.block(block("pattern_assembly").withMachine(PatternAssembly::new));
        registrar.block(block("stock_assembly").withMachine(StockAssembly::new));
        registrar.screen(PatternAssemblyPanel.SCREEN);
        registrar.screen(StockAssemblyPanel.SCREEN);
    }

    private static BlockSpec block(String id) {
        return BlockSpec.of(id, GravityTech.ID, BlockSpec.Material.METAL, 2.2f, 11).standingIn(id + "_overlay");
    }

    /** While the game starts. {@code structure}: its id. */
    public static void serve(String structure, AssemblyRecipes recipes) {
        MACHINES.put(structure, recipes);
    }

    static @Nullable AssemblyRecipes of(String structure) {
        return MACHINES.get(structure);
    }

    static Collection<AssemblyRecipes> all() {
        return MACHINES.values();
    }

    /** Is another one after any recipes changed. */
    static List<Object> version() {
        List<Object> out = new ArrayList<>();
        for (AssemblyRecipes machine : MACHINES.values())
            out.add(System.identityHashCode(machine.version()));
        return out;
    }

    static @Nullable AssemblyRecipe find(String id) {
        for (AssemblyRecipes machine : MACHINES.values()) {
            AssemblyRecipe found = machine.find(id);
            if (found != null)
                return found;
        }
        return null;
    }
}
