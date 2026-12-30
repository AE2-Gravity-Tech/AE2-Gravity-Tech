package com.lumina.bridge.legacy;

import org.lwjgl.opengl.GL11;

import com.lumina.bridge.effect.Mark;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.event.RenderWorldLastEvent;
//? if >=1.8 {
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
//?} else {
/*import cpw.mods.fml.common.eventhandler.SubscribeEvent;
*///?}

/** Draws the {@link Mark}s of the moment, through walls. On the player's computer. */
public final class Marks {
    private static final int FILL = 0x38, EDGE = 0xE6;

    @SubscribeEvent
    public void draw(RenderWorldLastEvent event) {
        if (Mark.shown().isEmpty())
            return;
        //? if >=1.8 {
        Entity eye = Minecraft.getMinecraft().getRenderViewEntity();
        float part = event.getPartialTicks();
        //?} else {
        /*Entity eye = Minecraft.getMinecraft().renderViewEntity;
        float part = event.partialTicks;
        *///?}
        if (eye == null)
            return;
        double x = eye.lastTickPosX + (eye.posX - eye.lastTickPosX) * part, y = eye.lastTickPosY + (eye.posY - eye.lastTickPosY) * part,
                z = eye.lastTickPosZ + (eye.posZ - eye.lastTickPosZ) * part;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LINE_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glLineWidth(2);
            for (Mark mark : Mark.shown()) {
                corners(GL11.GL_QUADS, mark.faces(), mark.rgb(), FILL, x, y, z);
                corners(GL11.GL_LINES, mark.edges(), mark.rgb(), EDGE, x, y, z);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void corners(int what, double[][] corners, int rgb, int alpha, double x, double y, double z) {
        GL11.glColor4ub((byte) (rgb >> 16), (byte) (rgb >> 8), (byte) rgb, (byte) alpha);
        GL11.glBegin(what);
        for (double[] c : corners)
            GL11.glVertex3d(c[0] - x, c[1] - y, c[2] - z);
        GL11.glEnd();
    }
}
