package com.lumina.bridge.modern.client;

import com.lumina.bridge.ModId;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Canvas;
import com.lumina.bridge.effect.Cut;
import com.lumina.bridge.effect.Pass;
import com.lumina.bridge.effect.Scene;
import com.lumina.bridge.effect.SceneSpec;
import com.lumina.bridge.modern.ModernLooks;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
//? if >=26.4 {
/*import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
*///?}

/** Draws the mod's {@link Scene}s. */
final class SceneRenderer implements Canvas {
    private static List<Pass> passes() {
        List<Pass> out = new ArrayList<>();
        for (SceneSpec spec : ModernLooks.SCENES)
            out.addAll(spec.passes());
        for (SceneSpec spec : ModernLooks.SKIES.values())
            out.addAll(spec.passes());
        return out;
    }

    private static Scene.View view(ClientLevel level, float partial, Vec3 eye, Matrix4fc turn) {
        //? if >=26.1 {
        /*String name = level.dimension().identifier().toString();
        *///?} else {
        String name = level.dimension().location().toString();
        //?}
        return new Scene.View(name, level.getGameTime() + (double) partial, eye.x, eye.y, eye.z, new float[]{turn.m00(), turn.m10(), turn.m20()},
                new float[]{turn.m01(), turn.m11(), turn.m21()}, SceneRenderer::blockPicture, id -> ModernLooks.seen(level, id));
    }

