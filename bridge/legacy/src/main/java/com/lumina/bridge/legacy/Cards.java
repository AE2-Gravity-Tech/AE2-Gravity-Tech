package com.lumina.bridge.legacy;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.content.Machine;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;

import appeng.api.implementations.items.IMemoryCard;
import appeng.api.implementations.items.MemoryCardMessages;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
//? if >=1.8 {
import net.minecraft.util.EnumActionResult;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
//?} else {
/*import cpw.mods.fml.common.eventhandler.SubscribeEvent;
*///?}

/** AE2's memory card on one of our machines: sneaking takes its settings onto the card, else those of the card are its own from then on. */
public final class Cards {
    /** @param tile null when it is none of ours */
    private static void used(EntityPlayer player, ItemStack stack, @Nullable MachineTile tile) {
        if (!(player instanceof EntityPlayerMP who) || tile == null)
            return;
        IMemoryCard card = (IMemoryCard) stack.getItem();
        Machine machine = tile.machine();
        Data own = machine.settings();
        String name = "tile.ae2_gvt." + tile.spec().id();
        if (own == null)
            card.notifyUser(player, MemoryCardMessages.INVALID_MACHINE);
        else if (player.isSneaking()) {
            card.setMemoryCardContents(stack, name, Nbt.toNbt(own));
            card.notifyUser(player, MemoryCardMessages.SETTINGS_SAVED);
        } else if (name.equals(card.getSettingsName(stack))) {
            machine.settings(Nbt.fromNbt(card.getData(stack)), new LegacyPlayer(who));
            card.notifyUser(player, MemoryCardMessages.SETTINGS_LOADED);
        } else {
            card.notifyUser(player, MemoryCardMessages.INVALID_MACHINE);
        }
    }

    private static boolean isCard(@Nullable ItemStack stack) {
        return !Stacks.isEmpty(stack) && stack.getItem() instanceof IMemoryCard;
    }

    private static @Nullable MachineTile ours(@Nullable TileEntity tile) {
        return tile instanceof MachineTile machine ? machine : null;
    }

    //? if >=1.8 {
    @SubscribeEvent
    public void clicked(PlayerInteractEvent.RightClickBlock event) {
        MachineTile tile = isCard(event.getItemStack()) ? ours(event.getWorld().getTileEntity(event.getPos())) : null;
        if (tile == null)
            return;
        used(event.getEntityPlayer(), event.getItemStack(), tile);
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
    }
    //?} else {
    /*@SubscribeEvent
    public void clicked(PlayerInteractEvent event) {
        ItemStack stack = event.entityPlayer.getCurrentEquippedItem();
        MachineTile tile = event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK && isCard(stack) ? ours(event.world.getTileEntity(event.x, event.y, event.z)) : null;
        if (tile == null || event.world.isRemote)
            return;     // a click that is stopped there never gets to the server
        used(event.entityPlayer, stack, tile);
        event.setCanceled(true);
    }
    *///?}
}
