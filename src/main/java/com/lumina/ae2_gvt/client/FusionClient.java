package com.lumina.ae2_gvt.client;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.blockentities.BlockEntities;
import com.lumina.ae2_gvt.client.renderer.FusionPlasmaRenderer;
import com.lumina.ae2_gvt.client.screen.FusionControllerScreen;

import appeng.init.client.InitScreens;
import com.lumina.ae2_gvt.menus.Menus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Hooks the fusion plasma's shaders, its renderer and the controller GUI up on the client. */
@EventBusSubscriber(modid = AE2GravityTech.MODID, value = Dist.CLIENT)
public final class FusionClient {
    private FusionClient() {
    }

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        InitScreens.register(event, Menus.FUSION_CONTROLLER.get(), FusionControllerScreen::new, "/screens/fusion_controller.json");
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlockEntities.FUSION_CONTROLLER.get(), context -> LateEffects.wrap(new FusionPlasmaRenderer()));
        event.registerBlockEntityRenderer(BlockEntities.LARGE_GRAVITY_FACTORY.get(),
                context -> LateEffects.wrap(new com.lumina.ae2_gvt.client.renderer.LargeGravityFactoryRenderer()));
        event.registerBlockEntityRenderer(BlockEntities.GRAVITON_COLLIDER.get(),
                context -> LateEffects.overGlass(new com.lumina.ae2_gvt.client.renderer.GravitonColliderRenderer()));
        // a hole where the world's drawing does not run (a guide's scene)
        event.registerBlockEntityRenderer(com.lumina.ae2_gvt.hole.GravityHole.BLOCK_ENTITY.get(),
                context -> new com.lumina.ae2_gvt.client.renderer.SimpleHoleRenderer());
    }
}
