package com.lumina.bridge.modern.client;

//? if >=26.1
/*import com.lumina.bridge.Face;*/
import com.lumina.bridge.ModId;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Effect;
import com.lumina.bridge.effect.EffectSpec;
import com.lumina.bridge.modern.MachineEntity;
import com.lumina.bridge.modern.ModernLooks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
//? if >=26.4 {
/*import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
*///?} elif >=26.1 {
/*import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
*///?}
//? if >=26.1 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
*///?}
//? if <26.1
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
//? if <26.1 {
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Set;
//?}
//? if >=1.21 && <26.1 {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
//?}
//? if <1.21 {
/*import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
*///?}

import java.util.HashMap;
import java.util.Map;

/** Draws the {@link Effect} of a machine whose structure is formed. */
//? if <26.1 {
final class EffectRenderer implements BlockEntityRenderer<MachineEntity> {
    private static final int FARTHEST = 512;
    /** The time starts anew after a day, which no movement shows, so that it stays exact. */
    private static final long LONGEST = 1_728_000;
    private static final float TICKS = 20;

    private final EffectSpec spec;
    private final Map<Effect.Layer, RenderType> types;

    private EffectRenderer(EffectSpec spec, Map<Effect.Layer, RenderType> types) {
        this.spec = spec;
        this.types = types;
    }

    static void start(IEventBus bus) {
        Map<String, ShaderInstance> shaders = new HashMap<>();
        bus.addListener((RegisterShadersEvent event) -> {
            for (EffectSpec spec : ModernLooks.effects().values())
                try {
                    //? if >=1.21 {
                    ResourceLocation at = ResourceLocation.fromNamespaceAndPath(ModId.ID, spec.shader());
                    //?} else {
                    /*ResourceLocation at = new ResourceLocation(ModId.ID, spec.shader());
                    *///?}
                    event.registerShader(new ShaderInstance(event.getResourceProvider(), at, DefaultVertexFormat.NEW_ENTITY), made -> shaders.put(spec.shader(), made));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> ModernLooks.effects().forEach((type, spec) -> {
            Map<Effect.Layer, RenderType> types = Types.of(spec.shader(), shaders);
            event.registerBlockEntityRenderer(type, context -> new EffectRenderer(spec, types));
        }));
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener(Late::draw);
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener(Late::draw);
        *///?}
    }

    @Override
    public void render(MachineEntity machine, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!spec.effect().isOn() || machine.getLevel() == null || !machine.looksFormed())
            return;
        if (ShaderPacks.inUse())
            Late.QUEUED.add(machine);
        else
            draw(machine, partial, pose, buffers);
    }

    private void draw(MachineEntity machine, float partial, PoseStack stack, MultiBufferSource buffers) {
        float seconds = (machine.getLevel().getGameTime() % LONGEST + partial) / TICKS;
        BlockPos at = machine.getBlockPos();
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        stack.pushPose();
        stack.translate(0.5, 0.5, 0.5);
        PoseStack.Pose pose = stack.last();
        for (Effect.Layer layer : Effect.Layer.values())
            spec.draw(layer, machine.front(), seconds, (float) (eye.x - at.getX() - 0.5), (float) (eye.y - at.getY() - 0.5), (float) (eye.z - at.getZ() - 0.5),
                    brush(pose, buffers.getBuffer(types.get(layer))));
        stack.popPose();
    }

    private static Brush brush(PoseStack.Pose pose, VertexConsumer to) {
        return (x, y, z, rgb, alpha, u, v, mode, value, nx, ny, nz) ->
                //? if >=1.21 {
                to.addVertex(pose, x, y, z).setColor(rgb >> 16 & 0xff, rgb >> 8 & 0xff, rgb & 0xff, alpha).setUv(u, v).setUv1(mode, value).setUv2(0, 0)
                        .setNormal(pose, nx, ny, nz);
                //?} else {
                /*to.vertex(pose.pose(), x, y, z).color(rgb >> 16 & 0xff, rgb >> 8 & 0xff, rgb & 0xff, alpha).uv(u, v).overlayCoords(mode, value).uv2(0, 0)
                        .normal(pose.normal(), nx, ny, nz).endVertex();
                *///?}
    }

    /** The block may be far below what it draws. */
    @Override
    public boolean shouldRenderOffScreen(MachineEntity machine) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return FARTHEST;
    }

