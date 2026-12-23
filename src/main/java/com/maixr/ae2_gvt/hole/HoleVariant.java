package com.maixr.ae2_gvt.hole;

import com.lumina.ae2_gvt.hole.GravityHoleBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;

/**
 * Which kind of hole a block is: the original black and white holes plus the two Stellaris-inspired
 * visual variants. {@link #vertexFlag()} is carried in the blue channel of the render vertices; the
 * shaders read the red channel for the white-hole inversion, green for the disc/flat-panel layer and
 * blue for this variant (0 = original, 128 = Astral Rift, 255 = L-Gate).
 *
 * <p>The disc radii and tilt range are mirrored in {@code hole_body.fsh} and {@code hole_lens.fsh}.
 */
public enum HoleVariant {
    BLACK(false, 0, 50, 1.25f, 2.70f, 18, 22, 0xFFFFFF, 1, false, 0.35f, 0.0f, 0.0f),
    WHITE(true, 0, 50, 1.25f, 2.70f, 18, 22, 0xFFFFFF, 1, false, 0.35f, 0.0f, 0.0f),
    /** Stellaris-inspired blue hole: 2x2x2 footprint, thinner/brighter disc and faster ripples. */
    ASTRAL(false, 128, 38, 1.30f, 2.55f, 18, 22, 0x8CD6FF, 2, true, 0.90f, 0.5f, 6.0f),
    /** Stellaris L-Gate green hole: 3x3x3 footprint, thicker, more face-on disc and slower ripples. */
    L_GATE(false, 255, 80, 1.15f, 2.85f, 8, 11, 0x6BFF99, 3, false, 1.35f, 0.0f, 3.0f);

    private final boolean white;
    private final int vertexFlag;
    private final int ripplePeriod;
    private final float discIn;
    private final float discOut;
    private final int tiltMin;
    private final int tiltRange;
    private final int tintRgb;
    private final int footprint;
    private final boolean cornerAnchor;
    private final float radius;
    private final float renderOffset;
    private final float discRotationSpeed;

    HoleVariant(boolean white, int vertexFlag, int ripplePeriod, float discIn, float discOut,
                int tiltMin, int tiltRange, int tintRgb, int footprint, boolean cornerAnchor,
                float radius, float renderOffset, float discRotationSpeed) {
        this.white = white;
        this.vertexFlag = vertexFlag;
        this.ripplePeriod = ripplePeriod;
        this.discIn = discIn;
        this.discOut = discOut;
        this.tiltMin = tiltMin;
        this.tiltRange = tiltRange;
        this.tintRgb = tintRgb;
        this.footprint = footprint;
        this.cornerAnchor = cornerAnchor;
        this.radius = radius;
        this.renderOffset = renderOffset;
        this.discRotationSpeed = discRotationSpeed;
    }

    public boolean isWhite() {
        return white;
    }

    public int vertexFlag() {
        return vertexFlag;
    }

    /** Ticks between two ambient gravitational-wave ripples. */
    public int ripplePeriod() {
        return ripplePeriod;
    }

    public float discIn() {
        return discIn;
    }

    public float discOut() {
        return discOut;
    }

    public int tiltMin() {
        return tiltMin;
    }

    public int tiltRange() {
        return tiltRange;
    }

    /** Ring and ripple tint, packed 0xRRGGBB. */
    public int tintRgb() {
        return tintRgb;
    }

    public int footprint() {
        return footprint;
    }

    public boolean cornerAnchor() {
        return cornerAnchor;
    }

    public float radius() {
        return radius;
    }

    public float renderOffset() {
        return renderOffset;
    }

    public float discRotationSpeed() {
        return discRotationSpeed;
    }

    public static HoleVariant of(Block block) {
        if (block instanceof StellarHoleBlock stellar)
            return stellar.variant();
        if (block instanceof GravityHoleBlock hole && hole.isWhite())
            return WHITE;
        return BLACK;
    }

    /** The core item is placed exactly at the clicked cell; the helper volume grows around it. */
    public BlockPos corePos(BlockPos placedPos) {
        return placedPos;
    }

    public Vec3 visualCentre(BlockPos core) {
        double offset = cornerAnchor ? (footprint - 1) / 2.0 : 0.0;
        return Vec3.atCenterOf(core).add(offset, offset, offset);
    }
}
