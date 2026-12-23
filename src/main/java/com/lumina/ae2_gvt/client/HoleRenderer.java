package com.lumina.ae2_gvt.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.lumina.ae2_gvt.hole.GravityHole;
import com.lumina.ae2_gvt.hole.GravityHoleBlock;
import com.lumina.ae2_gvt.hole.GravityHoleBlockEntity;
import com.maixr.ae2_gvt.hole.HoleVariant;
import com.maixr.ae2_gvt.hole.StellarHoleBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import com.lumina.ae2_gvt.AE2GravityTech;

/**
 * Draws every black / white hole block near the camera (in the middle of its cell), after the world (translucent particles) so the
 * lensing has the finished scene to bend:
 * <ol>
 *   <li>copy the frame so far ({@link SceneSnapshot}) - again for every hole, far to near, so a
 *       nearer hole bends the farther ones</li>
 *   <li>lens panel: the world behind each hole redrawn bent round it - an Einstein ring for the
 *       black hole, the opposite (light pushed out, a shrunken view) for the white hole</li>
 *   <li>the hole: a starfield sphere (inverted for the white hole)</li>
 *   <li>the accretion disc, tilted per hole: matter glowing as it spirals in, or dark matter
 *       thrown out (opposite spin)</li>
 *   <li>its small gravitational-wave ripple ({@link HoleRipples}), over another copy</li>
 * </ol>
 * Then the big ripples of holes blown up.
 * Vertex colour flags (red = white hole, green = disc/flat-panel layer, blue = palette variant)
 * and UV0 (position in hole radii) carry the per-vertex data to the shaders. The blue Astral Rift
 * and green L-Gate columns share this exact pipeline; {@link HoleVariant} supplies their disc radii,
 * disc tilt and ripple period, while the shaders hold their palettes.
 */
@EventBusSubscriber(modid = AE2GravityTech.MODID, value = Dist.CLIENT)
public final class HoleRenderer {
    /** Lens panel half-size, in hole radii. Disc radii live in {@link HoleVariant}. */
    static final float LENS = 7f;
    /** By the client's hole detail (low, medium, high): how far a hole is drawn, and the mesh of its body and disc. */
    private static final double[] RANGES = {48, 72, 96};
    private static final int[] LAT_STEPS = {10, 16, 24}, LON_STEPS = {14, 22, 32}, DISC_STEPS = {24, 40, 64};
    /**
     * Beyond these distances (blocks) the effects are left out, since the warp of a far hole is a few pixels: past LENS_RANGES the
     * background is no longer bent (the rings are still laid over the scene), past RIPPLE_RANGE there is no small ripple.
     */
    private static final double[] LENS_RANGES = {0, 40, 64};
    private static final double RIPPLE_RANGE = 32;
    /** The panel of the rings alone is drawn this many blocks nearer than the hole's centre. */
    private static final float FLAT_FORWARD = 2.5f;
    private static double range = RANGES[2];
    private static int LATS = 24, LONS = 32, DISC_SEGMENTS = 64;

    private HoleRenderer() {
    }

    @SubscribeEvent
    static void afterParticles(RenderLevelStageEvent event) {
        if (LevelPass.isDue(event))
            LevelPass.run(event, () -> draw(event));
    }

