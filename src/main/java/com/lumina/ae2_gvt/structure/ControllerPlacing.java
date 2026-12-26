package com.lumina.ae2_gvt.structure;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.lmb.api.Multiblocks;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Placement;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Transform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A multiblock's controller can be placed in mid-air, a few blocks ahead, when no block is aimed at: most belong some way off the
 * ground. Client and server work the place out alike, and the client boxes it beforehand (ControllerHeightClient).
 */
@EventBusSubscriber(modid = AE2GravityTech.MODID)
public final class ControllerPlacing {
    /** How far ahead of the eyes; within reach, so a block in between is aimed at instead. */
    private static final double AHEAD = 4;

    private ControllerPlacing() {
    }

    /** How a click with the held stack would place it now. */
    public static BlockPlaceContext context(Player player, InteractionHand hand) {
        BlockHitResult hit = aimed(player);
        if (hit == null) {
            BlockPos ahead = BlockPos.containing(player.getEyePosition().add(player.getLookAngle().scale(AHEAD)));
            hit = new BlockHitResult(ahead.getCenter(), Direction.UP, ahead, false);
        }
        return new BlockPlaceContext(player, hand, player.getItemInHand(hand), hit);
    }

    /** The block aimed at; null if there is none in reach. */
    private static BlockHitResult aimed(Player player) {
        return player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    /** How many layers the structure has below its controller; -1 for an item that is not a controller. */
    public static int layersBelow(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem item))
            return -1;
        BlockState controller = item.getBlock().defaultBlockState();
        for (Definition<BlockState> def : Multiblocks.definitions().values()) {
            if (!def.anchorMatches(controller))
                continue;
            for (int[] params : def.paramCombos()) {
                RoleField<BlockState> field = def.field(params);
                for (Transform turn : def.orientations(field, controller))
                    return -new Placement<>(def, field, turn, BlockPos.ZERO.asLong(), params).bounds()[1];
            }
        }
        return -1;
    }

    /** A click that met no block. */
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.isSpectator() || layersBelow(event.getItemStack()) < 0 || aimed(player) != null)
            return;
        BlockPlaceContext context = context(player, event.getHand());
        if (!event.getLevel().mayInteract(player, context.getClickedPos()))
            return;
        // by way of the stack, as a click on a block goes: adventure mode and the mods that protect land have their say
        InteractionResult result = event.getItemStack().useOn(context);
        if (result.consumesAction()) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }
}
