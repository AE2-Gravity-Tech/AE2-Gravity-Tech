package com.lumina.bridge.legacy;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Canvas;
import com.lumina.bridge.effect.Cut;
import com.lumina.bridge.effect.Pass;
import com.lumina.bridge.effect.Scene;
import com.lumina.bridge.effect.SceneSpec;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.IRenderHandler;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
//? if >=1.8 {
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
//?} else {
/*import cpw.mods.fml.common.eventhandler.SubscribeEvent;
*///?}

/** Draws the mod's {@link Scene}s. On the player's computer. */
public final class SceneRenderer implements Canvas {
    private static final EffectRenderer CORNERS = new EffectRenderer();
    private static final Map<String, EffectRenderer.Program> PROGRAMS = new HashMap<>();
    /** Pictures that are drawn once. */
    private static final Map<Pass.Picture, Framebuffer> PICTURES = new HashMap<>();
    /** The picture up to now, or part of it, for a pass that bends it: its colours, and how far all is. */
    private static int colours, depths, width, height;

    private float[] turn, projection, eye;
    private float seconds;

    /** The game's events, and the skies. */
    public SceneRenderer() {
    }

    // ── when ──

    @SubscribeEvent
    public void drawn(RenderWorldLastEvent event) {
        //? if >=1.8 {
        draw(LegacyLooks.SCENES, event.getPartialTicks());
        //?} else {
        /*draw(LegacyLooks.SCENES, event.partialTicks);
        *///?}
    }

    /** No lines round what bends the picture: it would bend them. */
    @SubscribeEvent
    public void pointedAt(DrawBlockHighlightEvent event) {
        WorldClient world = world();
        //? if >=1.8 {
        if (event.getTarget() == null || event.getTarget().getBlockPos() == null)
            return;
        Block block = world.getBlockState(event.getTarget().getBlockPos()).getBlock();
        //?} else {
        /*Block block = world.getBlock(event.target.blockX, event.target.blockY, event.target.blockZ);
        *///?}
        BlockSpec spec = Ours.of(block);
        if (spec != null && spec.nature().shape() == BlockSpec.Shape.CORE)
            event.setCanceled(true);
    }

    static IRenderHandler sky(SceneSpec spec) {
        SceneRenderer to = new SceneRenderer();
        return new IRenderHandler() {
            @Override
            public void render(float partial, WorldClient world, Minecraft game) {
                to.draw(java.util.Collections.singletonList(spec), partial);
            }
        };
    }

    private static WorldClient world() {
        //? if >=1.8 {
        return Minecraft.getMinecraft().world;
        //?} else {
        /*return Minecraft.getMinecraft().theWorld;
        *///?}
    }

    private static Collection<Pos> seen(String id) {
        List<Pos> out = new ArrayList<>();
        for (Object each : world().loadedTileEntityList)
            if (each instanceof MachineTile tile && !tile.isInvalid() && (ModId.ID + ":" + tile.spec().id()).equals(id))
                out.add(tile.pos());
        return out;
    }

