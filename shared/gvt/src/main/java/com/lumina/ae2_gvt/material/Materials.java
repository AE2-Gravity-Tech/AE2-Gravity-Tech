package com.lumina.ae2_gvt.material;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.BlockSpec.Loot;
import com.lumina.bridge.content.BlockSpec.Material;
import com.lumina.bridge.content.BlockSpec.Shape;
import com.lumina.bridge.content.ItemSpec;
import com.lumina.bridge.content.Registrar;

import java.util.List;

/** What the machines are made of: three crystals, each with what comes of it, and the frames, casings and glass to build with. */
public final class Materials {
    /** The tab of what to build with. */
    public static final String BUILDING = GravityTech.ID + ".building_blocks";
    public static final List<String> CRYSTALS = List.of("gravity", "antigravity", "paradox");
    private static final int[] LIGHT = {8, 12, 15};
    /** A crystal's buds from the smallest on, the grown one last; how high and how far from the edges, in sixteenths. */
    private static final int[] HEIGHT = {3, 4, 5, 7}, MARGIN = {4, 3, 3, 3};
    /** What windows look as in complete structures that light them; there is no such block. */
    public static final String LIT_WINDOW = "antigravity_window_lit";
    private static final String CASING = "_machine_casing", STEPS = "antigravity_machine_casing_stairs", SLAB = "antigravity_machine_casing_slab";

    private Materials() {
    }

    public static String full(String id) {
        return GravityTech.ID + ":" + id;
    }

    /** By how far it has grown: 0 to 3. */
    static String bud(String crystal, int age) {
        return age == 3 ? crystal + "_cluster" : List.of("small_", "medium_", "large_").get(age) + crystal + "_bud";
    }

    public static void register(Registrar registrar) {
        for (int i = 0; i < CRYSTALS.size(); i++) {
            String crystal = CRYSTALS.get(i);
            for (String form : List.of("_crystal", "_dust", "_circuit", "_processor", "_alloy_dust", "_alloy_ingot"))
                item(registrar, crystal + form);
            registrar.block(BlockSpec.of(crystal + "_block", GravityTech.ID, Material.STONE, 3f, 5f).withTool().withLight(LIGHT[i]).withJoinedLook(crystal + "_block_joined", 1));
            for (int age = 0; age < 4; age++)
                registrar.block(BlockSpec.of(bud(crystal, age), GravityTech.ID, Material.CRYSTAL, 1.5f, 1.5f).withTool().asBud(HEIGHT[age], MARGIN[age])
                        .giving(age == 3 ? new Loot(full(crystal + "_crystal"), true, true) : new Loot(full(crystal + "_dust"), true, false)));
        }
        for (Budding tier : Budding.values())
            registrar.block(BlockSpec.of(tier.id(), GravityTech.ID, Material.CRYSTAL, 3f, 5f).withTool().growing(tier).giving(tier.loot()));
        registrar.item(new ItemSpec("paradox_crystal_seed", GravityTech.ID, 64, new Seed()));
        for (String id : List.of("anti_singularity", "chaos_matter", "paradox_alloy_plate", "paradox_quantum_entangled_singularity"))
            item(registrar, id);
        for (String id : List.of("blank_unit", "black_hole_core", "white_hole_core"))
            registrar.block(metal(id, GravityTech.ID).seeThrough());    // the black one is not to be seen in a large factory

        for (String crystal : CRYSTALS)
            if (crystal.equals("antigravity")) {        // with its stairs and slabs, which are of one surface with it
                registrar.block(metal(crystal + CASING, BUILDING).alwaysJoined(crystal + CASING + "_joined", full(STEPS), full(SLAB)));
                registrar.block(metal(STEPS, BUILDING).shaped(Shape.STAIRS).alwaysJoined(crystal + CASING + "_joined", full(crystal + CASING), full(SLAB)));
                registrar.block(metal(SLAB, BUILDING).shaped(Shape.SLAB).alwaysJoined(crystal + CASING + "_joined", full(crystal + CASING), full(STEPS)));
            } else {
                registrar.block(metal(crystal + CASING, BUILDING).alwaysJoined(crystal + CASING + "_joined"));
            }
        for (String crystal : CRYSTALS) {
            registrar.block(metal(crystal + "_frame", BUILDING).seeThrough());
            registrar.block(BlockSpec.of(crystal + "_window", BUILDING, Material.GLASS, 1.5f, 11f).withLight(15).seeThrough().alwaysJoined(crystal + "_window_joined"));
        }
    }

    public static void looks(Registrar registrar) {
        registrar.look(BlockSpec.of(LIT_WINDOW, null, Material.GLASS, 0, 0).alwaysJoined(LIT_WINDOW));
    }

    private static void item(Registrar registrar, String id) {
        registrar.item(new ItemSpec(id, GravityTech.ID, 64, null));
    }

    private static BlockSpec metal(String id, String tab) {
        return BlockSpec.of(id, tab, Material.METAL, 2.2f, 11f);
    }
}
