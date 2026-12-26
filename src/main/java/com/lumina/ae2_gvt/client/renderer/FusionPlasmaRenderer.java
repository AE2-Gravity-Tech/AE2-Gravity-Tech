package com.lumina.ae2_gvt.client.renderer;

import org.joml.Vector3f;

import com.lumina.ae2_gvt.blockentities.FusionControllerBlockEntity;
import com.lumina.ae2_gvt.blocks.FusionController;
import com.lumina.ae2_gvt.client.FusionPlasmaRenderTypes;
import com.lumina.ae2_gvt.config.ClientConfig;
import com.lumina.ae2_gvt.structure.FusionTowerShape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws what floats between the fusion generator's towers while it is formed: a star whose colour follows its temperature, and
 * the three rings that hold it. The star is all the shader's work (fusion_plasma.fsh), on one square through its middle that
 * faces the camera: what stands in front of the middle hides it, what is behind is seen through its light.
 */
public class FusionPlasmaRenderer implements BlockEntityRenderer<FusionControllerBlockEntity> {
    /** The star's radius, and how far its light reaches in star radii (REACH in fusion_plasma.fsh). */
    private static final float RADIUS = 5.06f, CORONA = 1.95f;
    /** The star's middle over the controller's block. */
    private static final Vec3 CENTRE = new Vec3(0.5, FusionTowerShape.STAR_Y - FusionTowerShape.CTRL_Y, 0.5);
    /** Seen from much farther than the usual 64 blocks: the tower is 59 high. */
    private static final int VIEW_DISTANCE = 256;

    /** The rings: to the middle of their band, half its thickness and height, the half height of the light in it, and their lean. */
    private static final float RING = 9.35f, THICK = 0.225f, HIGH = 0.41f, GLOW = 0.155f, LEAN = 0.62f;
    private static final int RINGS = 3, SEGMENTS = 72;
    /** Radians a second that the rings wander round. */
    private static final double DRIFT = 0.12;
    private static final Vector3f SUN = new Vector3f(0.55f, 0.75f, 0.35f).normalize();
    private static final int STEEL = 0xE0E6ED, LIGHT = 0x82E8FF;
    /** A ring's cross section, from one edge to the next: {from r, from y, to r, to y, normal r, normal y, lit}. */
    private static final float[][] SECTION = section();

    private static float[][] section() {
        float[][] s = new float[8][];
        for (int side = 0; side < 2; side++) {
            float out = side == 0 ? 1 : -1, r = RING + out * THICK;
            s[side * 3] = new float[] {r, -HIGH, r, -GLOW, out, 0, 0};
            s[side * 3 + 1] = new float[] {r, -GLOW, r, GLOW, out, 0, 1};
            s[side * 3 + 2] = new float[] {r, GLOW, r, HIGH, out, 0, 0};
            s[6 + side] = new float[] {RING - THICK, out * HIGH, RING + THICK, out * HIGH, 0, out, 0};
        }
        return s;
    }

    /** Exaggerated temperature colours (Kelvin, rgb): red -> orange -> yellow -> white -> blue -> violet. */
    private static final double[][] PATH = {
            {1500, 200, 30, 10}, {3000, 255, 90, 20}, {5000, 255, 190, 60}, {8000, 255, 245, 210},
            {12000, 150, 220, 255}, {20000, 60, 120, 255}, {40000, 110, 50, 255}, {80000, 170, 40, 255}};

    @Override
    public void render(FusionControllerBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (!be.getBlockState().getValue(FusionController.FORMED) || !ClientConfig.FUSION_EFFECTS.get())
            return;
        int rgb = colour(be.temperature());
        double time = be.getLevel() == null ? 0 : (be.getLevel().getGameTime() + partialTick) / 20.0;
        poseStack.pushPose();
        poseStack.translate(CENTRE.x, CENTRE.y, CENTRE.z);
        PoseStack.Pose pose = poseStack.last();
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .subtract(Vec3.atLowerCornerOf(be.getBlockPos()).add(CENTRE)).scale(1 / RADIUS);
        VertexConsumer solid = buffers.getBuffer(FusionPlasmaRenderTypes.SOLID);
        star(pose, solid, rgb, 255, eye);
        for (int i = 0; i < RINGS; i++)
            ring(pose, solid, rgb, 2 * Math.PI * i / RINGS + time * DRIFT);
        star(pose, buffers.getBuffer(FusionPlasmaRenderTypes.CORONA), rgb, 128, eye);
        poseStack.popPose();
    }

