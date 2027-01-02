package com.lumina.bridge.legacy;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.recipe.RecipePage;
import com.lumina.bridge.screen.Canvas;

import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** What the recipe viewers' plugins need of the rest. */
public final class ViewerSide {
    private static final int MOST = 999;

    private ViewerSide() {
    }

    static ItemStack item(String name) {
        Key key = LegacyItems.INSTANCE.named(name);
        return key == null ? Stacks.EMPTY : Stacks.of(key, 1);
    }

    /** What a slot shows of it: a number that has no room is said below it. */
    static List<ItemStack> stacks(RecipePage.Slot slot) {
        List<ItemStack> out = new ArrayList<>();
        for (Stack each : slot.options()) {
            Keys.ItemHandle item = each.key().handle(Keys.ItemHandle.class);
            if (item != null)
                out.add(Stacks.withCount(item.toStack(1), each.amount() > MOST ? 1 : (int) each.amount()));
        }
        return out;
    }

    static List<String> hint(RecipePage.Slot slot) {
        List<String> out = new ArrayList<>();
        if (slot.options().get(0).amount() > MOST)
            out.add("× " + java.text.NumberFormat.getInstance().format(slot.options().get(0).amount()));
        slot.hint().forEach(line -> out.add(LegacyPlayer.component(line).getFormattedText()));
        return out;
    }

    static List<ItemStack> marks() {
        List<ItemStack> out = new ArrayList<>();
        MarkItem.ALL.forEach(item -> out.add(new ItemStack(item)));
        return out;
    }

    /** What one of our screens drew there by itself; null for nothing. */
    static ItemStack under(net.minecraft.client.gui.GuiScreen screen, int x, int y) {
        com.lumina.bridge.screen.Hovers.Hit hit = screen instanceof PageGui || screen instanceof MachineGui || screen instanceof TerminalGui ? com.lumina.bridge.screen.Hovers.at(x, y) : null;
        Keys.ItemHandle item = hit == null ? null : hit.key().handle(Keys.ItemHandle.class);
        return item == null ? null : item.toStack(1);
    }

    /** How many were new; -1 without a viewer that can. */
    static int bookmark(java.util.Collection<Key> keys) {
        try {
            //? if >=1.8 {
            return net.minecraftforge.fml.common.Loader.isModLoaded("jei") ? JeiPages.bookmark(keys) : -1;
            //?} else {
            /*return cpw.mods.fml.common.Loader.isModLoaded("NotEnoughItems") ? NEILuminaConfig.bookmark(keys) : -1;
            *///?}
        } catch (LinkageError | RuntimeException e) {
            org.apache.logging.log4j.LogManager.getLogger(com.lumina.bridge.ModId.ID).warn("The recipe viewer takes no bookmarks", e);
            return -1;
        }
    }

    static Canvas canvas() {
        return new Drawing(net.minecraft.client.Minecraft.getMinecraft().currentScreen, 0, 0);
    }
}
