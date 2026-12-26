package com.lumina.ae2_gvt.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

/**
 * Render types for the fusion tower's star, shader {@code ae2_gvt:fusion_plasma} ({@link ClientShaders}): what is solid (the
 * star's disc and the rings), and the light round the star, laid over the picture without hiding what comes after.
 */
public final class FusionPlasmaRenderTypes extends ShardBase {
    /** Light on light never gets past white: s + d * (1 - s). */
    private static final RenderStateShard.TransparencyStateShard SCREEN = new RenderStateShard.TransparencyStateShard("ae2_gvt_screen", () -> {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR);
    }, () -> {
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    });
    public static final RenderType SOLID = type("ae2_gvt_fusion_plasma", RenderStateShard.NO_TRANSPARENCY, RenderStateShard.COLOR_DEPTH_WRITE);
    public static final RenderType CORONA = type("ae2_gvt_fusion_corona", SCREEN, RenderStateShard.COLOR_WRITE);

    private FusionPlasmaRenderTypes() {
    }

    private static RenderType type(String name, RenderStateShard.TransparencyStateShard transparency, RenderStateShard.WriteMaskStateShard write) {
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 16, false,
                transparency != RenderStateShard.NO_TRANSPARENCY, RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(() -> ClientShaders.fusionPlasma))
                        .setTransparencyState(transparency)
                        .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(write)
                        .setCullState(RenderStateShard.NO_CULL)
                        .createCompositeState(false));
    }
}