    private void draw(List<SceneSpec> scenes, float partial) {
        WorldClient world = world();
        //? if >=1.8 {
        Entity from = Minecraft.getMinecraft().getRenderViewEntity();
        //?} else {
        /*Entity from = Minecraft.getMinecraft().renderViewEntity;
        *///?}
        if (world == null || from == null || scenes.isEmpty())
            return;
        turn = CORNERS.matrix(GL11.GL_MODELVIEW_MATRIX);
        projection = CORNERS.matrix(GL11.GL_PROJECTION_MATRIX);
        eye = EffectRenderer.eye(turn);
        double time = world.getTotalWorldTime() + (double) partial;
        seconds = (float) (time % 24_000 / 20);
        //? if >=1.8 {
        String name = LegacyLand.name(world.provider.getDimension());
        //?} else {
        /*String name = LegacyLand.name(world.provider.dimensionId);
        *///?}
        Scene.View view = new Scene.View(name, time, from.lastTickPosX + (from.posX - from.lastTickPosX) * partial + eye[0], from.lastTickPosY + (from.posY - from.lastTickPosY) * partial + eye[1],
                from.lastTickPosZ + (from.posZ - from.lastTickPosZ) * partial + eye[2], new float[]{turn[0], turn[4], turn[8]}, new float[]{turn[1], turn[5], turn[9]}, LegacyStructures::picture, SceneRenderer::seen);
        int before = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM), unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_VIEWPORT_BIT);
        GL11.glPushClientAttrib(GL11.GL_CLIENT_VERTEX_ARRAY_BIT);
        try {
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            for (SceneSpec spec : scenes)
                spec.scene().draw(view, this);
        } finally {
            GL20.glUseProgram(before);
            GL11.glPopClientAttrib();
            GL11.glPopAttrib();
            GL13.glActiveTexture(unit);
        }
    }

    // ── how ──

    @Override
    public void draw(Pass pass, float x, float y, float z, float half, Consumer<Brush> corners) {
        if (pass.way() == Pass.Way.BENT && !copied(x, y, z, half))
            return;
        if (pass.picture() != null) {
            if (!PICTURES.containsKey(pass.picture()))
                picture(pass.picture());
            bind(0, PICTURES.get(pass.picture()).framebufferTexture);
        } else if (pass.way() == Pass.Way.BENT) {
            bind(1, depths);
            bind(0, colours);
        }
        if (pass.way() == Pass.Way.BLOCKS)
            //? if >=1.8 {
            bind(0, Minecraft.getMinecraft().getTextureMapBlocks().getGlTextureId());
            //?} else {
            /*bind(0, Minecraft.getMinecraft().getTextureManager().getTexture(net.minecraft.client.renderer.texture.TextureMap.locationBlocksTexture).getGlTextureId());
            *///?}
        drawn(pass.shader(), pass.way(), eye, corners);
    }

    private static void bind(int unit, int texture) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
    }

    private void drawn(String shader, Pass.Way way, float[] from, Consumer<Brush> corners) {
        EffectRenderer.Program program = PROGRAMS.computeIfAbsent(shader, EffectRenderer::program);
        if (program.id == 0)
            return;
        GL20.glUseProgram(program.id);
        GL20.glUniform1f(program.time, seconds / EffectRenderer.DAY);
        GL20.glUniform3f(program.eye, from[0], from[1], from[2]);
        if (program.size >= 0)
            GL20.glUniform2f(program.size, width, height);
        set(GL11.GL_DEPTH_TEST, way == Pass.Way.SOLID || way == Pass.Way.BLOCKS || way == Pass.Way.OVER);
        set(GL11.GL_BLEND, way == Pass.Way.OVER);
        GL11.glDepthMask(way == Pass.Way.SOLID || way == Pass.Way.BLOCKS);
        corners.accept(CORNERS.brush(from[0], from[1], from[2]));
        CORNERS.send();
    }

    private static void set(int what, boolean on) {
        if (on)
            GL11.glEnable(what);
        else
            GL11.glDisable(what);
    }

    /** False when it is not on the screen. */
    private boolean copied(float x, float y, float z, float half) {
        Minecraft game = Minecraft.getMinecraft();
        int[] cut = Cut.of(turn, projection, x, y, z, half, game.displayWidth, game.displayHeight);
        if (cut == null)
            return false;
        if (width != game.displayWidth || height != game.displayHeight) {
            width = game.displayWidth;
            height = game.displayHeight;
            colours = texture(colours, GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, GL11.GL_LINEAR);
            depths = texture(depths, GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, GL11.GL_NEAREST);
        }
        for (int part : new int[]{colours, depths}) {
            bind(0, part);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, cut[0], cut[1], cut[0], cut[1], cut[2], cut[3]);
        }
        return true;
    }

    private static int texture(int old, int kept, int of, int as, int filter) {
        int out = old != 0 ? old : GL11.glGenTextures();
        bind(0, out);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, kept, width, height, 0, of, as, (ByteBuffer) null);
        return out;
    }

    private void picture(Pass.Picture picture) {
        Framebuffer target = new Framebuffer(picture.width(), picture.height(), false);
        target.setFramebufferFilter(GL11.GL_LINEAR);
        target.bindFramebuffer(true);
        for (int matrix : new int[]{GL11.GL_PROJECTION, GL11.GL_MODELVIEW}) {
            GL11.glMatrixMode(matrix);
            GL11.glPushMatrix();
            GL11.glLoadIdentity();
        }
        drawn(picture.shader(), Pass.Way.SKY, new float[3], picture.corners());
        for (int matrix : new int[]{GL11.GL_PROJECTION, GL11.GL_MODELVIEW}) {
            GL11.glMatrixMode(matrix);
            GL11.glPopMatrix();
        }
        Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
        PICTURES.put(picture, target);
    }
}
