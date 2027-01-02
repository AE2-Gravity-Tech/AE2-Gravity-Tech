package com.lumina.ae2_gvt;

import com.lumina.ae2_gvt.access.Access;
import com.lumina.ae2_gvt.annihilation.Aftermath;
import com.lumina.ae2_gvt.annihilation.Blast;
import com.lumina.ae2_gvt.armor.Armor;
import com.lumina.ae2_gvt.assembly.Assemblies;
import com.lumina.ae2_gvt.elevator.Elevator;
import com.lumina.ae2_gvt.factory.Factory;
import com.lumina.ae2_gvt.factory.FactoryRecipes;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.factory.KindRecipes;
import com.lumina.ae2_gvt.factory.LargeFactory;
import com.lumina.ae2_gvt.fusion.FusionController;
import com.lumina.ae2_gvt.graviton.Collector;
import com.lumina.ae2_gvt.graviton.Collider;
import com.lumina.ae2_gvt.hole.Detector;
import com.lumina.ae2_gvt.hole.Hole;
import com.lumina.ae2_gvt.hole.HoleRecipes;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.hub.HubStructure;
import com.lumina.ae2_gvt.material.Materials;
import com.lumina.ae2_gvt.power.Generator;
import com.lumina.ae2_gvt.quantum.Quantum;
import com.lumina.ae2_gvt.building.Builder;
import com.lumina.ae2_gvt.building.PartPlaces;
import com.lumina.ae2_gvt.recipe.RecipePages;
import com.lumina.ae2_gvt.rift.Rift;
import com.lumina.ae2_gvt.storage.Storage;
import com.lumina.ae2_gvt.terminal.PatternTerminal;
import com.lumina.bridge.ModContent;
import com.lumina.bridge.Platform;
import com.lumina.bridge.content.Registrar;
import com.lumina.lmb.world.Multiblocks;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.network.Twinstar;

/** The mod itself, the same for every Minecraft. */
public final class GravityTech implements ModContent {
    public static final String ID = "ae2_gvt";

    @Override
    public void register(Registrar registrar) {
        Tabs.register(registrar);
        registrar.held(new PartPlaces());
        registrar.beside(new com.lumina.ae2_gvt.hub.BesideScreens());
        Hub.register(registrar);
        Materials.register(registrar);
        Materials.looks(registrar);
        Hole.register(registrar);
        Detector.register(registrar);
        Blast.register(registrar);
        Rift.register(registrar);
        Access.register(registrar);
        PatternTerminal.register(registrar);
        Gravitons.register(registrar);
        Factory.register(registrar);
        Assemblies.register(registrar);
        LargeFactory.register(registrar);
        Generator.register(registrar);
        FusionController.register(registrar);
        Collector.register(registrar);
        Collider.register(registrar);
        Elevator.register(registrar);
        Storage.register(registrar);
        Armor.register(registrar);
        RecipePages.register(registrar);
        registrar.recipes(com.lumina.ae2_gvt.building.StructurePages.PAGE);
        Builder.register(registrar);
        registrar.videoPage("gui.ae2_gvt.video", LookPage::new);
        registrar.grown("gravity", "antigravity", "paradox");
        Quantum.register(registrar);
        com.lumina.ae2_gvt.tools.Tools.register(registrar);
    }

    @Override
    public void start(Platform platform) {
        Settings.start(platform);
        Options.start(platform);
        Started.start(platform);
        com.lumina.bridge.network.Ordering.set(com.lumina.ae2_gvt.hub.HubPanel::order);
        Hub.items = platform.items();
        Access.items = platform.items();
        Multiblocks.start(platform.structures());
        Storage.start(platform);
        Quantum.start(platform);
        Builder.start(platform);
        HubStructure.register();
        LargeFactory.start();
        FusionController.start();
        Collider.start();
        Elevator.start(platform);
        HoleRecipes.start(platform);
        Detector.start(platform);
        FactoryRecipes.start(platform);
        KindRecipes.start(platform);
        Rift.start(platform);
        Aftermath.start(platform.structures());
        com.lumina.ae2_gvt.tools.Tools.start(platform);
        Twinstar.start(platform);
        platform.log("Minecraft " + platform.minecraft() + ", AE2 " + platform.ae2() + ": the engine counts to "
                + Amount.of(Long.MAX_VALUE).add(Amount.ONE));
    }
}
