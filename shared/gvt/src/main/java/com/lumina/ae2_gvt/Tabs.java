package com.lumina.ae2_gvt;

import com.lumina.ae2_gvt.material.Materials;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.TabSpec;

import java.util.ArrayList;
import java.util.List;

/** The three tabs of the creative inventory: the mod's things, what to build with, and the parts of large structures. */
public final class Tabs {
    private static final List<String> SIZES = List.of("1k", "4k", "16k", "64k", "256k", "1m", "4m", "16m", "64m", "256m");
    /** So many of the smaller universal cells go by another name. */
    private static final int SMALL_CELLS = 5;

    private Tabs() {
    }

    public static void register(Registrar registrar) {
        registrar.tab(new TabSpec(GravityTech.ID, "gravity_crystal", main()));
        registrar.tab(new TabSpec(Materials.BUILDING, "antigravity_machine_casing", building()));
        registrar.tab(new TabSpec("lumina_multiblock", "builder", List.of("builder", "twin_star_hub", "fusion_controller", "space_elevator", "large_gravity_factory", "graviton_collider", "hub_port",
                "energy_port", "pattern_assembly", "stock_assembly")));
    }

    private static List<String> main() {
        List<String> out = new ArrayList<>(List.of("anti_singularity", "paradox_quantum_entangled_singularity", "gravity_wave_detector", "annihilation_tnt", "gravity_processing_factory",
                "crystal_generator", "graviton_generator", "accretion_generator", "gravity_constrainer", "black_hole_core", "white_hole_core", "blank_unit"));
        for (String tier : List.of("singular", "imaginary", "paradox", "planck"))
            out.addAll(List.of(tier + "_crafting_unit", tier + "_computing_unit"));
        out.addAll(List.of("twin_star_pattern_terminal", "wireless_twin_star_pattern_terminal", "machine_access_interface", "machine_access_block", "machine_link_tool", "quantum_controller"));
        for (String size : SIZES)
            out.add("graviton_cell_component_" + size);
        out.add("graviton_cell_housing");
        for (String size : SIZES)
            out.add("graviton_storage_cell_" + size);
        out.add("infinite_graviton_storage_cell");
        for (String size : SIZES)
            out.add("universal_cell_component_" + size);
        out.add("universal_cell_housing");
        for (String size : SIZES)
            out.add((SIZES.indexOf(size) < SMALL_CELLS ? "fe_storage_cell_" : "universal_storage_cell_") + size);
        out.addAll(List.of("black_hole_storage_cell", "white_hole_energy_cell", "graviton_collector"));
        for (String crystal : Materials.CRYSTALS) {
            for (String form : List.of("_crystal", "_dust", "_circuit", "_processor", "_alloy_dust", "_alloy_ingot", "_block"))
                out.add(crystal + form);
            out.addAll(List.of("small_" + crystal + "_bud", "medium_" + crystal + "_bud", "large_" + crystal + "_bud", crystal + "_cluster"));
        }
        out.addAll(List.of("paradox_alloy_plate", "almost_flawless_budding_paradox", "flawed_budding_paradox", "chipped_budding_paradox", "damaged_budding_paradox", "paradox_crystal_seed"));
        for (String crystal : Materials.CRYSTALS)       // only where another mod grows them
            out.addAll(List.of(crystal + "_growth_seed", "pure_" + crystal + "_crystal"));
        out.add("chaos_matter");
        for (String crystal : Materials.CRYSTALS)
            out.add(crystal + "_mining_probe");
        out.addAll(List.of("black_hole", "white_hole", "antigravity_helmet", "antigravity_chestplate", "antigravity_leggings", "antigravity_boots", "armor_module_base", "propulsion_core", "life_core",
                "impact_core", "sensor_core", "network_core"));
        return out;     // the armour's modules come after these, as they are not listed
    }

    private static List<String> building() {
        List<String> out = new ArrayList<>();
        for (String form : List.of("_block", "_frame"))
            for (String crystal : Materials.CRYSTALS)
                out.add(crystal + form);
        for (String crystal : Materials.CRYSTALS)
            out.add(crystal + "_machine_casing");
        out.addAll(List.of("antigravity_machine_casing_stairs", "antigravity_machine_casing_slab"));
        for (String crystal : Materials.CRYSTALS)
            out.add(crystal + "_window");
        out.addAll(List.of("machine_frame", "structure_frame", "hub_helix_black", "hub_helix_white", "hub_pillar", "hub_ring"));
        return out;
    }
}
