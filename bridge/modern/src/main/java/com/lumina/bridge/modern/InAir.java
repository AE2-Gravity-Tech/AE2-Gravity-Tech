package com.lumina.bridge.modern;

import com.lumina.bridge.content.HeldBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
//? if >=1.21 {
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
//?} else {
/*import net.minecraftforge.event.entity.player.PlayerInteractEvent;
*///?}
import org.jetbrains.annotations.Nullable;

/** Puts a block down with none aimed at, as {@link HeldBlock} says. Client and server work the place out alike. */
public final class InAir {
    private InAir() {
    }

    /** The block a stack is, by its id; null for none. */
    public static @Nullable String held(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item ? BuiltInRegistries.BLOCK.getKey(item.getBlock()).toString() : null;
    }

    public static @Nullable BlockHitResult aimed(Player player) {
        //? if >=1.21 {
        double reach = player.blockInteractionRange();
        //?} else {
        /*double reach = player.getBlockReach();
        *///?}
        return player.pick(reach, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    /** How a click with the held stack would place it now. */
    public static BlockPlaceContext context(Player player, InteractionHand hand) {
        BlockHitResult hit = aimed(player);
        if (hit == null) {
            BlockPos ahead = BlockPos.containing(player.getEyePosition().add(player.getLookAngle().scale(HeldBlock.AHEAD)));
            hit = new BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(ahead), Direction.UP, ahead, false);
        }
        return new BlockPlaceContext(player, hand, player.getItemInHand(hand), hit);
    }

    static void clicked(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.isSpectator() || !HeldBlock.Line.goesInAir(held(event.getItemStack())) || aimed(player) != null)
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
