package com.lumina.ae2_gvt.client.renderer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.joml.Vector3f;

import com.lumina.ae2_gvt.client.ColliderRenderTypes;
import com.lumina.ae2_gvt.collider.ColliderBeams;
import com.lumina.ae2_gvt.collider.GravitonColliderBlock;
import com.lumina.ae2_gvt.collider.GravitonColliderBlockEntity;
import com.lumina.ae2_gvt.config.ClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The graviton collider at work: what {@link ColliderBeams} says, as squares that face the camera. Drawn after the
 * translucent blocks ({@link com.lumina.ae2_gvt.client.LateEffects#overGlass}), so the ring's glass does not cover it.
 */
public final class GravitonColliderRenderer implements BlockEntityRenderer<GravitonColliderBlockEntity> {
    /** From the controller to the ring's middle. */
    private static final int BACK = 7;
    private static final int VIEW_DISTANCE = 128;
    private static final int[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

    private record Sprite(Vec3 at, double distance, float radius, int kind, int rgb, int alpha) {
    }

    @Override
    public void render(GravitonColliderBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null)
            return;
        double now = be.getLevel().getGameTime() + partialTick;
        double strength = be.strength(now);
        if (strength <= 0 || !ClientConfig.COLLIDER_EFFECTS.get())
            return;
        Direction front = be.getBlockState().getValue(GravitonColliderBlock.FACING), right = front.getCounterClockWise();
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f across = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vec3 middle = middle(be);
        poseStack.pushPose();
        poseStack.translate(middle.x, middle.y, middle.z);
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffers.getBuffer(ColliderRenderTypes.GLOW);
        Vec3 eye = camera.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()).add(middle));
        List<Sprite> sprites = new ArrayList<>();
        ColliderBeams.draw(now, be.products(), strength, (x, y, z, radius, kind, rgb, alpha) -> {
            Vec3 at = new Vec3(x * right.getStepX() + z * front.getStepX(), y, x * right.getStepZ() + z * front.getStepZ());
            sprites.add(new Sprite(at, at.distanceToSqr(eye), (float) radius, kind, rgb, strengthOf(alpha)));
        });
        // the far ones first: a dark ball covers what is behind it
        sprites.sort(Comparator.comparingDouble(Sprite::distance).reversed());
        for (Sprite s : sprites)
            for (int[] k : CORNERS) {
                Vector3f at = new Vector3f(across).mul(k[0] * s.radius).add(new Vector3f(up).mul(k[1] * s.radius))
                        .add((float) s.at.x, (float) s.at.y, (float) s.at.z);
                vc.vertex(pose.pose(), at.x, at.y, at.z).color(s.rgb >> 16 & 0xff, s.rgb >> 8 & 0xff, s.rgb & 0xff, s.alpha)
                        .uv(k[0], k[1]).overlayCoords(s.kind, 0).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            }
        poseStack.popPose();
    }

    private static int strengthOf(double alpha) {
        return (int) Math.round(255 * Math.max(0, Math.min(1, alpha)));
    }

    /** The ring's middle, from the controller's corner. */
    private static Vec3 middle(GravitonColliderBlockEntity be) {
        Direction front = be.getBlockState().getValue(GravitonColliderBlock.FACING);
        return new Vec3(0.5 - front.getStepX() * BACK, 0.5, 0.5 - front.getStepZ() * BACK);
    }

    @Override
    public boolean shouldRenderOffScreen(GravitonColliderBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    /** The render box the block entity reports (1.20.1 asks the block entity itself). */
    public static AABB renderBox(GravitonColliderBlockEntity be) {
        return AABB.ofSize(Vec3.atLowerCornerOf(be.getBlockPos()).add(middle(be)), 16, 14, 16);
    }
}
