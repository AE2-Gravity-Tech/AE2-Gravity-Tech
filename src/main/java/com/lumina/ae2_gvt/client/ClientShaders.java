package com.lumina.ae2_gvt.client;

import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.io.IOException;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;

import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;

/**
 * The mod's core shaders (assets/ae2_gvt/shaders/core/*.json + .vsh/.fsh), all on the entity vertex
 * format. Loaded with the resources; the render types read them through suppliers, so a reload
 * swaps them in place.
 */
@Mod.EventBusSubscriber(modid = AE2GravityTech.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientShaders {
    static ShaderInstance holeLens, holeBody, holeRipple, fusionPlasma, collectorLens, colliderGlow, spaceRift, starfieldSky, starfieldBake;

    private ClientShaders() {
    }



    private static ResourceLocation id(String name) {
        return new ResourceLocation(AE2GravityTech.MODID, name);
    }

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) throws IOException {
        var provider = event.getResourceProvider();
        event.registerShader(new ShaderInstance(provider, id("hole_lens"), DefaultVertexFormat.NEW_ENTITY), s -> holeLens = s);
        event.registerShader(new ShaderInstance(provider, id("hole_body"), DefaultVertexFormat.NEW_ENTITY), s -> holeBody = s);
        event.registerShader(new ShaderInstance(provider, id("hole_ripple"), DefaultVertexFormat.NEW_ENTITY), s -> holeRipple = s);
        event.registerShader(new ShaderInstance(provider, id("space_rift"), DefaultVertexFormat.NEW_ENTITY), s -> spaceRift = s);
        event.registerShader(new ShaderInstance(provider, id("starfield_sky"), DefaultVertexFormat.NEW_ENTITY), s -> starfieldSky = s);
        event.registerShader(new ShaderInstance(provider, id("starfield_bake"), DefaultVertexFormat.NEW_ENTITY), s -> starfieldBake = s);
        event.registerShader(new ShaderInstance(provider, id("fusion_plasma"), DefaultVertexFormat.NEW_ENTITY), s -> fusionPlasma = s);
        event.registerShader(new ShaderInstance(provider, id("collector_lens"), DefaultVertexFormat.NEW_ENTITY), s -> collectorLens = s);
        event.registerShader(new ShaderInstance(provider, id("collider_glow"), DefaultVertexFormat.NEW_ENTITY), s -> colliderGlow = s);
    }
}
