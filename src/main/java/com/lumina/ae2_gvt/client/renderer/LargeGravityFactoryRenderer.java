package com.lumina.ae2_gvt.client.renderer;

import java.util.Random;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.lumina.ae2_gvt.client.HoleRenderTypes;
import com.lumina.ae2_gvt.factory.LargeGravityFactory;
import com.lumina.ae2_gvt.factory.LargeGravityFactoryBlock;
import com.lumina.ae2_gvt.factory.LargeGravityFactoryBlockEntity;
import com.lumina.ae2_gvt.hole.GravityHole;
import com.lumina.lmb.client.ClientStructures;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The black hole in a complete large gravity factory: the world's hole ({@code client.HoleRenderer}) at the
 * same size, with an amber accretion disc, and matter spiralling in while the machine works. Drawn as a block
 * entity, before the translucent blocks, so the windows are laid over it. The background is not bent: that
 * would warp the machine around the hole.
 */
public final class LargeGravityFactoryRenderer implements BlockEntityRenderer<LargeGravityFactoryBlockEntity> {
    private static final int LATS = 16, LONS = 22, DISC_SEGMENTS = 48;
    /** In hole radii; hole_body.fsh has the disc's as AMBER_IN and AMBER_OUT. */
    private static final float RINGS = 2.4f, DISC_IN = 1.25f, DISC_OUT = 3.03f;
    /** How far the disc leans, in degrees: to the machine's right, and towards its front. */
    private static final float LEAN = 14f, LEAN_TURN = -56.5f;

    private static final int PARTICLES = 26;
    /** Ticks a particle takes to fall in. */
    private static final double FALL_TICKS = 80;
    /** Each particle and the two fading ones behind it: how far back in its fall, and how opaque. */
    private static final double[][] TRAIL = {{0, 1}, {0.018, 0.6}, {0.036, 0.3}};
    /** Per particle: the angle it starts at, its start within the fall, and its height over the disc. */
    private static final double[][] SEEDS = new double[PARTICLES][];

    static {
        Random random = new Random(3);
        for (int i = 0; i < PARTICLES; i++)
            SEEDS[i] = new double[] {random.nextDouble() * 2 * Math.PI, (i + random.nextDouble() * 0.6) / PARTICLES, (random.nextDouble() - 0.5) * 0.25};
    }

    @Override
    public void render(LargeGravityFactoryBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        // a guide's scene has no formed structures
        if (be.getLevel() == null || be.getLevel() != Minecraft.getInstance().level || !ClientStructures.isFormed(be.getBlockPos().asLong()))
            return;
        Vec3 hole = LargeGravityFactory.hole(be.getBlockState());
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        poseStack.pushPose();
        poseStack.translate(hole.x, hole.y, hole.z);
        PoseStack.Pose pose = poseStack.last();
        float r = GravityHole.RADIUS;

        // the ball first: a shader without blending of its own turns blending off when the draw before it had some, and
        // the ball does not mind where the rings would come out solid (seen in 1.20.1)
        sphere(buffers.getBuffer(HoleRenderTypes.BODY), pose, r);

        VertexConsumer rings = buffers.getBuffer(HoleRenderTypes.LENS_FLAT);
        for (int[] k : new int[][] {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}})
            vertex(rings, pose, facing(right, up, k[0] * RINGS * r, k[1] * RINGS * r), k[0] * RINGS, k[1] * RINGS, 255, 0, 255, up);

