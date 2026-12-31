package com.lumina.ae2_gvt.graviton;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.Options;
import com.lumina.ae2_gvt.assembly.AssemblyRecipe;
import com.lumina.ae2_gvt.assembly.OrderMachine;
import com.lumina.ae2_gvt.assembly.OrderPanel;
import com.lumina.ae2_gvt.factory.FactoryRecipe;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.factory.KindRecipes;
import com.lumina.ae2_gvt.hub.EffectsButton;
import com.lumina.bridge.Face;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.screen.ScreenSpec;

/** The graviton collider's controller: gravitons and antigravitons out of crystal dust, singularities and energy. */
public final class Collider extends OrderMachine {
    static final KindRecipes<FactoryRecipe> RECIPES = new KindRecipes<>("graviton_collider", (file, recipe) -> recipe, recipe -> recipe);
    public static final ScreenSpec SCREEN = OrderPanel.screen("graviton_collider", "multiblock.ae2_gvt.graviton_collider", "gui.ae2_gvt.collider.connect",
            new EffectsButton(Options::collider, Options::collider));

    /** The kinds it makes, or made last, as bits. */
    private int products;
    private boolean working;

    private Collider(Site site) {
        super(site, Ring.ID, RECIPES, 1);
    }

    public static void register(Registrar registrar) {
        registrar.block(BlockSpec.of("graviton_collider", GravityTech.ID, BlockSpec.Material.METAL, 2.2f, 11).turned(BlockSpec.Turn.FRONT).seeThrough().withWorkingLook()
                .withEffect(ColliderEffect.SPEC).withMachine(Collider::new));
        registrar.screen(SCREEN);
        registrar.command("gvt collider build", Ring.BUILD);
    }

    /** Once the game's structures are there. */
    public static void start() {
        Ring.register();
    }

    public static java.util.List<FactoryRecipe> all() {
        return RECIPES.all();
    }

    @Override
    protected Run run(AssemblyRecipe recipe) {
        FactoryRecipe r = (FactoryRecipe) recipe;
        return new Run(r.time(), r.energy());
    }

    @Override
    protected void looks(boolean now) {
        super.looks(now);
        int kinds = 0;
        for (Stack made : making())
            kinds |= made.key().equals(Gravitons.graviton()) ? Beams.GRAVITON : made.key().equals(Gravitons.antigraviton()) ? Beams.ANTIGRAVITON : 0;
        if (kinds == 0)
            kinds = products;
        if (now == working && kinds == products)
            return;
        site.shows(ColliderEffect.told(kinds, now, now == working ? 0 : site.world().getGameTime()));
        working = now;
        products = kinds;
    }

    @Override
    public boolean used(Player player, Face face) {
        if (com.lumina.ae2_gvt.building.Projection.asked(player, site.world(), site.pos()))
            return true;
        player.open(SCREEN, site);
        return true;
    }
}
