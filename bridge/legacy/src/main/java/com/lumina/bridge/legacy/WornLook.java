package com.lumina.bridge.legacy;

import com.lumina.bridge.ModId;
import com.lumina.bridge.look.Worn;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

//? if >=1.8 {
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
//?}

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Armour of ours on a body: the game's own body, whose parts have our faces. */
final class WornLook extends ModelBiped {
    private static final Map<WornItem, WornLook> MADE = new HashMap<>();

    private WornLook(WornItem item) {
        Map<Worn.Part, List<Worn.Face>> faces = Worn.of("assets/" + ModId.ID + "/worn/" + item.spec.model() + ".txt", item.spec.piece());
        bipedHead = new Faces(this, faces.get(Worn.Part.HEAD), 0, 0);
        bipedHeadwear = new Faces(this, null, 0, 0);
        bipedBody = new Faces(this, faces.get(Worn.Part.BODY), 0, 0);
        bipedRightArm = new Faces(this, faces.get(Worn.Part.RIGHT_ARM), -5, 2);
        bipedLeftArm = new Faces(this, faces.get(Worn.Part.LEFT_ARM), 5, 2);
        bipedRightLeg = new Faces(this, faces.get(Worn.Part.RIGHT_LEG), -1.9f, 12);
        bipedLeftLeg = new Faces(this, faces.get(Worn.Part.LEFT_LEG), 1.9f, 12);
    }

    //? if >=1.8 {
    static ModelBiped of(WornItem item, ModelBiped usual) {
        WornLook look = MADE.computeIfAbsent(item, WornLook::new);
        look.setModelAttributes(usual);
        return look;
    }
    //?} else {
    /*// the game tells its own models only
    static ModelBiped of(WornItem item, EntityLivingBase who) {
        WornLook look = MADE.computeIfAbsent(item, WornLook::new);
        look.isSneak = who.isSneaking();
        look.isRiding = who.isRiding();
        look.isChild = who.isChild();
        look.heldItemRight = who.getHeldItem() == null ? 0 : 1;
        look.aimedBow = who instanceof net.minecraft.entity.player.EntityPlayer player && player.getItemInUseCount() > 0 && player.getItemInUse() != null
                && player.getItemInUse().getItemUseAction() == net.minecraft.item.EnumAction.bow;
        return look;
    }
    *///?}

    private static final class Faces extends ModelRenderer {
        private static final float DEGREES = (float) (180 / Math.PI);
        private final List<Worn.Face> faces;

        Faces(ModelBase of, List<Worn.Face> faces, float x, float y) {
            super(of);
            this.faces = faces;
            setRotationPoint(x, y, 0);
        }

        @Override
        public void render(float scale) {
            if (isHidden || !showModel || faces == null)
                return;
            GL11.glPushMatrix();
            GL11.glTranslatef(rotationPointX * scale, rotationPointY * scale, rotationPointZ * scale);
            GL11.glRotatef(rotateAngleZ * DEGREES, 0, 0, 1);
            GL11.glRotatef(rotateAngleY * DEGREES, 0, 1, 0);
            GL11.glRotatef(rotateAngleX * DEGREES, 1, 0, 0);
            //? if >=1.8 {
            GlStateManager.disableCull();
            //?} else {
            /*GL11.glDisable(GL11.GL_CULL_FACE);
            *///?}
            draw(scale, 0, 0);
            float x = OpenGlHelper.lastBrightnessX, y = OpenGlHelper.lastBrightnessY;
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            draw(scale, 0.5f, Worn.OVER);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, x, y);
            //? if >=1.8 {
            GlStateManager.enableCull();
            //?} else {
            /*GL11.glEnable(GL11.GL_CULL_FACE);
            *///?}
            GL11.glPopMatrix();
        }

        private void draw(float scale, float u, float over) {
            int picture = Worn.picture();
            //? if >=1.8 {
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder to = tessellator.getBuffer();
            to.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
            //?} else {
            /*Tessellator to = Tessellator.instance;
            to.startDrawingQuads();
            *///?}
            for (Worn.Face face : faces) {
                float[] a = face.at();
                //? if <1.8
                /*to.setNormal(face.nx(), face.ny(), face.nz());*/
                for (int i = 0; i < a.length; i += 5) {
                    double x = (a[i] + face.nx() * over) * scale, y = (a[i + 1] + face.ny() * over) * scale, z = (a[i + 2] + face.nz() * over) * scale;
                    //? if >=1.8 {
                    to.pos(x, y, z).tex(u + a[i + 3] / 2, Worn.v(a[i + 4], picture)).normal(face.nx(), face.ny(), face.nz()).endVertex();
                    //?} else {
                    /*to.addVertexWithUV(x, y, z, u + a[i + 3] / 2, Worn.v(a[i + 4], picture));
                    *///?}
                }
            }
            //? if >=1.8 {
            tessellator.draw();
            //?} else {
            /*to.draw();
            *///?}
        }
    }
}