    private static void draw(RenderLevelStageEvent event) {
        if (!LevelPass.isDue(event)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        int detail = com.lumina.ae2_gvt.config.ClientConfig.HOLE_DETAIL.get();
        range = RANGES[detail];
        LATS = LAT_STEPS[detail];
        LONS = LON_STEPS[detail];
        DISC_SEGMENTS = DISC_STEPS[detail];
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        List<GravityHoleBlockEntity> holes = new ArrayList<>();
        for (GravityHoleBlockEntity hole : GravityHoleBlockEntity.CLIENT_HOLES) {
            if (hole.getLevel() == mc.level && !hole.isRemoved() && centre(hole).distanceToSqr(cam) < range * range) {
                holes.add(hole);
            }
        }
        MultiBufferSource.BufferSource buffers = SceneSnapshot.BUFFERS;
        double now = mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(true);
        if (holes.isEmpty()) {
            HoleRipples.bursts(buffers, cam, now);
            return;
        }
        // far to near, each bent from the frame as it is then: a nearer hole bends the farther ones (their discs, rings and
        // all) like the rest of the scene. Every hole in range is drawn: a hole costs by the screen area it covers.
        holes.sort(java.util.Comparator.comparingDouble((GravityHoleBlockEntity h) -> centre(h).distanceToSqr(cam)).reversed());
        PoseStack.Pose pose = new PoseStack().last();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate();
        Vector3f up = new Vector3f(camera.getUpVector());
        for (GravityHoleBlockEntity hole : holes) {
            HoleVariant variant = hole.variant();
            float r = variant.radius();
            BlockPos anchor = hole.visualAnchor();
            Vec3 at = variant.visualCentre(anchor).subtract(cam);
            boolean bends = at.length() < LENS_RANGES[detail];
            Vector3f c = new Vector3f((float) at.x, (float) at.y, (float) at.z);
            int variantFlag = variant.vertexFlag();
            int flash = flashByte(variant, hole, now); // 255 when idle; Astral Rift dims alpha only during its flare
            int redFlag = variant.isWhite() ? 255 : 0;

            // far away (or at the lowest detail) nothing is bent: only the rings, over the scene. Otherwise the bent picture is made over the part of
            // the screen the panel covers, reading the frame where it stands, and laid over the frame (if the frame cannot be read
            // - another mod's framebuffer - the lens is left out)
            int[] size = LensPass.viewport();
            if (!bends || LensPass.begin(mc.getMainRenderTarget(), LevelPass.screenRect(c, right, up, LENS * r, size[0], size[1]))) {
                RenderType lensType = bends ? HoleRenderTypes.LENS : HoleRenderTypes.LENS_FLAT;
                VertexConsumer lens = buffers.getBuffer(lensType);
                // the flat panel is depth-tested by the hardware: bring it a little nearer (same size on screen), so a floor just under the
                // hole does not cut the rings in half
                double dist = c.length();
                float toward = dist > 3 ? (float) ((dist - FLAT_FORWARD) / dist) : 1f;
                for (int[] k : new int[][] {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) {
                    Vector3f p = new Vector3f(c).add(new Vector3f(right).mul(k[0] * LENS * r)).add(new Vector3f(up).mul(k[1] * LENS * r));
                    if (!bends)
                        p.mul(toward);
                    vertex(lens, pose, p, k[0] * LENS, k[1] * LENS, redFlag, bends ? 0 : 255, variantFlag, flash, 0, 0, 1);
                }
                buffers.endBatch(lensType);
                if (bends)
                    LensPass.end();
            }

            sphere(buffers.getBuffer(HoleRenderTypes.BODY), pose, c, r, redFlag, variantFlag, flash, now);
            buffers.endBatch(HoleRenderTypes.BODY);

            disc(buffers.getBuffer(HoleRenderTypes.DISC), pose, c, r, redFlag, variant, flash, tilt(hole, variant), now);
            buffers.endBatch(HoleRenderTypes.DISC);

            // the small ripple warps the frame with the hole in it (only at the highest detail, and near)
            if (detail == 2 && at.length() < RIPPLE_RANGE)
                HoleRipples.ambient(buffers, cam, hole, now, right, up);
        }
        HoleRipples.bursts(buffers, cam, now);
    }

    /**
     * The selection box of a hole is a wireframe drawn before the hole is, so the lens copied it with the rest of the frame and bent it
     * (a cube of lines warped around the hole); a hole is not selected visibly at all.
     */
    @SubscribeEvent
    static void noHoleOutline(net.neoforged.neoforge.client.event.RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            var block = mc.level.getBlockState(event.getTarget().getBlockPos()).getBlock();
            // The original black/white holes remain outline-free; the large Stellar structures need a
            // visible selection shape so players can actually break any occupied cell of them.
            if (block instanceof GravityHoleBlock)
                event.setCanceled(true);
        }
    }

    /** The white flash of an 湮滅 TNT, over everything. */
    @SubscribeEvent
    static void flash(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null)
            return;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        float white = HoleRipples.flash(mc.gameRenderer.getMainCamera().getPosition(), mc.level.getGameTime() + partial);
        if (white > 0)
            event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(),
                    (int) (white * 255) << 24 | 0xFFFFFF);
    }

    /** The actual visual middle of the one-cell core or its 2x2x2 / 3x3x3 stellar footprint. */
    private static Vec3 centre(GravityHoleBlockEntity hole) {
        HoleVariant variant = hole.variant();
        return variant.visualCentre(hole.visualAnchor());
    }

    /** Each disc leans its own way (fixed by where it is); rotation is applied to annulus vertices separately. */
    private static Quaternionf tilt(GravityHoleBlockEntity hole, HoleVariant variant) {
        int id = Math.floorMod(hole.getBlockPos().hashCode(), 100_000);
        return new Quaternionf().rotateY((float) Math.toRadians((id * 47) % 360))
                .rotateX((float) Math.toRadians(variant.tiltMin() + (id * 13) % variant.tiltRange()));
    }

    private static int flashByte(HoleVariant variant, GravityHoleBlockEntity hole, double now) {
        if (variant != HoleVariant.ASTRAL)
            return 255;
        int seed = hole.getBlockPos().hashCode();
        int interval = 160 + Math.floorMod(seed * 13, 141); // 8–15 seconds at 20 ticks/second
        int offset = Math.floorMod(seed * 31 + 97, interval);
        double cycle = Math.floorMod((long) Math.floor(now) + offset, interval);
        double pulse = cycle < 5.0 ? Math.sin(Math.PI * cycle / 5.0) : 0.0;
        return 255 - (int) Math.round(pulse * 220.0);
    }

    private static void sphere(VertexConsumer vc, PoseStack.Pose pose, Vector3f c, float r, int redFlag, int variant, int flash, double now) {
        for (int i = 0; i < LATS; i++) {
            for (int j = 0; j < LONS; j++) {
                // counter-clockwise seen from outside
                sphereVertex(vc, pose, c, r, i, j, redFlag, variant, flash, now);
                sphereVertex(vc, pose, c, r, i, j + 1, redFlag, variant, flash, now);
                sphereVertex(vc, pose, c, r, i + 1, j + 1, redFlag, variant, flash, now);
                sphereVertex(vc, pose, c, r, i + 1, j, redFlag, variant, flash, now);
            }
        }
    }

    private static void sphereVertex(VertexConsumer vc, PoseStack.Pose pose, Vector3f c, float r, int i, int j,
                                     int redFlag, int variant, int flash, double now) {
        double theta = Math.PI * i / LATS, phi = 2 * Math.PI * j / LONS;
        float x = (float) (Math.sin(theta) * Math.cos(phi)), y = (float) Math.cos(theta), z = (float) (Math.sin(theta) * Math.sin(phi));
        float u = (float) (Math.cos(phi) * now * 0.0015), v = (float) (Math.sin(phi) * now * 0.0015);
        vertex(vc, pose, new Vector3f(c).add(x * r, y * r, z * r), u, v, redFlag, 0, variant, flash, x, y, z);
    }

    /** Rotating flat annulus in the hole's tilted plane; UV0 remains in hole radii for the shader. */
    private static void disc(VertexConsumer vc, PoseStack.Pose pose, Vector3f c, float r, int redFlag, HoleVariant variant,
                             int flash, Quaternionf tilt, double now) {
        Vector3f n = tilt.transform(new Vector3f(0, 1, 0));
        float discIn = variant.discIn(), discOut = variant.discOut();
        int variantFlag = variant.vertexFlag();
        double rotation = Math.toRadians(now * variant.discRotationSpeed());
        // Keep UV0 anchored to the unrotated disc while the geometry turns: rotating both together would
        // make the pattern look static because the shader is procedural and rotationally consistent.
        for (int s = 0; s < DISC_SEGMENTS; s++) {
            double base0 = 2 * Math.PI * s / DISC_SEGMENTS;
            double base1 = 2 * Math.PI * (s + 1) / DISC_SEGMENTS;
            double angle0 = base0 + rotation;
            double angle1 = base1 + rotation;
            double[] radii = {discIn, discOut, discOut, discIn};
            double[] bases = {base0, base0, base1, base1};
            double[] angles = {angle0, angle0, angle1, angle1};
            for (int k = 0; k < 4; k++) {
                float u = (float) (radii[k] * Math.cos(bases[k]));
                float v = (float) (radii[k] * Math.sin(bases[k]));
                Vector3f p = tilt.transform(new Vector3f(
                        (float) (radii[k] * Math.cos(angles[k]) * r), 0,
                        (float) (radii[k] * Math.sin(angles[k]) * r))).add(c);
                vertex(vc, pose, p, u, v, redFlag, 255, variantFlag, flash, n.x, n.y, n.z);
            }
        }
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Vector3f p, float u, float v, int redFlag, int disc,
                               int variant, int flash, float nx, float ny, float nz) {
        vc.addVertex(pose, p.x, p.y, p.z)
                .setColor(redFlag, disc, variant, flash)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(nx, ny, nz);
    }
}
