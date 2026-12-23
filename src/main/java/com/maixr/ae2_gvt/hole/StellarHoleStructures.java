package com.maixr.ae2_gvt.hole;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Placement and atomic teardown for the occupied cells around the invisible rendered core. */
public final class StellarHoleStructures {
    private static final ThreadLocal<Set<BlockPos>> REMOVING = ThreadLocal.withInitial(HashSet::new);

    private StellarHoleStructures() {
    }

    /** The Astral Rift is corner-anchored; the 3x3 L-Gate has its core at the exact centre. */
    public static boolean canPlace(Level level, BlockPos core, HoleVariant variant) {
        int min = variant.cornerAnchor() ? 0 : -(variant.footprint() / 2);
        int max = variant.cornerAnchor() ? variant.footprint() - 1 : variant.footprint() / 2;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = min; dx <= max; dx++)
            for (int dy = min; dy <= max; dy++)
                for (int dz = min; dz <= max; dz++) {
                    at.set(core.getX() + dx, core.getY() + dy, core.getZ() + dz);
                    if (level.isOutsideBuildHeight(at))
                        return false;
                    BlockState state = level.getBlockState(at);
                    // A gate core may be put back into a ring of stale L-Gate placeholders left by breaking the core.
                    if (!state.canBeReplaced() && !(variant == HoleVariant.L_GATE && state.is(StellarHoles.PART.get())))
                        return false;
                }
        return true;
    }

    /** Core has already been placed by BlockItem; fill every other occupied cell with hidden part blocks. */
    public static void placeParts(Level level, BlockPos core, HoleVariant variant) {
        int min = variant.cornerAnchor() ? 0 : -(variant.footprint() / 2);
        int max = variant.cornerAnchor() ? variant.footprint() - 1 : variant.footprint() / 2;
        for (int dx = min; dx <= max; dx++)
            for (int dy = min; dy <= max; dy++)
                for (int dz = min; dz <= max; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0)
                        continue;
                    BlockPos part = core.offset(dx, dy, dz);
                    level.setBlock(part, StellarHolePartBlock.forCore(part, core, variant == HoleVariant.L_GATE), 2);
                }
    }

    /** Core removal leaves no hidden occupied cells. */
    public static void onCoreRemoved(Level level, BlockPos core, HoleVariant variant) {
        clear(level, core, variant, false);
    }

    /** Removing any helper cell removes the whole invisible structure, including its core. */
    public static void onPartRemoved(Level level, BlockPos part, BlockState oldState) {
        BlockPos core = StellarHolePartBlock.corePos(part, oldState);
        clear(level, core, oldState.getValue(StellarHolePartBlock.L_GATE) ? HoleVariant.L_GATE : HoleVariant.ASTRAL, true);
    }

    private static void clear(Level level, BlockPos core, HoleVariant variant, boolean includeCore) {
        if (level.isClientSide())
            return;
        Set<BlockPos> active = REMOVING.get();
        BlockPos key = core.immutable();
        if (!active.add(key))
            return;
        try {
            int min = variant.cornerAnchor() ? 0 : -(variant.footprint() / 2);
            int max = variant.cornerAnchor() ? variant.footprint() - 1 : variant.footprint() / 2;
            for (int dx = min; dx <= max; dx++)
                for (int dy = min; dy <= max; dy++)
                    for (int dz = min; dz <= max; dz++) {
                        BlockPos at = core.offset(dx, dy, dz);
                        BlockState state = level.getBlockState(at);
                        if (at.equals(core)) {
                            if (includeCore && isCore(state, variant))
                                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        } else if (state.getBlock() == StellarHoles.PART.get()
                                && StellarHolePartBlock.corePos(at, state).equals(core)) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
        } finally {
            active.remove(key);
            if (active.isEmpty())
                REMOVING.remove();
        }
    }

    private static boolean isCore(BlockState state, HoleVariant variant) {
        return state.is(variant == HoleVariant.L_GATE ? StellarHoles.L_GATES.get() : StellarHoles.ASTRAL_RIFT.get());
    }
}
