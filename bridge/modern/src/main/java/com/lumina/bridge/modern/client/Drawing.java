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

    private static final float SMALL = 0.6f;

    @Override
    public void small(Text text, int left, int top, int argb) {
        //? if >=26.1 {
        /*graphics.pose().pushMatrix();
        graphics.pose().translate(leftPos + left, topPos + top).scale(SMALL);
        graphics.text(font, ScreenSide.component(text), 0, 0, argb, true);
        graphics.pose().popMatrix();
        *///?} else {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos + left, topPos + top, 0);
        graphics.pose().scale(SMALL, SMALL, 1);
        graphics.drawString(font, ScreenSide.component(text), 0, 0, argb, true);
        graphics.pose().popPose();
        //?}
    }

    //? if <26.1 {
    private record Picture(net.minecraft.client.renderer.texture.DynamicTexture texture, ResourceLocation at, int width, int height) {
    }

    private static final java.util.Map<String, Picture> PICTURES = new java.util.HashMap<>();
    private static final java.util.Map<String, Integer> VERSIONS = new java.util.HashMap<>();

    @Override
    public void pixels(Pixels of, int left, int top, int width, int height) {
        Picture picture = PICTURES.get(of.name());
        if (picture == null || picture.width != of.width() || picture.height != of.height()) {
            if (picture != null)
                minecraft.getTextureManager().release(picture.at);
            var texture = new net.minecraft.client.renderer.texture.DynamicTexture(of.width(), of.height(), false);
            picture = new Picture(texture, minecraft.getTextureManager().register(com.lumina.bridge.ModId.ID + "_" + of.name(), texture), of.width(), of.height());
            PICTURES.put(of.name(), picture);
            VERSIONS.remove(of.name());
        }
        if (!Integer.valueOf(of.version()).equals(VERSIONS.put(of.name(), of.version()))) {
            var to = picture.texture.getPixels();
            for (int i = 0; i < of.argb().length; i++) {
                int c = of.argb()[i];       // the game keeps red and blue the other way round
                to.setPixelRGBA(i % of.width(), i / of.width(), c & 0xFF00FF00 | c >> 16 & 255 | (c & 255) << 16);
            }
            picture.texture.upload();
        }
        graphics.blit(picture.at, leftPos + left, topPos + top, width, height, 0, 0, of.width(), of.height(), of.width(), of.height());
    }

    /** Read back from the sheet of all blocks' pictures. */
    @Override
    public int @org.jetbrains.annotations.Nullable [] side(com.lumina.bridge.content.Structures.Block block) {
        float[] at = SceneRenderer.blockPicture(block);
        return at == null ? null : com.lumina.bridge.screen.Sheet.cut(at, minecraft.getTextureManager().getTexture(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).getId(), GL);
    }

    private static final com.lumina.bridge.screen.Sheet.Gl GL = new com.lumina.bridge.screen.Sheet.Gl() {
        @Override
        public int[] size(int texture) {
            int before = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D);
            org.lwjgl.opengl.GL11.glBindTexture(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, texture);
            int[] out = {org.lwjgl.opengl.GL11.glGetTexLevelParameteri(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11.GL_TEXTURE_WIDTH),
                    org.lwjgl.opengl.GL11.glGetTexLevelParameteri(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11.GL_TEXTURE_HEIGHT)};
            org.lwjgl.opengl.GL11.glBindTexture(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, before);
            return out;
        }

        @Override
        public void read(int texture, int x, int y, int width, int height, java.nio.ByteBuffer to) {
            int before = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING), buffer = org.lwjgl.opengl.GL30.glGenFramebuffers();
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, buffer);
            org.lwjgl.opengl.GL30.glFramebufferTexture2D(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, org.lwjgl.opengl.GL30.GL_COLOR_ATTACHMENT0, org.lwjgl.opengl.GL11.GL_TEXTURE_2D, texture, 0);
            com.mojang.blaze3d.platform.GlStateManager._pixelStore(org.lwjgl.opengl.GL11.GL_PACK_ALIGNMENT, 4);
            com.mojang.blaze3d.platform.GlStateManager._pixelStore(org.lwjgl.opengl.GL11.GL_PACK_ROW_LENGTH, 0);
            org.lwjgl.opengl.GL11.glReadPixels(x, y, width, height, org.lwjgl.opengl.GL11.GL_RGBA, org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE, to);
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, before);
            org.lwjgl.opengl.GL30.glDeleteFramebuffers(buffer);
        }
    };
    //?}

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
