package com.lumina.ae2_gvt.client;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.compat.ShaderPacks;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A block entity renderer drawing with the mod's own shaders. A shader pack takes such a draw for raw material of its picture
 * (holes of sky where a sphere was), so while one is on the draw is put off to the end of the level, after the pack has composed
 * the frame, and before the holes' lenses, which bend it like the rest of the scene.
 */
@Mod.EventBusSubscriber(modid = AE2GravityTech.MODID, value = Dist.CLIENT)
public final class LateEffects<T extends BlockEntity> implements BlockEntityRenderer<T> {
    /** What the block entities seen this frame have to draw; one each, however many times the frame asks (shadows). */
    private static final Map<BlockEntity, BiConsumer<PoseStack, Float>> QUEUED = new LinkedHashMap<>();

    private final BlockEntityRenderer<T> inner;
    /** put off without a shader pack too */
    private final boolean always;

    private LateEffects(BlockEntityRenderer<T> inner, boolean always) {
        this.inner = inner;
        this.always = always;
    }

    public static <T extends BlockEntity> BlockEntityRenderer<T> wrap(BlockEntityRenderer<T> inner) {
        return new LateEffects<>(inner, false);
    }

    /**
     * For light that leaves no depth: glass drawn after it would be laid over it even from behind. Drawn at the end it shows through
     * glass, and only the opaque world hides it.
     */
    public static <T extends BlockEntity> BlockEntityRenderer<T> overGlass(BlockEntityRenderer<T> inner) {
        return new LateEffects<>(inner, true);
    }

    @Override
    public void render(T be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!always && !ShaderPacks.inUse()) {
            inner.render(be, partialTick, pose, buffers, light, overlay);
            return;
        }
        QUEUED.put(be, (at, partial) -> inner.render(be, partial, at, SceneSnapshot.BUFFERS, light, overlay));
    }

    @Override
    public boolean shouldRenderOffScreen(T be) {
        return inner.shouldRenderOffScreen(be);
    }

    @Override
    public int getViewDistance() {
        return inner.getViewDistance();
    }

    @Override
    public boolean shouldRender(T be, Vec3 camera) {
        return inner.shouldRender(be, camera);
    }

    /**
     * The frame's depth as it was before the translucent blocks. A block entity draw comes before them, so what is put off has to
     * be hidden by the same depth, or a star behind crystal glass is hidden by the glass.
     */
    private static TextureTarget opaque;
    private static boolean captured;

    private static void captureDepth() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (opaque == null || opaque.width != main.width || opaque.height != main.height) {
            if (opaque != null)
                opaque.destroyBuffers();
            opaque = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        }
        int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
        GlStateManager._bindTexture(opaque.getDepthTextureId());
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, main.width, main.height);
        GlStateManager._bindTexture(texture);
        captured = true;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void draw(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            LevelPass.keepView(event);
            if (!QUEUED.isEmpty())
                captureDepth();
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || QUEUED.isEmpty())
            return;
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick();
        int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if (captured) {
            // the composed picture, with the depth of the opaque world
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, opaque.frameBufferId);
            GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D,
                    Minecraft.getInstance().getMainRenderTarget().getColorTextureId(), 0);
        }
        LevelPass.run(event, () -> {
            // as in the level itself: the camera's turn is in the stack (the shaders take it out again), not in the model-view matrix
            PoseStack modelView = RenderSystem.getModelViewStack();
            modelView.setIdentity();
            RenderSystem.applyModelViewMatrix();
            QUEUED.forEach((be, draw) -> {
                if (be.isRemoved())
                    return;
                PoseStack pose = LevelPass.turned();
                pose.translate(be.getBlockPos().getX() - camera.x, be.getBlockPos().getY() - camera.y, be.getBlockPos().getZ() - camera.z);
                draw.accept(pose, partial);
                SceneSnapshot.BUFFERS.endBatch();
            });
        });
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
        captured = false;
        QUEUED.clear();
    }
}