    //? if >=1.21 {
    @Override
    public AABB getRenderBoundingBox(MachineEntity machine) {
        return machine.effectBox();
    }
    //?}

    /** The game keeps its render states to those that extend them. */
    private static final class Types extends RenderStateShard {
        private Types() {
            super("", () -> { }, () -> { });
        }

        static Map<Effect.Layer, RenderType> of(String shader, Map<String, ShaderInstance> shaders) {
            ShaderStateShard drawnBy = new ShaderStateShard(() -> shaders.get(shader));
            Map<Effect.Layer, RenderType> out = new EnumMap<>(Effect.Layer.class);
            out.put(Effect.Layer.SOLID, RenderType.create(ModId.ID + "_" + shader + "_solid", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 20, false, false,
                    RenderType.CompositeState.builder().setShaderState(drawnBy).setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_DEPTH_WRITE)
                            .setCullState(NO_CULL).createCompositeState(false)));
            out.put(Effect.Layer.LIGHT, RenderType.create(ModId.ID + "_" + shader + "_light", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 22, false, false,
                    RenderType.CompositeState.builder().setShaderState(drawnBy).setTransparencyState(LIGHTNING_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false)));
            return out;
        }
    }

    /**
     * A shader pack takes what is drawn with a shader of ours for raw material of its picture, and leaves holes of sky. So while one is on, all waits for
     * the end of the level, when the pack's picture is there; what is in front hides it by the depth from before the translucent blocks, or glass would.
     */
    private static final class Late {
        static final Set<MachineEntity> QUEUED = new LinkedHashSet<>();
        /** Its own: a mod may hold back what is drawn through the game's. */
        //? if >=1.21 {
        private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 18));
        //?} else {
        /*private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.BufferBuilder(1 << 18));
        *///?}
        private static TextureTarget opaque;
        private static boolean kept;
        //? if <1.21 {
        /*// the camera's turn, from within the level: at its end Forge passes the stack the projection was made in instead
        private static final Matrix4f TURN = new Matrix4f();
        private static final org.joml.Matrix3f TURN_NORMAL = new org.joml.Matrix3f();
        *///?}

        static void draw(RenderLevelStageEvent event) {
            if (QUEUED.isEmpty() && !Marks.areLate())
                return;
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
                keepDepth();
                //? if <1.21 {
                /*TURN.set(event.getPoseStack().last().pose());
                TURN_NORMAL.set(event.getPoseStack().last().normal());
                *///?}
            }
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL)
                return;
            int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            if (kept) {
                GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, opaque.frameBufferId);
                GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D,
                        Minecraft.getInstance().getMainRenderTarget().getColorTextureId(), 0);
            }
            asTheLevel(event);
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
            kept = false;
            QUEUED.clear();
        }

        private static void keepDepth() {
            RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
            if (opaque == null || opaque.width != main.width || opaque.height != main.height) {
                if (opaque != null)
                    opaque.destroyBuffers();
                opaque = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            }
            int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING), texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
            GlStateManager._bindTexture(opaque.getDepthTextureId());
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, main.width, main.height);
            GlStateManager._bindTexture(texture);
            kept = true;
        }

        /** With the matrices and the whole frame the level was drawn with, whatever another mod has left there; put back after. */
        private static void asTheLevel(RenderLevelStageEvent event) {
            Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
            VertexSorting sorting = RenderSystem.getVertexSorting();
            int[] viewport = new int[4], scissor = new int[4];
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissor);
            boolean cut = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST), deep = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
            RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
            Vec3 eye = event.getCamera().getPosition();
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
                for (MachineEntity machine : QUEUED)
                    if (!machine.isRemoved() && Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(machine) instanceof EffectRenderer renderer) {
                        BlockPos at = machine.getBlockPos();
                        stack.pushPose();
                        stack.translate(at.getX() - eye.x, at.getY() - eye.y, at.getZ() - eye.z);
                        renderer.draw(machine, partial, stack, BUFFERS);
                        stack.popPose();
                        BUFFERS.endBatch();
                    }
                if (Marks.areLate())
                    Marks.draw(stack, eye);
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
}
//?} else {
/*final class EffectRenderer implements BlockEntityRenderer<MachineEntity, EffectRenderer.Seen> {
    private static final int FARTHEST = 512;
    // the time starts anew after a day, which no movement shows, so that it stays exact
    private static final long LONGEST = 1_728_000;
    private static final float TICKS = 20;

    // as it is in this frame; the drawing itself may be on another thread
    static final class Seen extends BlockEntityRenderState {
        private boolean on;
        private Face front = Face.NORTH;
        private float seconds, x, y, z;
    }

    private final EffectSpec spec;
    private final Map<Effect.Layer, RenderType> types;

    private EffectRenderer(EffectSpec spec, Map<Effect.Layer, RenderType> types) {
        this.spec = spec;
        this.types = types;
    }

    //? if >=26.4 {
    // light is drawn in three stages more when the player has improved transparency on; it asks for its pipeline by the stage, null without
    private static final Map<String, RenderPipeline> PIPELINES = new java.util.concurrent.ConcurrentHashMap<>();

    static void start(IEventBus bus) {
        bus.addListener((RegisterRenderPipelinesEvent event) -> {
            for (EffectSpec spec : ModernLooks.effects().values())
                event.registerDynamicPipelines((to, context) -> {
                    to.register(pipeline(spec.shader(), Effect.Layer.SOLID, null), RenderPassLayouts.COLOR_DEPTH);
                    to.registerOit(stage -> pipeline(spec.shader(), Effect.Layer.LIGHT, stage));
                });
        });
        // by the name of the type
        bus.addListener((RegisterEvent event) -> event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, to -> ModernLooks.effects().forEach((type, spec) -> {
            BlockEntityRendererProvider<MachineEntity, Seen> made = context -> new EffectRenderer(spec, types(spec.shader()));
            to.register(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), made);
        })));
    }

    private static Map<Effect.Layer, RenderType> types(String shader) {
        Map<Effect.Layer, RenderType> types = new EnumMap<>(Effect.Layer.class);
        types.put(Effect.Layer.SOLID, RenderType.create(ModId.ID + "_" + shader + "_solid",
                RenderSetup.nonOitBuilder(pipeline(shader, Effect.Layer.SOLID, null)).createRenderSetup()));
        types.put(Effect.Layer.LIGHT, RenderType.create(ModId.ID + "_" + shader + "_light",
                RenderSetup.builder(stage -> pipeline(shader, Effect.Layer.LIGHT, stage)).createRenderSetup()));
        return types;
    }

    private static RenderPipeline pipeline(String shader, Effect.Layer layer, @Nullable OitStage stage) {
        return PIPELINES.computeIfAbsent(shader + layer + stage, name -> {
            Identifier program = Identifier.fromNamespaceAndPath(ModId.ID, "core/" + shader);
            boolean solid = layer == Effect.Layer.SOLID;
            RenderPipeline.Builder builder = RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.GLOBALS).withBindGroupLayout(BindGroupLayouts.PROJECTION)
                    .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS).withVertexBinding(0, DefaultVertexFormat.ENTITY)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS).withVertexShader(program).withFragmentShader(program).withCull(false)
                    .withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), solid));
            return RenderPipelines.finishDynamicPipeline(builder, Identifier.fromNamespaceAndPath(ModId.ID, shader + "_" + layer.name().toLowerCase(java.util.Locale.ROOT)),
                    !solid, stage, plain -> plain.withColorTargetState(solid ? ColorTargetState.DEFAULT : new ColorTargetState(BlendFunction.LIGHTNING)),
                    staged -> staged.withShaderDefine("OIT_ADDITIVE"), null, null, null);
        });
    }
    //?} else {
    static void start(IEventBus bus) {
        Map<String, Map<Effect.Layer, RenderPipeline>> pipelines = new HashMap<>();
        bus.addListener((RegisterRenderPipelinesEvent event) -> {
            for (EffectSpec spec : ModernLooks.effects().values())
                pipelines.computeIfAbsent(spec.shader(), shader -> {
                    Map<Effect.Layer, RenderPipeline> made = new EnumMap<>(Effect.Layer.class);
                    for (Effect.Layer layer : Effect.Layer.values())
                        made.put(layer, pipeline(shader, layer));
                    return made;
                }).values().forEach(event::registerPipeline);
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                ModernLooks.effects().forEach((type, spec) -> event.registerBlockEntityRenderer(type, context -> of(spec, pipelines))));
    }

    private static EffectRenderer of(EffectSpec spec, Map<String, Map<Effect.Layer, RenderPipeline>> pipelines) {
        Map<Effect.Layer, RenderType> types = new EnumMap<>(Effect.Layer.class);
        pipelines.get(spec.shader()).forEach((layer, pipeline) -> types.put(layer, RenderType.create(ModId.ID + "_" + spec.shader() + "_" + name(layer),
                RenderSetup.builder(pipeline).bufferSize(1 << 20).createRenderSetup())));
        return new EffectRenderer(spec, types);
    }

    private static String name(Effect.Layer layer) {
        return layer.name().toLowerCase(java.util.Locale.ROOT);
    }

    private static RenderPipeline pipeline(String shader, Effect.Layer layer) {
        Identifier program = Identifier.fromNamespaceAndPath(ModId.ID, "core/" + shader);
        boolean solid = layer == Effect.Layer.SOLID;
        return RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                .withVertexFormat(DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS)
                .withLocation(Identifier.fromNamespaceAndPath(ModId.ID, "pipeline/" + shader + "_" + name(layer))).withVertexShader(program).withFragmentShader(program)
                .withColorTargetState(solid ? ColorTargetState.DEFAULT : new ColorTargetState(BlendFunction.LIGHTNING))
                .withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), solid)).withCull(false).build();
    }
    //?}

    @Override
    public Seen createRenderState() {
        return new Seen();
    }

    @Override
    public void extractRenderState(MachineEntity machine, Seen seen, float partial, Vec3 eye, ModelFeatureRenderer.@Nullable CrumblingOverlay cracks) {
        BlockEntityRenderer.super.extractRenderState(machine, seen, partial, eye, cracks);
        seen.on = spec.effect().isOn() && machine.getLevel() != null && machine.looksFormed();
        if (!seen.on)
            return;
        BlockPos at = machine.getBlockPos();
        seen.front = machine.front();
        seen.seconds = (machine.getLevel().getGameTime() % LONGEST + partial) / TICKS;
        seen.x = (float) (eye.x - at.getX() - 0.5);
        seen.y = (float) (eye.y - at.getY() - 0.5);
        seen.z = (float) (eye.z - at.getZ() - 0.5);
    }

    @Override
    public void submit(Seen seen, PoseStack stack, SubmitNodeCollector to, CameraRenderState camera) {
        if (!seen.on)
            return;
        Face front = seen.front;
        float seconds = seen.seconds, x = seen.x, y = seen.y, z = seen.z;
        stack.pushPose();
        stack.translate(0.5, 0.5, 0.5);
        for (Effect.Layer layer : Effect.Layer.values())
            to.order(layer.ordinal()).submitCustomGeometry(stack, types.get(layer), (pose, corners) -> spec.draw(layer, front, seconds, x, y, z, brush(pose, corners)));
        stack.popPose();
    }

    private static Brush brush(PoseStack.Pose pose, VertexConsumer to) {
        return (x, y, z, rgb, alpha, u, v, mode, value, nx, ny, nz) -> to.addVertex(pose, x, y, z).setColor(rgb >> 16 & 0xff, rgb >> 8 & 0xff, rgb & 0xff, alpha)
                .setUv(u, v).setUv1(mode, value).setUv2(0, 0).setNormal(pose, nx, ny, nz);
    }

    // the block may be far below what it draws
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return FARTHEST;
    }

    @Override
    public AABB getRenderBoundingBox(MachineEntity machine) {
        return machine.effectBox();
    }
}
*///?}