        Quaternionf tilt = new Quaternionf()
                .rotateY((float) Math.toRadians(LEAN_TURN - be.getBlockState().getValue(LargeGravityFactoryBlock.FACING).toYRot()))
                .rotateZ((float) Math.toRadians(-LEAN))
                .rotateY((float) Math.toRadians(-LEAN_TURN));
        VertexConsumer glow = buffers.getBuffer(HoleRenderTypes.DISC);
        disc(glow, pose, r, tilt);
        if (be.getBlockState().getValue(LargeGravityFactoryBlock.WORKING))
            particles(glow, pose, r, tilt, right, up, (be.getLevel().getGameTime() + partialTick) / FALL_TICKS);
        poseStack.popPose();
    }

    private static void sphere(VertexConsumer vc, PoseStack.Pose pose, float r) {
        for (int i = 0; i < LATS; i++) {
            for (int j = 0; j < LONS; j++) {
                // counter-clockwise seen from outside
                sphereVertex(vc, pose, r, i, j);
                sphereVertex(vc, pose, r, i, j + 1);
                sphereVertex(vc, pose, r, i + 1, j + 1);
                sphereVertex(vc, pose, r, i + 1, j);
            }
        }
    }

    private static void sphereVertex(VertexConsumer vc, PoseStack.Pose pose, float r, int i, int j) {
        double theta = Math.PI * i / LATS, phi = 2 * Math.PI * j / LONS;
        Vector3f out = new Vector3f((float) (Math.sin(theta) * Math.cos(phi)), (float) Math.cos(theta), (float) (Math.sin(theta) * Math.sin(phi)));
        vertex(vc, pose, new Vector3f(out).mul(r), 0, 0, 0, 0, 255, out);
    }

    /** Flat annulus in the tilted plane; UV0 = position in that plane, in hole radii. */
    private static void disc(VertexConsumer vc, PoseStack.Pose pose, float r, Quaternionf tilt) {
        Vector3f n = tilt.transform(new Vector3f(0, 1, 0));
        for (int s = 0; s < DISC_SEGMENTS; s++) {
            double a0 = 2 * Math.PI * s / DISC_SEGMENTS, a1 = 2 * Math.PI * (s + 1) / DISC_SEGMENTS;
            double[][] corners = {{DISC_IN, a0}, {DISC_OUT, a0}, {DISC_OUT, a1}, {DISC_IN, a1}};
            for (double[] k : corners) {
                float u = (float) (k[0] * Math.cos(k[1])), v = (float) (k[0] * Math.sin(k[1]));
                vertex(vc, pose, tilt.transform(new Vector3f(u * r, 0, v * r)), u, v, 255, 255, 255, n);
            }
        }
    }

    /** Small squares falling in, faster and turning more the closer they get; UV0.x = how pale. */
    private static void particles(VertexConsumer vc, PoseStack.Pose pose, float r, Quaternionf tilt, Vector3f right, Vector3f up, double falls) {
        for (double[] seed : SEEDS) {
            double now = (seed[1] + falls) % 1;
            for (double[] trail : TRAIL) {
                double e = now - trail[0];
                if (e < 0) continue;   // it has only just appeared
                double distance = 1.2 * Math.pow(1 - e, 0.75) + DISC_IN * r * 0.75 * e * e;
                double angle = seed[0] - (2.2 * e + 5.5 * e * e * e);
                Vector3f at = tilt.transform(new Vector3f((float) (distance * Math.cos(angle)), (float) (seed[2] * (1 - e)), (float) (distance * Math.sin(angle))));
                boolean head = trail[0] == 0;
                float half = head ? 0.034f : 0.027f;
                for (int[] k : new int[][] {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}})
                    vertex(vc, pose, facing(right, up, k[0] * half, k[1] * half).add(at), head && e > 0.55 ? 1 : 0, 0, 0, 255, (int) (trail[1] * 255), up);
            }
        }
    }

    /** A point in the plane that faces the camera. */
    private static Vector3f facing(Vector3f right, Vector3f up, float x, float y) {
        return new Vector3f(right).mul(x).add(new Vector3f(up).mul(y));
    }

    /** Colour as hole_body.vsh and hole_lens.vsh read it: green = disc (or the rings alone), blue = amber. */
    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Vector3f p, float u, float v, int disc, int amber, int alpha, Vector3f n) {
        // the shader wants the normal in view space, and in 1.20.1 the camera's turn is in the pose, not in the model-view matrix
        Vector3f normal = pose.normal().transform(new Vector3f(n));
        vc.vertex(pose.pose(), p.x, p.y, p.z).color(0, disc, amber, alpha).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(normal.x, normal.y, normal.z).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(LargeGravityFactoryBlockEntity be) {
        return true;
    }

    /** The render box the block entity reports (1.20.1 asks the block entity itself). */
    public static AABB renderBox(LargeGravityFactoryBlockEntity be) {
        Vec3 c = Vec3.atLowerCornerOf(be.getBlockPos()).add(LargeGravityFactory.hole(be.getBlockState()));
        return new AABB(c, c).inflate(1.5).minmax(new AABB(be.getBlockPos()));
    }
}
