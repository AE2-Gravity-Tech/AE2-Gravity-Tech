package com.maixr.ae2_gvt.hole;

import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;

/** One-click placement for the invisible 2x2x2 Astral Rift and 3x3x3 L-Gate footprints. */
public final class StellarHoleBlockItem extends BlockItem {
    private final HoleVariant variant;

    public StellarHoleBlockItem(StellarHoleBlock block, HoleVariant variant, Item.Properties properties) {
        super(block, properties);
        this.variant = variant;
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        BlockPos desired = context.getClickedPos();
        BlockPos core = findCore(context, desired);
        if (core == null) {
            if (!context.getLevel().isClientSide() && context.getPlayer() != null)
                context.getPlayer().displayClientMessage(Component.translatable("message.ae2_gvt.stellar_hole.no_space",
                        variant == HoleVariant.L_GATE ? "3\u00d73\u00d73" : "2\u00d72\u00d72").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        if (core.equals(desired))
            return super.place(context);
        // The clicked cell is the anchor of the L-Gate item; if the centred volume would clip the floor or a
        // wall, slide the whole structure one step away from that face (and then upwards) before placing it.
        BlockPlaceContext adjusted = BlockPlaceContext.at(context, core, context.getClickedFace());
        return super.place(adjusted);
    }

    private BlockPos findCore(BlockPlaceContext context, BlockPos desired) {
        Direction face = context.getClickedFace();
        BlockPos away = desired.offset(face.getStepX(), face.getStepY(), face.getStepZ());
        Set<BlockPos> candidates = new LinkedHashSet<>();
        if (variant == HoleVariant.L_GATE) {
            // Breaking only the core leaves the 26 placeholders behind. Clicking one of them should put the core
            // back at the centre that placeholder points to, not at the clicked placeholder cell.
            net.minecraft.world.level.block.state.BlockState clicked = context.getLevel().getBlockState(desired);
            if (clicked.is(StellarHoles.PART.get()) && StellarHolePartBlock.isLGate(clicked))
                candidates.add(StellarHolePartBlock.corePos(desired, clicked));
        }
        candidates.add(variant.corePos(desired));
        candidates.add(variant.corePos(away));
        for (int up = 1; up <= 5; up++) {
            candidates.add(variant.corePos(desired.above(up)));
            candidates.add(variant.corePos(away.above(up)));
        }
        for (BlockPos candidate : candidates)
            if (StellarHoleStructures.canPlace(context.getLevel(), candidate, variant))
                return candidate;
        return null;
    }
}
