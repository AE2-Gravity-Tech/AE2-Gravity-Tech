package com.lumina.bridge.legacy;

import org.lwjgl.opengl.GL11;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Canvas;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;

/** Draws on a screen from the place it is given. */
final class Drawing implements Canvas {
    private final GuiScreen screen;
    private final int guiLeft, guiTop;

    Drawing(GuiScreen screen, int left, int top) {
        this.screen = screen;
        guiLeft = left;
        guiTop = top;
    }

    static FontRenderer font() {
        return Minecraft.getMinecraft().fontRenderer;
    }

    static String words(Text text) {
        return LegacyPlayer.component(text).getUnformattedText();
    }

    @Override
    public void fill(int left, int top, int width, int height, int argb) {
        Gui.drawRect(guiLeft + left, guiTop + top, guiLeft + left + width, guiTop + top + height, argb);
    }

    @Override
    public void image(String texture, int left, int top, int width, int height, int u, int v) {
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation(texture));
        screen.drawTexturedModalRect(guiLeft + left, guiTop + top, u, v, width, height);
    }

    @Override
    public void text(Text text, int left, int top, int argb) {
        font().drawString(words(text), guiLeft + left, guiTop + top, argb);
    }

    @Override
    public int width(Text text) {
        return font().getStringWidth(words(text));
    }

    @Override
    public void text(Text text, int left, int top, int width, int argb) {
        String all = words(text);
        text(Text.plain(font().getStringWidth(all) <= width ? all : font().trimStringToWidth(all, width - font().getStringWidth("…")) + "…"), left, top, argb);
    }

    @Override
    public void key(Key key, int left, int top, int size) {
        Things.draw(screen, key, guiLeft + left, guiTop + top, size);
        GL11.glEnable(GL11.GL_DEPTH_TEST);      // the slots come next
    }
}
