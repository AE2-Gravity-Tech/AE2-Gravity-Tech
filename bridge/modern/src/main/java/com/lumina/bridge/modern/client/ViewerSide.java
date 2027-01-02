package com.lumina.bridge.modern.client;

//? if <26.1 {
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.modern.Matter;
import com.lumina.bridge.modern.ScreenSide;
import com.lumina.bridge.modern.TerminalMenu;
import com.lumina.bridge.screen.Canvas;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** What the recipe viewers' plugins need of the rest. */
public final class ViewerSide {
    private ViewerSide() {
    }

    public static ResourceLocation id(String path) {
        //? if >=1.21 {
        return ResourceLocation.fromNamespaceAndPath(ModId.ID, path);
        //?} else {
        /*return new ResourceLocation(ModId.ID, path);
        *///?}
    }

    /** By its full name; empty when there is none. */
    public static ItemStack item(String name) {
        ResourceLocation id = ResourceLocation.tryParse(name);
        return id == null || !BuiltInRegistries.ITEM.containsKey(id) ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    /** One of it, as an item. */
    public static ItemStack stack(Key key) {
        AEItemKey item = key.handle(AEItemKey.class);
        Matter matter = key.handle(Matter.class);
        return item != null ? item.toStack() : matter != null ? matter.picture().toStack() : GenericStack.wrapInItemStack(key.handle(appeng.api.stacks.AEKey.class), 1);
    }

    /** What an item in a recipe stands for: matter is shown as one. */
    public static @Nullable GenericStack meant(ItemStack stack) {
        for (Matter matter : Matter.all())
            if (matter.picture().matches(stack))
                return new GenericStack(matter.key(), stack.getCount());
        return GenericStack.fromItemStack(stack);
    }

    public static List<ItemStack> marks() {
        List<ItemStack> out = new ArrayList<>();
        com.lumina.bridge.modern.MarkItem.ALL.forEach(mark -> out.add(new ItemStack(mark)));
        return out;
    }

    private static boolean isThere(String mod) {
        //? if >=1.21 {
        return net.neoforged.fml.ModList.get().isLoaded(mod);
        //?} else {
        /*return net.minecraftforge.fml.ModList.get().isLoaded(mod);
        *///?}
    }

    /** How many were new in one of the lists; -1 without a viewer that can. Neither says that it will stay as it is: what no longer fits is left out. */
    static int bookmark(java.util.Collection<Key> keys) {
        java.util.Set<Key> added = new java.util.HashSet<>();
        boolean any = false;
        try {
            if (isThere("jei"))
                any = com.lumina.bridge.modern.viewer.JeiPages.bookmark(keys, added);
        } catch (LinkageError | RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(ModId.ID).warn("JEI takes no bookmarks", e);
        }
        try {
            if (isThere("emi"))
                any |= com.lumina.bridge.modern.viewer.EmiPages.bookmark(keys, added);
        } catch (LinkageError | RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(ModId.ID).warn("EMI takes no bookmarks", e);
        }
        return any ? added.size() : -1;
    }

    public static Component component(Text text) {
        return ScreenSide.component(text);
    }

    /** The left button is held. */
    public static boolean isDown() {
        return org.lwjgl.glfw.GLFW.glfwGetMouseButton(net.minecraft.client.Minecraft.getInstance().getWindow().getWindow(), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
    }

    public static Canvas canvas(GuiGraphics graphics) {
        return new Drawing(graphics, 0, 0);
    }

    public static boolean isOurs(net.minecraft.client.gui.screens.Screen screen) {
        return screen instanceof PageScreen || screen instanceof MachineScreen || screen instanceof TerminalScreen;
    }

    /** It has no slots, so a viewer would not listen to it. */
    public static boolean isPage(net.minecraft.client.gui.screens.Screen screen) {
        return screen instanceof PageScreen;
    }

    public static MenuType<TerminalMenu> terminal() {
        return ScreenSide.terminal();
    }
}
//?}
