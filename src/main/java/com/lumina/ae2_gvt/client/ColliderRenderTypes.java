package com.lumina.ae2_gvt.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

/** Render type of the graviton collider's sprites, shader {@code ae2_gvt:collider_glow} ({@link ClientShaders}). */
public final class ColliderRenderTypes extends ShardBase {
    /** Light added, and what is under a ball's body covered. */
    private static final RenderStateShard.TransparencyStateShard LIGHT = new RenderStateShard.TransparencyStateShard("ae2_gvt_light", () -> {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
    }, () -> {
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    });
    public static final RenderType GLOW = RenderType.create("ae2_gvt_collider_glow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 16,
            false, false, RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> ClientShaders.colliderGlow))
                    .setTransparencyState(LIGHT)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));

    private ColliderRenderTypes() {
    }
}
