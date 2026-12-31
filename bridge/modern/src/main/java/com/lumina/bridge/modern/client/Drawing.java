package com.lumina.bridge.modern.client;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.modern.ScreenSide;
import com.lumina.bridge.screen.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if >=26.1 {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
//?}

/** Draws from the place it is given. */
final class Drawing implements Canvas {
    private final Minecraft minecraft = Minecraft.getInstance();
    private final Font font = minecraft.font;
    private final int leftPos, topPos;
    //? if >=26.1 {
    /*private final GuiGraphicsExtractor graphics;

    Drawing(GuiGraphicsExtractor graphics, int leftPos, int topPos) {
        this.graphics = graphics;
        this.leftPos = leftPos;
        this.topPos = topPos;
    }
    *///?} else {
    private final GuiGraphics graphics;

    Drawing(GuiGraphics graphics, int leftPos, int topPos) {
        this.graphics = graphics;
        this.leftPos = leftPos;
        this.topPos = topPos;
    }
    //?}

    @Override
    public void fill(int left, int top, int width, int height, int argb) {
        graphics.fill(leftPos + left, topPos + top, leftPos + left + width, topPos + top + height, argb);
    }

    @Override
    public void image(String texture, int left, int top, int width, int height, int u, int v) {
        //? if >=26.4 {
        /*graphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, Identifier.parse(texture), leftPos + left, topPos + top, u, v, width, height, 256, 256);
        *///?} elif >=26.1 {
        /*graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, Identifier.parse(texture), leftPos + left, topPos + top, u, v, width, height, 256, 256);
        *///?} elif >=1.21 {
        graphics.blit(ResourceLocation.parse(texture), leftPos + left, topPos + top, u, v, width, height);
        //?} else {
        /*graphics.blit(new ResourceLocation(texture), leftPos + left, topPos + top, u, v, width, height);
        *///?}
    }

    @Override
    public void image(String texture, int sheet, int left, int top, int width, int height, int u, int v) {
        //? if >=26.4 {
        /*graphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, Identifier.parse(texture), leftPos + left, topPos + top, u, v, width, height, sheet, 256);
        *///?} elif >=26.1 {
        /*graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, Identifier.parse(texture), leftPos + left, topPos + top, u, v, width, height, sheet, 256);
        *///?} elif >=1.21 {
        graphics.blit(ResourceLocation.parse(texture), leftPos + left, topPos + top, (float) u, (float) v, width, height, sheet, 256);
        //?} else {
        /*graphics.blit(new ResourceLocation(texture), leftPos + left, topPos + top, (float) u, (float) v, width, height, sheet, 256);
        *///?}
    }

    @Override
    public void amount(String amount, int left, int top) {
        appeng.client.gui.me.common.StackSizeRenderer.renderSizeLabel(graphics, font, leftPos + left, topPos + top, amount);
    }

    @Override
    public void text(Text text, int left, int top, int argb) {
        //? if >=26.1 {
        /*graphics.text(font, ScreenSide.component(text), leftPos + left, topPos + top, argb, false);
        *///?} else {
        graphics.drawString(font, ScreenSide.component(text), leftPos + left, topPos + top, argb, false);
        //?}
    }

    @Override
    public int width(Text text) {
        return font.width(ScreenSide.component(text));
    }

    @Override
    public void text(Text text, int left, int top, int width, int argb) {
        String all = ScreenSide.component(text).getString();
        text(Text.plain(font.width(all) <= width ? all : font.plainSubstrByWidth(all, width - font.width("…")) + "…"), left, top, argb);
    }

    @Override
    public void key(Key key, int left, int top, int size) {
        com.lumina.bridge.screen.Hovers.add(key, leftPos + left, topPos + top, size);
        float scale = size / 16f;
        //? if >=26.1 {
        /*graphics.pose().pushMatrix();
        graphics.pose().translate(leftPos + left, topPos + top).scale(scale);
        appeng.client.api.AEKeyRendering.drawInGui(minecraft, graphics, 0, 0, Keys.toAe(key));
        graphics.pose().popMatrix();
        *///?} else {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos + left, topPos + top, 0);
        graphics.pose().scale(scale, scale, scale);
        appeng.api.client.AEKeyRendering.drawInGui(minecraft, graphics, 0, 0, Keys.toAe(key));
        graphics.pose().popPose();
        //?}
    }
}
