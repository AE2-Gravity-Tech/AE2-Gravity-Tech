package com.maixr.ae2_gvt.lgate.client;

import java.util.List;
import java.util.OptionalDouble;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Draws X-ray glowing wireframes over the missing blocks for ten seconds. */
@EventBusSubscriber(value = Dist.CLIENT, modid = AE2GravityTech.MODID)
public final class LGateHighlightClient {
    private static final long DURATION_MS = 10_000L;
    private static volatile List<BlockPos> positions = List.of();
    private static volatile long expiresAt;

    private static final RenderType HIGHLIGHT = RenderType.create("ae2_gvt_lgate_missing",
            DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getRendertypeLinesShader))
                    .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.empty()))
                    .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));

    private LGateHighlightClient() {
    }

    public static void show(List<BlockPos> cells) {
        positions = List.copyOf(cells);
        expiresAt = Util.getMillis() + DURATION_MS;
    }

    @SubscribeEvent
    static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES)
            return;
        List<BlockPos> cells = positions;
        if (cells.isEmpty())
            return;
        if (Util.getMillis() > expiresAt) {
            positions = List.of();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null)
            return;
        Camera camera = event.getCamera();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.getPosition().x, -camera.getPosition().y, -camera.getPosition().z);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(HIGHLIGHT);
        float pulse = 0.75f + 0.25f * (float) Math.sin((Util.getMillis() % 1200L) / 1200.0 * Math.PI * 2.0);
        float alpha = 0.55f + 0.4f * pulse;
        for (BlockPos pos : cells)
            LevelRenderer.renderLineBox(pose, consumer, new AABB(pos).inflate(0.002), 1.0f, 0.72f, 0.18f, alpha);
        buffers.endBatch(HIGHLIGHT);
        pose.popPose();
    }
}
