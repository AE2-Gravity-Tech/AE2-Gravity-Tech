package com.lumina.bridge.legacy;

import org.lwjgl.opengl.GL11;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
//? if >=1.8 {
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
//?} else {
/*import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.util.IIcon;
*///?}

/** Items and fluids on our screens. */
final class Things {
    private Things() {
    }

    /** {@code size} wide. Depth is not looked at afterwards: what comes next lies over it. */
    static void draw(Gui on, Key key, double left, double top, double size) {
        GL11.glPushMatrix();
        GL11.glTranslated(left, top, 0);
        GL11.glScaled(size / 16, size / 16, size / 16);
        Keys.FluidHandle fluid = key.handle(Keys.FluidHandle.class);
        if (fluid != null)
            fluid(on, fluid.toStack(1000));
        else
            item(key.handle(Keys.ItemHandle.class).toStack(1));
        GL11.glPopMatrix();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glColor4f(1, 1, 1, 1);
    }

    private static void item(ItemStack stack) {
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        RenderHelper.enableGUIStandardItemLighting();
        GL11.glEnable(org.lwjgl.opengl.GL12.GL_RESCALE_NORMAL);
        //? if >=1.8 {
        Minecraft.getMinecraft().getRenderItem().renderItemIntoGUI(stack, 0, 0);
        //?} else {
        /*RenderItem.getInstance().renderItemAndEffectIntoGUI(Minecraft.getMinecraft().fontRenderer, Minecraft.getMinecraft().getTextureManager(), stack, 0, 0);
        *///?}
        RenderHelper.disableStandardItemLighting();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
    }

    private static void fluid(Gui on, FluidStack stack) {
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        int c = stack.getFluid().getColor(stack);
        GL11.glColor4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
        //? if >=1.8 {
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        TextureAtlasSprite picture = Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(stack.getFluid().getStill(stack).toString());
        on.drawTexturedModalRect(0, 0, picture, 16, 16);
        //?} else {
        /*Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        IIcon picture = stack.getFluid().getIcon(stack);
        if (picture != null)
            on.drawTexturedModelRectFromIcon(0, 0, picture, 16, 16);
        *///?}
    }
}
