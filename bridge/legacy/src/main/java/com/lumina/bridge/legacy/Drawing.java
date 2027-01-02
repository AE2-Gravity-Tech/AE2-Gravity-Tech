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
    public void image(String texture, int sheet, int left, int top, int width, int height, int u, int v) {
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation(texture));
        //? if >=1.8 {
        Gui.drawModalRectWithCustomSizedTexture(guiLeft + left, guiTop + top, u, v, width, height, sheet, 256);
        //?} else {
        /*Gui.func_146110_a(guiLeft + left, guiTop + top, u, v, width, height, sheet, 256);
        *///?}
    }

    /** Of the usual size, for more than three letters. */
    private static final float SMALL = 0.5f;

    @Override
    public void amount(String amount, int left, int top) {
        float scale = amount.length() > 3 ? SMALL : 1 - (amount.length() - 1) * 0.167f;
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glPushMatrix();
        GL11.glTranslatef(guiLeft + left + 16 - font().getStringWidth(amount) * scale, guiTop + top + 16 - 7 * scale, 0);
        GL11.glScalef(scale, scale, 1);
        font().drawStringWithShadow(amount, 0, 0, 0xFFFFFF);
        GL11.glPopMatrix();
        GL11.glEnable(GL11.GL_DEPTH_TEST);
    }

    @Override
    public void text(Text text, int left, int top, int argb) {
        font().drawString(words(text), guiLeft + left, guiTop + top, argb);
    }

    @Override
    public void small(Text text, int left, int top, int argb) {
        GL11.glPushMatrix();
        GL11.glTranslatef(guiLeft + left, guiTop + top, 0);
        GL11.glScalef(0.6f, 0.6f, 1);
        font().drawStringWithShadow(words(text), 0, 0, argb);
        GL11.glPopMatrix();
    }

    private static final java.util.Map<String, net.minecraft.client.renderer.texture.DynamicTexture> PICTURES = new java.util.HashMap<>();
    private static final java.util.Map<String, Integer> VERSIONS = new java.util.HashMap<>();

    @Override
    public void pixels(Pixels of, int left, int top, int width, int height) {
        net.minecraft.client.renderer.texture.DynamicTexture picture = PICTURES.get(of.name());
        if (picture == null || picture.getTextureData().length != of.argb().length) {
            if (picture != null)
                picture.deleteGlTexture();
            picture = new net.minecraft.client.renderer.texture.DynamicTexture(of.width(), of.height());
            PICTURES.put(of.name(), picture);
            VERSIONS.remove(of.name());
        }
        if (!Integer.valueOf(of.version()).equals(VERSIONS.put(of.name(), of.version()))) {
            System.arraycopy(of.argb(), 0, picture.getTextureData(), 0, of.argb().length);
            picture.updateDynamicTexture();
        }
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        //? if >=1.8 {
        net.minecraft.client.renderer.GlStateManager.bindTexture(picture.getGlTextureId());
        //?} else {
        /*GL11.glBindTexture(GL11.GL_TEXTURE_2D, picture.getGlTextureId());
        *///?}
        int x = guiLeft + left, y = guiTop + top;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0);
        GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(0, 1);
        GL11.glVertex2f(x, y + height);
        GL11.glTexCoord2f(1, 1);
        GL11.glVertex2f(x + width, y + height);
        GL11.glTexCoord2f(1, 0);
        GL11.glVertex2f(x + width, y);
        GL11.glEnd();
    }

    /** Read back from the sheet of all blocks' pictures. */
    @Override
    public int[] side(com.lumina.bridge.content.Structures.Block block) {
        float[] at = LegacyStructures.picture(block);
        //? if >=1.8 {
        int sheet = Minecraft.getMinecraft().getTextureMapBlocks().getGlTextureId();
        //?} else {
        /*int sheet = Minecraft.getMinecraft().getTextureManager().getTexture(net.minecraft.client.renderer.texture.TextureMap.locationBlocksTexture).getGlTextureId();
        *///?}
        return at == null ? null : com.lumina.bridge.screen.Sheet.cut(at, sheet, GL);
    }

    private static final com.lumina.bridge.screen.Sheet.Gl GL = new com.lumina.bridge.screen.Sheet.Gl() {
        @Override
        public int[] size(int texture) {
            int before = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            int[] out = {GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT)};
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, before);
            return out;
        }

        @Override
        public void read(int texture, int x, int y, int width, int height, java.nio.ByteBuffer to) {
            int before = GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING), buffer = org.lwjgl.opengl.GL30.glGenFramebuffers();
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, buffer);
            org.lwjgl.opengl.GL30.glFramebufferTexture2D(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, org.lwjgl.opengl.GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
            GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
            GL11.glReadPixels(x, y, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, to);
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, before);
            org.lwjgl.opengl.GL30.glDeleteFramebuffers(buffer);
        }
    };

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
        com.lumina.bridge.screen.Hovers.add(key, guiLeft + left, guiTop + top, size);
        Things.draw(screen, key, guiLeft + left, guiTop + top, size);
        GL11.glEnable(GL11.GL_DEPTH_TEST);      // the slots come next
    }
}
