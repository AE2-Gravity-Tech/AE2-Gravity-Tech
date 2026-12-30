package com.lumina.bridge.modern;

import appeng.api.implementations.items.IMemoryCard;
import appeng.api.implementations.items.MemoryCardMessages;
import appeng.util.InteractionUtil;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
//? if >=1.21 {
import appeng.api.ids.AEComponents;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.TagParser;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Map;
//?} else {
/*import net.minecraftforge.event.entity.player.PlayerInteractEvent;
*///?}
import org.jetbrains.annotations.Nullable;

/** AE2's memory card on one of our machines: sneaking takes its settings onto the card, else those of the card are its own from then on. */
final class Cards {
    private Cards() {
    }

    static void clicked(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof IMemoryCard card) || event.isCanceled() || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof MachineBlock block)
                || event.getEntity().isSpectator())
            return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel().getBlockEntity(event.getPos()) instanceof MachineEntity entity))
            return;
        Machine machine = entity.machine();
        Data own = machine.settings();
        String name = ModId.ID + ":" + block.spec.id();
        if (own == null)
            card.notifyUser(player, MemoryCardMessages.INVALID_MACHINE);
        else if (InteractionUtil.isInAlternateUseMode(player)) {
            write(card, stack, block, name, own);
            card.notifyUser(player, MemoryCardMessages.SETTINGS_SAVED);
        } else {
            Data copied = read(card, stack, block, name);
            if (copied != null)
                machine.settings(copied, new ModernPlayer(player));
            card.notifyUser(player, copied == null ? MemoryCardMessages.INVALID_MACHINE : MemoryCardMessages.SETTINGS_LOADED);
        }
    }

    //? if >=1.21 {
    private static void write(IMemoryCard card, ItemStack stack, MachineBlock block, String name, Data settings) {
        appeng.items.tools.MemoryCardItem.clearCard(stack);
        stack.set(AEComponents.EXPORTED_SETTINGS_SOURCE, block.getName());
        stack.set(AEComponents.EXPORTED_SETTINGS, Map.of(name, Nbt.toNbt(settings).toString()));
    }

    private static @Nullable Data read(IMemoryCard card, ItemStack stack, MachineBlock block, String name) {
        Map<String, String> settings = stack.get(AEComponents.EXPORTED_SETTINGS);
        if (settings == null || !settings.containsKey(name))
            return null;
        try {
            //? if >=26.1 {
            /*return Nbt.fromNbt(TagParser.parseCompoundFully(settings.get(name)));
            *///?} else {
            return Nbt.fromNbt(TagParser.parseTag(settings.get(name)));
            //?}
        } catch (CommandSyntaxException e) {
            return null;
        }
    }
    //?} else {
    /*private static void write(IMemoryCard card, ItemStack stack, MachineBlock block, String name, Data settings) {
        card.setMemoryCardContents(stack, block.getDescriptionId(), Nbt.toNbt(settings));
    }

    private static @Nullable Data read(IMemoryCard card, ItemStack stack, MachineBlock block, String name) {
        return block.getDescriptionId().equals(card.getSettingsName(stack)) ? Nbt.fromNbt(card.getData(stack)) : null;
    }
    *///?}
}
