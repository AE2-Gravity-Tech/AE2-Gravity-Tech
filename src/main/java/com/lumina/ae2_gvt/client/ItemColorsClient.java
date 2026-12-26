package com.lumina.ae2_gvt.client;

import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.items.Items;
import com.lumina.ae2_gvt.graviton.Gravitons;
import com.lumina.ae2_gvt.storage.UniversalCell;
import com.lumina.ae2_gvt.storage.UniversalCells;
import com.lumina.ae2_gvt.terminal.TwinStarTerminal;

import appeng.api.util.AEColor;
import appeng.client.render.StaticItemColor;
import appeng.items.storage.BasicStorageCell;
import net.minecraft.client.color.item.ItemColor;
import net.minecraftforge.api.distmarker.Dist;

/**
 * Item tints, which 1.21.1 takes from code rather than the item model: the status LED of the graviton
 * and universal cells (AE2's own cell colour) and the fluix tones on our cable part items (as AE2 colours its
 * uncoloured parts). Made opaque like AE2 does, see {@link #opaque}.
 */
@Mod.EventBusSubscriber(modid = AE2GravityTech.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ItemColorsClient {
    private ItemColorsClient() {
    }



    /**
     * 1.21.1 reads an item tint as ARGB; AE2's colours are plain RGB (alpha 0), so they would draw the
     * tinted layers fully transparent. AE2 wraps its own registrations the same way.
     */
    private static ItemColor opaque(ItemColor color) {
        return (stack, tintIndex) -> 0xFF000000 | color.getColor(stack, tintIndex);
    }

    @SubscribeEvent
    public static void register(RegisterColorHandlersEvent.Item event) {
        for (Gravitons.Tier t : Gravitons.Tier.values()) {
            event.register(opaque(BasicStorageCell::getColor), t.cell().get());
        }
        for (UniversalCells.Tier t : UniversalCells.Tier.values()) {
            event.register(opaque(UniversalCell::getColor), t.cell().get());
        }
        event.register(opaque(new StaticItemColor(AEColor.TRANSPARENT)), Items.MACHINE_ACCESS_INTERFACE.get(), TwinStarTerminal.ITEM.get());
    }
}
