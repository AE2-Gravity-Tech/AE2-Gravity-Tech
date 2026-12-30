package com.lumina.bridge.modern.client;

//? if <26.1 {
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
//? if >=1.21 {
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
//?} else {
/*import net.minecraftforge.client.event.RenderLevelStageEvent;
*///?}
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.function.BiConsumer;

/** Draws into a level with the matrices and the whole frame that it was drawn with, whatever another mod has left there; all is put back after. */
final class LevelPass {
    //? if <1.21 {
    /*// the camera's turn, from within the level: at its end Forge passes the stack the projection was made in instead
    private static final Matrix4f TURN = new Matrix4f();
    private static final org.joml.Matrix3f TURN_NORMAL = new org.joml.Matrix3f();
    *///?}

    private LevelPass() {
    }

    /** Of every stage. */
    static void remember(RenderLevelStageEvent event) {
        //? if <1.21 {
        /*if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            TURN.set(event.getPoseStack().last().pose());
            TURN_NORMAL.set(event.getPoseStack().last().normal());
        }
        *///?}
    }

    /** From the world's axes to the eye's. */
    static Matrix4f turn(RenderLevelStageEvent event) {
        //? if >=1.21 {
        return event.getModelViewMatrix();
        //?} else {
        /*return TURN;
        *///?}
    }

    /** @param draw gets a stack for places from the eye, and the part of a tick */
    static void run(RenderLevelStageEvent event, BiConsumer<PoseStack, Float> draw) {
        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting sorting = RenderSystem.getVertexSorting();
        int[] viewport = new int[4], scissor = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissor);
        boolean cut = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST), deep = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        PoseStack stack = new PoseStack();
        var view = RenderSystem.getModelViewStack();
        //? if >=1.21 {
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        view.pushMatrix();
        view.set(event.getModelViewMatrix());
        //?} else {
        /*float partial = event.getPartialTick();
        view.pushPose();
        view.setIdentity();
        // here the places come turned to the eye
        stack.last().pose().set(TURN);
        stack.last().normal().set(TURN_NORMAL);
        *///?}
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.viewport(0, 0, main.width, main.height);
        GlStateManager._disableScissorTest();
        // a render type only ever switches this off; a pack leaves it so, and the light behind a hole would shine through
        RenderSystem.depthMask(true);
        try {
            draw.accept(stack, partial);
        } finally {
            RenderSystem.depthMask(deep);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            if (cut) {
                GlStateManager._enableScissorTest();
                GlStateManager._scissorBox(scissor[0], scissor[1], scissor[2], scissor[3]);
            }
            //? if >=1.21 {
            view.popMatrix();
            //?} else {
            /*view.popPose();
            *///?}
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorting);
        }
    }
}
//?}