    private static float @Nullable [] blockPicture(com.lumina.bridge.content.Structures.Block block) {
        var state = com.lumina.bridge.modern.ModernStructures.state(block);
        if (state == null)
            return null;
        //? if >=26.1 {
        /*var picture = Minecraft.getInstance().getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite();
        *///?} else {
        var picture = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state);
        //?}
        return new float[]{picture.getU0(), picture.getV0(), picture.getU1(), picture.getV1()};
    }

    private static @Nullable SceneSpec sky(ClientLevel level) {
        //? if >=26.1 {
        /*return ModernLooks.SKIES.get(level.dimension().identifier().toString());
        *///?} else {
        return ModernLooks.SKIES.get(level.dimension().location().toString());
        //?}
    }

    /** Pictures that are drawn once. */
    private static final Map<Pass.Picture, TextureTarget> PICTURES = new HashMap<>();
    /** The picture up to now, or part of it, for a pass that bends it. */
    private static @Nullable TextureTarget frame;

    private final Matrix4fc turn, projection;

    //? if <26.1 {
    private static final Map<String, net.minecraft.client.renderer.ShaderInstance> SHADERS = new HashMap<>();
    private static final Map<Pass, net.minecraft.client.renderer.RenderType> TYPES = new HashMap<>();
    /** Its own: a mod may hold back what is drawn through the game's. */
    //? if >=1.21 {
    private static final net.minecraft.client.renderer.MultiBufferSource.BufferSource BUFFERS = net.minecraft.client.renderer.MultiBufferSource.immediate(
            new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 18));
    //?} else {
    /*private static final net.minecraft.client.renderer.MultiBufferSource.BufferSource BUFFERS = net.minecraft.client.renderer.MultiBufferSource.immediate(
            new com.mojang.blaze3d.vertex.BufferBuilder(1 << 18));
    *///?}
    private final PoseStack.Pose pose;

    private SceneRenderer(PoseStack.Pose pose, Matrix4fc turn, Matrix4fc projection) {
        this.pose = pose;
        this.turn = turn;
        this.projection = projection;
    }

    //? if >=1.21 {
    static void start(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.client.event.RegisterShadersEvent event) -> {
    //?} else {
    /*static void start(net.minecraftforge.eventbus.api.IEventBus bus) {
        bus.addListener((net.minecraftforge.client.event.RegisterShadersEvent event) -> {
    *///?}
            java.util.Set<String> names = new java.util.LinkedHashSet<>();
            for (Pass pass : passes()) {
                names.add(pass.shader());
                if (pass.picture() != null)
                    names.add(pass.picture().shader());
            }
            for (String name : names)
                try {
                    event.registerShader(new net.minecraft.client.renderer.ShaderInstance(event.getResourceProvider(), id(name), DefaultVertexFormat.NEW_ENTITY), made -> SHADERS.put(name, made));
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
        });
        //? if >=1.21 {
        bus.addListener((net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent event) ->
        //?} else {
        /*bus.addListener((net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent event) ->
        *///?}
                ModernLooks.SKIES.keySet().forEach(world -> event.register(id(world.substring(world.indexOf(':') + 1)), new Dark())));
        //? if >=1.21 {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SceneRenderer::onStage);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderHighlightEvent.Block event) -> {
        //?} else {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(SceneRenderer::onStage);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderHighlightEvent.Block event) -> {
        *///?}
            if (Minecraft.getInstance().level != null && ModernLooks.isUnmarked(Minecraft.getInstance().level.getBlockState(event.getTarget().getBlockPos())))
                event.setCanceled(true);
        });
    }

    private static net.minecraft.resources.ResourceLocation id(String name) {
        //? if >=1.21 {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ModId.ID, name);
        //?} else {
        /*return new net.minecraft.resources.ResourceLocation(ModId.ID, name);
        *///?}
    }

    /** A world whose sky we draw: nothing of the game's, and no mist. */
    private static final class Dark extends net.minecraft.client.renderer.DimensionSpecialEffects {
        Dark() {
            super(Float.NaN, false, SkyType.NONE, false, false);
        }

        @Override
        public Vec3 getBrightnessDependentFogColor(Vec3 colour, float bright) {
            return Vec3.ZERO;
        }

        @Override
        public boolean isFoggyAt(int x, int z) {
            return false;
        }
    }

    //? if >=1.21 {
    private static void onStage(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
        var last = net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL;
        var usual = net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        var first = net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY;
    //?} else {
    /*private static void onStage(net.minecraftforge.client.event.RenderLevelStageEvent event) {
        var last = net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL;
        var usual = net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        var first = net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY;
    *///?}
        LevelPass.remember(event);
        ClientLevel level = Minecraft.getInstance().level;
        // a shader pack has its picture together only at the end of the level
        boolean due = event.getStage() == (ShaderPacks.inUse() ? last : usual);
        SceneSpec sky = event.getStage() == first && level != null ? sky(level) : null;
        if (level == null || !due && sky == null)
            return;
        LevelPass.run(event, (stack, partial) -> {
            Matrix4f turn = LevelPass.turn(event);
            SceneRenderer to = new SceneRenderer(stack.last(), turn, event.getProjectionMatrix());
            Scene.View view = view(level, partial, event.getCamera().getPosition(), turn);
            if (sky != null)
                sky.scene().draw(view, to);
            else
                ModernLooks.SCENES.forEach(spec -> spec.scene().draw(view, to));
        });
    }

    @Override
    public void draw(Pass pass, float x, float y, float z, float half, Consumer<Brush> corners) {
        if (pass.way() == Pass.Way.BENT && !copied(x, y, z, half))
            return;
        if (pass.picture() != null && !PICTURES.containsKey(pass.picture()))
            picture(pass.picture());
        boolean tested = pass.way() == Pass.Way.SOLID || pass.way() == Pass.Way.BLOCKS || pass.way() == Pass.Way.OVER;
        if (!tested)        // the render type that asks for none only leaves the test as it is
            RenderSystem.disableDepthTest();
        drawn(TYPES.computeIfAbsent(pass, Types::of), pose, corners);
        if (!tested)
            RenderSystem.enableDepthTest();
    }

    private static void drawn(net.minecraft.client.renderer.RenderType type, PoseStack.Pose pose, Consumer<Brush> corners) {
        corners.accept(brush(pose, BUFFERS.getBuffer(type)));
        BUFFERS.endBatch(type);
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

    /** False when it is not on the screen. */
    private boolean copied(float x, float y, float z, float half) {
        var main = Minecraft.getInstance().getMainRenderTarget();
        int[] cut = Cut.of(turn.get(new float[16]), projection.get(new float[16]), x, y, z, half, main.width, main.height);
        if (cut == null)
            return false;
        int bound = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if (frame == null || frame.width != main.width || frame.height != main.height) {
            if (frame != null)
                frame.destroyBuffers();
            frame = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            frame.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
        }
        int texture = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D);
        com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_FRAMEBUFFER, bound);
        for (int part : new int[]{frame.getColorTextureId(), frame.getDepthTextureId()}) {
            com.mojang.blaze3d.platform.GlStateManager._bindTexture(part);
            org.lwjgl.opengl.GL11.glCopyTexSubImage2D(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, cut[0], cut[1], cut[0], cut[1], cut[2], cut[3]);
        }
        com.mojang.blaze3d.platform.GlStateManager._bindTexture(texture);
        return true;
    }

    private static void picture(Pass.Picture picture) {
        int bound = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        org.lwjgl.opengl.GL11.glGetIntegerv(org.lwjgl.opengl.GL11.GL_VIEWPORT, viewport);
        TextureTarget target = new TextureTarget(picture.width(), picture.height(), false, Minecraft.ON_OSX);
        target.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
        target.bindWrite(true);
        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        var view = RenderSystem.getModelViewStack();
        //? if >=1.21 {
        view.pushMatrix();
        view.identity();
        //?} else {
        /*view.pushPose();
        view.setIdentity();
        *///?}
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f(), sorting);
        RenderSystem.disableDepthTest();
        drawn(Types.of(new Pass(picture.shader(), Pass.Way.SKY)), new PoseStack().last(), picture.corners());
        RenderSystem.enableDepthTest();
        //? if >=1.21 {
        view.popMatrix();
        //?} else {
        /*view.popPose();
        *///?}
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(projection, sorting);
        com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_FRAMEBUFFER, bound);
        RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        PICTURES.put(picture, target);
    }

    /** The game keeps its render states to those that extend them. */
    private static final class Types extends net.minecraft.client.renderer.RenderStateShard {
        private Types() {
            super("", () -> { }, () -> { });
        }

        static net.minecraft.client.renderer.RenderType of(Pass pass) {
            Pass.Way way = pass.way();
            var state = net.minecraft.client.renderer.RenderType.CompositeState.builder().setShaderState(new ShaderStateShard(() -> SHADERS.get(pass.shader()))).setCullState(NO_CULL)
                    .setDepthTestState(way == Pass.Way.SOLID || way == Pass.Way.BLOCKS || way == Pass.Way.OVER ? LEQUAL_DEPTH_TEST : NO_DEPTH_TEST)
                    .setWriteMaskState(way == Pass.Way.SOLID || way == Pass.Way.BLOCKS ? COLOR_DEPTH_WRITE : COLOR_WRITE);
            if (way == Pass.Way.OVER)
                state.setTransparencyState(TRANSLUCENT_TRANSPARENCY);
            if (way == Pass.Way.BLOCKS)
                state.setTextureState(BLOCK_SHEET);
            if (way == Pass.Way.BENT || pass.picture() != null)
                state.setTextureState(new EmptyTextureStateShard(() -> {
                    TextureTarget read = pass.picture() == null ? frame : PICTURES.get(pass.picture());
                    RenderSystem.setShaderTexture(0, read.getColorTextureId());
                    if (pass.picture() == null)
                        RenderSystem.setShaderTexture(1, read.getDepthTextureId());
                }, () -> { }));
            return net.minecraft.client.renderer.RenderType.create(ModId.ID + "_" + pass.shader() + "_" + way.name().toLowerCase(java.util.Locale.ROOT), DefaultVertexFormat.NEW_ENTITY,
                    com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1 << 16, false, false, state.createCompositeState(false));
        }
    }
    //?}

    //? if >=26.1 {
    /*// what effect.vsh takes for the farthest there is
    private static final int FARTHEST = 1000;
    private final Matrix4f place;
    private final @Nullable Object into;

    private SceneRenderer(Matrix4fc turn, Matrix4fc projection, @Nullable Object into) {
        this.turn = turn;
        this.projection = projection;
        this.place = new Matrix4f(turn);
        this.into = into;
    }

    private static net.minecraft.resources.Identifier id(String name) {
        return net.minecraft.resources.Identifier.fromNamespaceAndPath(ModId.ID, name);
    }

    private static final Map<String, com.mojang.blaze3d.pipeline.RenderPipeline> PIPELINES = new java.util.concurrent.ConcurrentHashMap<>();

    static void start(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent event) -> {
            for (Pass pass : new java.util.LinkedHashSet<>(passes())) {
                if (PIPELINES.containsKey(pass.shader() + pass.way()))
                    continue;       // two scenes share it
                registered(event, pipeline(pass.shader(), pass.way(), false), false);
                if (pass.picture() != null)
                    registered(event, pipeline(pass.picture().shader(), Pass.Way.SKY, true), true);
            }
        });
        var game = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        game.addListener((net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterLevel event) -> onStage(event, null));
        //? if >=26.4 {
        /^game.addListener((net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterOpaqueFeatures event) -> onStage(event, event.getRenderPass()));
        ^///?} else {
        game.addListener((net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterOpaqueFeatures event) -> onStage(event, event));
        //?}
        game.addListener((net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent event) -> {
            if (ModernLooks.isUnmarked(event.getBlockState()))
                event.setCanceled(true);
        });
    }

    // the sky is drawn in the middle of the level, behind all that is solid; the scenes at its end
    private static void onStage(net.neoforged.neoforge.client.event.RenderLevelStageEvent event, @Nullable Object into) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null)
            return;
        SceneSpec sky = sky(level);
        if (into != null && sky == null)
            return;
        var camera = event.getLevelRenderState().cameraRenderState;
        SceneRenderer to = new SceneRenderer(event.getModelViewMatrix(), camera.projectionMatrix, into);
        Scene.View view = view(level, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true), camera.pos, event.getModelViewMatrix());
        if (into != null) {
            sky.scene().draw(view, to);
            return;
        }
        if (sky != null)
            for (Pass pass : sky.passes())
                if (!PICTURES.containsKey(pass.picture()))
                    picture(pass.picture());
        //? if >=26.4 {
        /^if (sky != null && !sky.passes().stream().allMatch(KEPT::containsKey))
            sky.scene().draw(view, to);
        ^///?}
        ModernLooks.SCENES.forEach(spec -> spec.scene().draw(view, to));
    }

    @Override
    public void draw(Pass pass, float x, float y, float z, float half, Consumer<Brush> corners) {
        //? if >=26.4 {
        /^if (pass.way() == Pass.Way.SKY) {
            if (into instanceof RenderPass open)
                kept(open, pass);
            else
                KEPT.computeIfAbsent(pass, p -> Kept.of(corners));
            return;
        }
        var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        ^///?} else {
        var main = Minecraft.getInstance().getMainRenderTarget();
        //?}
        if (pass.way() == Pass.Way.BENT && !copied(main, x, y, z, half) || pass.picture() != null && !PICTURES.containsKey(pass.picture()))
            return;
        TextureTarget reads = pass.way() == Pass.Way.BENT ? frame : pass.picture() == null ? null : PICTURES.get(pass.picture());
        sheet = pass.way() == Pass.Way.BLOCKS;
        drawn(pipeline(pass.shader(), pass.way(), false), main, place, reads, pass.way() == Pass.Way.SKY ? FARTHEST : 0, into, corners);
        sheet = false;
    }

    // what is drawn now reads the sheet of all blocks' pictures
    private static boolean sheet;

    private static Brush brush(VertexConsumer to, int kind) {
        return (x, y, z, rgb, alpha, u, v, mode, value, nx, ny, nz) -> to.addVertex(x, y, z).setColor(rgb >> 16 & 0xff, rgb >> 8 & 0xff, rgb & 0xff, alpha)
                .setUv(u, v).setUv1(kind == 0 ? mode : kind, value).setUv2(0, 0).setNormal(nx, ny, nz);
    }

    private boolean copied(com.mojang.blaze3d.pipeline.RenderTarget main, float x, float y, float z, float half) {
        // the picture sways with the player's steps, which this projection does not know of
        int[] cut = Cut.of(turn.get(new float[16]), projection.get(new float[16]), x, y, z, half * 1.1f + 0.2f, main.width, main.height);
        if (cut == null)
            return false;
        if (frame == null || frame.width != main.width || frame.height != main.height) {
            if (frame != null)
                frame.destroyBuffers();
            frame = target(main.width, main.height, main);
        }
        // Not every device counts its rows from below. And all from the corner on: 26.1 takes the width and the height for the far corner.
        int wide = cut[0] + cut[2], high = Math.max(cut[1] + cut[3], main.height - cut[1]);
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(main.getColorTexture(), frame.getColorTexture(), 0, 0, 0, 0, 0, wide, high);
        encoder.copyTextureToTexture(main.getDepthTexture(), frame.getDepthTexture(), 0, 0, 0, 0, 0, wide, high);
        return true;
    }

    private static void picture(Pass.Picture picture) {
        TextureTarget target = target(picture.width(), picture.height(), null);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(Flat.MATRIX.getBuffer(new Matrix4f()), com.mojang.blaze3d.ProjectionType.ORTHOGRAPHIC);
        drawn(pipeline(picture.shader(), Pass.Way.SKY, true), target, new Matrix4f(), null, 0, null, picture.corners());
        RenderSystem.restoreProjectionMatrix();
        PICTURES.put(picture, target);
    }

    // not before the first picture: while the mod starts there is no device yet
    private static final class Flat {
        static final net.minecraft.client.renderer.ProjectionMatrixBuffer MATRIX = new net.minecraft.client.renderer.ProjectionMatrixBuffer(ModId.ID + " flat");
    }

    //? if >=26.4 {
    /^// The middle of the level is one open render pass, and nothing can be sent to the device then: a sky's corners are kept there from the frame before.
    private record Kept(com.mojang.renderpearl.api.buffers.GpuBuffer corners, int indices) {
        static Kept of(Consumer<Brush> corners) {
            try (var bytes = new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 12)) {
                var building = new com.mojang.blaze3d.vertex.BufferBuilder(bytes, com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY);
                corners.accept(brush(building, FARTHEST));
                try (var mesh = building.buildOrThrow()) {
                    int indices = mesh.drawState().indexCount();
                    RenderSystem.getSequentialBuffer(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS).getBuffer(indices);
                    return new Kept(RenderSystem.getDevice().createBuffer(() -> ModId.ID + " sky", com.mojang.renderpearl.api.buffers.GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer()), indices);
                }
            }
        }
    }

    private static final Map<Pass, Kept> KEPT = new HashMap<>();

    private void kept(RenderPass open, Pass pass) {
        Kept kept = KEPT.get(pass);
        TextureTarget reads = PICTURES.get(pass.picture());
        if (kept == null || reads == null)
            return;
        var sequence = RenderSystem.getSequentialBuffer(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS);
        ready(open, pipeline(pass.shader(), pass.way(), false), reads, RenderSystem.getDynamicUniforms().writeTransform(place, new org.joml.Vector4f(1, 1, 1, 1)));
        open.setVertexBuffer(0, kept.corners().slice());
        open.setIndexBuffer(sequence.getBuffer(kept.indices()), sequence.type());
        open.drawIndexed(kept.indices(), 1, 0, 0, 0);
    }

    private static final net.minecraft.client.renderer.StagedVertexBuffer CORNERS = new net.minecraft.client.renderer.StagedVertexBuffer(() -> ModId.ID + " scenes", 1 << 18);

    private static TextureTarget target(int width, int height, com.mojang.blaze3d.pipeline.@Nullable RenderTarget like) {
        return new TextureTarget(ModId.ID + " scene", width, height, com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, like == null ? null : like.getDepthTexture().getFormat());
    }

    private static void registered(net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent event, com.mojang.blaze3d.pipeline.RenderPipeline pipeline, boolean alone) {
        event.registerDynamicPipelines((to, context) -> to.register(pipeline, alone ? net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY : net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH));
    }

    private static com.mojang.blaze3d.pipeline.RenderPipeline pipeline(String shader, Pass.Way way, boolean alone) {
        return PIPELINES.computeIfAbsent(shader + way, name -> {
            boolean tested = way != Pass.Way.BENT && !alone, reads = way == Pass.Way.BENT || way == Pass.Way.BLOCKS || way == Pass.Way.SKY && !alone;
            var builder = com.mojang.blaze3d.pipeline.RenderPipeline.builder().withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.GLOBALS)
                    .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION).withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
                    .withVertexBinding(0, DefaultVertexFormat.ENTITY).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS)
                    .withVertexShader(id("core/" + shader)).withFragmentShader(id("core/" + shader)).withCull(false);
            if (reads)
                builder.withBindGroupLayout(way == Pass.Way.BENT ? net.minecraft.client.renderer.BindGroupLayouts.SAMPLER0_SAMPLER1 : net.minecraft.client.renderer.BindGroupLayouts.SAMPLER0);
            if (!alone)
                builder.withDepthStencilState(new com.mojang.renderpearl.api.pipeline.DepthStencilState(tested ? com.mojang.renderpearl.api.pipeline.DepthStencilState.DEFAULT.depthTest()
                        : com.mojang.renderpearl.api.pipeline.CompareOp.ALWAYS_PASS, way == Pass.Way.SOLID || way == Pass.Way.BLOCKS));
            builder.withColorTargetState(way == Pass.Way.OVER ? new com.mojang.renderpearl.api.pipeline.ColorTargetState(BlendFunction.TRANSLUCENT) : com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT);
            return builder.withLocation(id("pipeline/scene_" + shader + "_" + way.name().toLowerCase(java.util.Locale.ROOT))).build();
        });
    }

    private static void drawn(com.mojang.blaze3d.pipeline.RenderPipeline pipeline, com.mojang.blaze3d.pipeline.RenderTarget target, Matrix4f place, @Nullable TextureTarget reads, int kind,
                              @Nullable Object into, Consumer<Brush> corners) {
        var draw = CORNERS.appendDraw(DefaultVertexFormat.ENTITY, com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS);
        corners.accept(brush(CORNERS.getVertexBuilder(draw), kind));
        CORNERS.upload();
        var info = CORNERS.getExecuteInfo(draw);
        if (info != null) {
            var transforms = RenderSystem.getDynamicUniforms().writeTransform(place, new org.joml.Vector4f(1, 1, 1, 1));
            try (RenderPass pass = target.hasDepth()
                        ? RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> ModId.ID + " scene", net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH,
                                target.getColorTextureView(), java.util.Optional.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty())
                        : RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> ModId.ID + " picture", net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY,
                                target.getColorTextureView(), java.util.Optional.empty())) {
                    drawn(pass, pipeline, reads, transforms, info);
                }
        }
        CORNERS.endFrame();
    }

    private static void drawn(RenderPass pass, com.mojang.blaze3d.pipeline.RenderPipeline pipeline, @Nullable TextureTarget reads, com.mojang.renderpearl.api.buffers.GpuBufferSlice transforms,
                              net.minecraft.client.renderer.StagedVertexBuffer.ExecuteInfo info) {
        ready(pass, pipeline, reads, transforms);
        var indices = info.indexBuffer();
        pass.setVertexBuffer(0, info.vertexBuffer().slice());
        pass.setIndexBuffer(indices, info.indexType());
        pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
    }

    private static void ready(RenderPass pass, com.mojang.blaze3d.pipeline.RenderPipeline pipeline, @Nullable TextureTarget reads, com.mojang.renderpearl.api.buffers.GpuBufferSlice transforms) {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        if (sheet)
            pass.setUniform("Sampler0", Minecraft.getInstance().getTextureManager().getTexture(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).textureView(), RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.NEAREST));
        if (reads != null) {
            var samplers = RenderSystem.getSamplerCache();
            pass.setUniform("Sampler0", reads.getColorTextureView(), samplers.getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR));
            if (reads.hasDepth())
                pass.setUniform("Sampler1", reads.getDepthTextureView(), samplers.getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.NEAREST));
        }
    }
    ^///?} else {
    private static final com.mojang.blaze3d.vertex.ByteBufferBuilder BYTES = new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 18);

    private static TextureTarget target(int width, int height, com.mojang.blaze3d.pipeline.@Nullable RenderTarget like) {
        return new TextureTarget(ModId.ID + " scene", width, height, like != null, like != null && like.useStencil);
    }

    private static void registered(net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent event, com.mojang.blaze3d.pipeline.RenderPipeline pipeline, boolean alone) {
        event.registerPipeline(pipeline);
    }

    private static com.mojang.blaze3d.pipeline.RenderPipeline pipeline(String shader, Pass.Way way, boolean alone) {
        return PIPELINES.computeIfAbsent(shader + way, name -> {
            var builder = com.mojang.blaze3d.pipeline.RenderPipeline.builder(net.minecraft.client.renderer.RenderPipelines.MATRICES_PROJECTION_SNIPPET, net.minecraft.client.renderer.RenderPipelines.GLOBALS_SNIPPET)
                    .withVertexFormat(DefaultVertexFormat.ENTITY, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS).withVertexShader(id("core/" + shader)).withFragmentShader(id("core/" + shader)).withCull(false);
            if (way == Pass.Way.BENT || way == Pass.Way.BLOCKS || way == Pass.Way.SKY && !alone)
                builder.withSampler("Sampler0");
            if (way == Pass.Way.BENT)
                builder.withSampler("Sampler1");
            builder.withDepthStencilState(way == Pass.Way.BENT || alone ? java.util.Optional.empty()
                    : java.util.Optional.of(new com.mojang.blaze3d.pipeline.DepthStencilState(com.mojang.blaze3d.pipeline.DepthStencilState.DEFAULT.depthTest(), way == Pass.Way.SOLID || way == Pass.Way.BLOCKS)));
            builder.withColorTargetState(way == Pass.Way.OVER ? new com.mojang.blaze3d.pipeline.ColorTargetState(com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT) : com.mojang.blaze3d.pipeline.ColorTargetState.DEFAULT);
            return builder.withLocation(id("pipeline/scene_" + shader + "_" + way.name().toLowerCase(java.util.Locale.ROOT))).build();
        });
    }

    private static void drawn(com.mojang.blaze3d.pipeline.RenderPipeline pipeline, com.mojang.blaze3d.pipeline.RenderTarget target, Matrix4f place, @Nullable TextureTarget reads, int kind,
                              @Nullable Object into, Consumer<Brush> corners) {
        var mode = com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS;
        var building = new com.mojang.blaze3d.vertex.BufferBuilder(BYTES, mode, DefaultVertexFormat.ENTITY);
        corners.accept(brush(building, kind));
        try (var mesh = building.build()) {
            if (mesh == null)
                return;
            var transforms = RenderSystem.getDynamicUniforms().writeTransform(place, new org.joml.Vector4f(1, 1, 1, 1), new org.joml.Vector3f(), new Matrix4f());
            var vertices = DefaultVertexFormat.ENTITY.uploadImmediateVertexBuffer(mesh.vertexBuffer());
            var sequence = RenderSystem.getSequentialBuffer(mode);
            var indices = sequence.getBuffer(mesh.drawState().indexCount());
            try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> ModId.ID + " scene", target.getColorTextureView(), java.util.OptionalInt.empty(),
                    target.useDepth ? target.getDepthTextureView() : null, java.util.OptionalDouble.empty())) {
                pass.setPipeline(pipeline);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                if (sheet)
                    pass.bindTexture("Sampler0", Minecraft.getInstance().getTextureManager().getTexture(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.NEAREST));
                if (reads != null) {
                    var samplers = RenderSystem.getSamplerCache();
                    pass.bindTexture("Sampler0", reads.getColorTextureView(), samplers.getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR));
                    if (reads.useDepth)
                        pass.bindTexture("Sampler1", reads.getDepthTextureView(), samplers.getClampToEdge(com.mojang.blaze3d.textures.FilterMode.NEAREST));
                }
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(indices, sequence.type());
                pass.drawIndexed(0, 0, mesh.drawState().indexCount(), 1);
            }
        }
    }
    //?}
    *///?}
}