    /** The square the shader draws the star on; {@code eye} is the camera from the star's middle, in star radii. */
    private static void star(PoseStack.Pose pose, VertexConsumer vc, int rgb, int layer, Vec3 eye) {
        double far = eye.length();
        // what the light's sphere covers in the plane through the middle; from close by or inside, more than fits on the screen
        double half = far > CORONA * 1.05 ? Math.min(6, CORONA * far / Math.sqrt(far * far - CORONA * CORONA) * 1.01) : 6;
        Vec3 forward = eye.scale(-1 / Math.max(far, 1e-4));
        Vec3 right = forward.cross(Math.abs(forward.y) < 0.99 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize(), up = right.cross(forward);
        int x = pack(-forward.x), y = pack(-forward.y), z = pack(-forward.z), distance = pack(Math.sqrt(Math.min(far / 64, 1)));
        for (int[] k : new int[][] {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) {
            Vec3 p = right.scale(k[0] * half * RADIUS).add(up.scale(k[1] * half * RADIUS));
            vc.vertex(pose.pose(), (float) p.x, (float) p.y, (float) p.z)
                    .color(rgb >> 16 & 0xff, rgb >> 8 & 0xff, rgb & 0xff, layer)
                    .uv((float) (k[0] * half), (float) (k[1] * half))
                    .overlayCoords(x, y)
                    .uv2(z, distance)
                    .normal(0, 1, 0)
                    .endVertex();
        }
    }

    /** -1..1 as the signed 16 bits a vertex holds. */
    private static int pack(double v) {
        return (int) Math.round(v * 32767) & 0xffff;
    }

    /** A steel band with a line of light round its inner and outer side, lit warm by the star from inside. */
    private static void ring(PoseStack.Pose pose, VertexConsumer vc, int star, double turn) {
        Vector3f axis = new Vector3f((float) (Math.sin(LEAN) * Math.cos(turn)), (float) Math.cos(LEAN), (float) (Math.sin(LEAN) * Math.sin(turn)));
        Vector3f a = new Vector3f(axis).cross(0, 0, 1).normalize(), b = new Vector3f(axis).cross(a);
        Vector3f[] out = new Vector3f[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) {
            double at = 2 * Math.PI * i / SEGMENTS;
            out[i] = new Vector3f(a).mul((float) Math.cos(at)).add(new Vector3f(b).mul((float) Math.sin(at)));
        }
        for (float[] s : SECTION)
            for (int i = 0; i < SEGMENTS; i++) {
                int from = shade(s, out[i], axis, star), to = shade(s, out[i + 1], axis, star);
                point(pose, vc, out[i], axis, s[0], s[1], from);
                point(pose, vc, out[i + 1], axis, s[0], s[1], to);
                point(pose, vc, out[i + 1], axis, s[2], s[3], to);
                point(pose, vc, out[i], axis, s[2], s[3], from);
            }
    }

    private static int shade(float[] s, Vector3f out, Vector3f axis, int star) {
        if (s[6] > 0) return LIGHT;
        float day = 0.40f + 0.55f * Math.max(0, s[4] * out.dot(SUN) + s[5] * axis.dot(SUN)), warm = s[4] < 0 ? 0.3f : 0;
        int rgb = 0;
        for (int shift = 16; shift >= 0; shift -= 8)
            rgb |= Math.min(255, Math.round((STEEL >> shift & 0xff) * day + (star >> shift & 0xff) * warm)) << shift;
        return rgb;
    }

    private static void point(PoseStack.Pose pose, VertexConsumer vc, Vector3f out, Vector3f axis, float r, float y, int rgb) {
        vc.vertex(pose.pose(), out.x * r + axis.x * y, out.y * r + axis.y * y, out.z * r + axis.z * y)
                .color(rgb >> 16 & 0xff, rgb >> 8 & 0xff, rgb & 0xff, 0)
                .uv(0, 0)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0, 1, 0)
                    .endVertex();
    }

    /** The star's colour for a temperature, along {@link #PATH} on a log scale. */
    public static int colour(double kelvin) {
        double k = Math.max(PATH[0][0], Math.min(PATH[PATH.length - 1][0], kelvin));
        for (int i = 0; i < PATH.length - 1; i++) {
            double[] a = PATH[i], b = PATH[i + 1];
            if (k <= b[0]) {
                double t = (Math.log(k) - Math.log(a[0])) / (Math.log(b[0]) - Math.log(a[0]));
                int r = (int) Math.round(a[1] + (b[1] - a[1]) * t);
                int g = (int) Math.round(a[2] + (b[2] - a[2]) * t);
                int bl = (int) Math.round(a[3] + (b[3] - a[3]) * t);
                return (r << 16) | (g << 8) | bl;
            }
        }
        double[] last = PATH[PATH.length - 1];
        return ((int) last[1] << 16) | ((int) last[2] << 8) | (int) last[3];
    }

    @Override
    public boolean shouldRenderOffScreen(FusionControllerBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    /** The render box the block entity reports (1.20.1 asks the block entity itself). */
    public static AABB renderBox(FusionControllerBlockEntity be) {
        return AABB.ofSize(Vec3.atLowerCornerOf(be.getBlockPos()).add(CENTRE), 20, 20, 20).minmax(new AABB(be.getBlockPos()));
    }
}
