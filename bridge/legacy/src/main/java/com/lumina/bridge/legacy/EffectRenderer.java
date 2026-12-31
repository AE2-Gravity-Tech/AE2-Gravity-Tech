package com.lumina.bridge.legacy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.io.IOUtils;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;

import com.lumina.bridge.ModId;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Effect;
import com.lumina.bridge.effect.EffectSpec;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
//? if >=1.8 {
import net.minecraftforge.fml.client.registry.ClientRegistry;
//?} else {
/*import cpw.mods.fml.client.registry.ClientRegistry;
*///?}

/** Draws the {@link Effect} of a machine whose structure is formed. These games have no shaders for the world, so all of it is done here. */
//? if >=1.8 {
final class EffectRenderer extends TileEntitySpecialRenderer<MachineTile> {
//?} else {
/*final class EffectRenderer extends TileEntitySpecialRenderer {
*///?}
    /** The time starts anew after a day, which no movement shows, so that it stays exact. */
    private static final long LONGEST = 1_728_000;
    private static final float TICKS = 20;
    /** The shaders count time as newer games do, in parts of a day of 24,000 ticks. */
    static final float DAY = 1200;
    /** Of a corner, in fours of bytes: place 3, colour 1, coordinates 2, mode, value, normal 3. */
    private static final int WORDS = 11, COLOUR = 3, OWN = 4, NORMAL = 8, BYTES = 4;

    static final class Program {
        int id;
        int time, eye, size;
    }

    private final Map<String, Program> programs = new HashMap<>();
    private final FloatBuffer matrix = direct(16).asFloatBuffer();
    private int[] corners = new int[WORDS * 4096];
    private int used;
    private ByteBuffer sent = direct(0);

    static void start() {
        ClientRegistry.bindTileEntitySpecialRenderer(MachineTile.class, new EffectRenderer());
    }

    private static ByteBuffer direct(int words) {
        return ByteBuffer.allocateDirect(words * BYTES).order(ByteOrder.nativeOrder());
    }

    //? if >=1.8 {
    @Override
    public void render(MachineTile machine, double x, double y, double z, float partial, int cracks, float alpha) {
        draw(machine, x, y, z, partial);
    }

    /** The block may be far below what it draws. */
    @Override
    public boolean isGlobalRenderer(MachineTile machine) {
        return machine.spec().effect() != null;
    }
    //?} else {
    /*@Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partial) {
        draw((MachineTile) tile, x, y, z, partial);
    }
    *///?}

    private void draw(MachineTile machine, double x, double y, double z, float partial) {
        EffectSpec spec = machine.spec().effect();
        if (spec == null || !spec.effect().isOn() || machine.level() == null || !machine.looksFormed())
            return;
        Program program = programs.computeIfAbsent(spec.shader(), EffectRenderer::program);
        if (program.id == 0)
            return;
        float seconds = (machine.level().getTotalWorldTime() % LONGEST + partial) / TICKS;
        float[] eye = eye(matrix(GL11.GL_MODELVIEW_MATRIX));
        float mx = (float) x + 0.5f, my = (float) y + 0.5f, mz = (float) z + 0.5f;

        int before = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glPushClientAttrib(GL11.GL_CLIENT_VERTEX_ARRAY_BIT);
        try {
            GL20.glUseProgram(program.id);
            GL20.glUniform1f(program.time, seconds / DAY);
            GL20.glUniform3f(program.eye, eye[0], eye[1], eye[2]);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            for (Effect.Layer layer : Effect.Layer.values()) {
                spec.draw(layer, machine.front(), seconds, machine.looksWorking(), machine.shown(), eye[0] - mx, eye[1] - my, eye[2] - mz, brush(mx, my, mz));
                boolean solid = layer == Effect.Layer.SOLID;
                GL11.glDepthMask(solid);
                if (solid) {
                    GL11.glDisable(GL11.GL_BLEND);
                } else {
                    GL11.glEnable(GL11.GL_BLEND);
                    GL11.glBlendFunc(GL11.GL_SRC_ALPHA, layer == Effect.Layer.OVER ? GL11.GL_ONE_MINUS_SRC_ALPHA : GL11.GL_ONE);
                }
                send();
            }
        } finally {
            GL20.glUseProgram(before);
            GL11.glPopClientAttrib();
            GL11.glPopAttrib();
        }
    }

    /** Column by column. */
    float[] matrix(int which) {
        matrix.clear();
        GL11.glGetFloat(which, matrix);
        float[] out = new float[16];
        matrix.get(out);
        return out;
    }

    /** The matrix turns, and moves from the player's feet to the eye: where is that? */
    static float[] eye(float[] matrix) {
        float[] eye = new float[3];
        for (int i = 0; i < 3; i++)
            for (int k = 0; k < 3; k++)
                eye[i] -= matrix[i * 4 + k] * matrix[12 + k];
        return eye;
    }

    /** The next to {@link #send}, so far from the matrix's zero. */
    Brush brush(float mx, float my, float mz) {
        return (x, y, z, rgb, alpha, u, v, mode, value, nx, ny, nz) -> {
            if (used + WORDS > corners.length)
                corners = Arrays.copyOf(corners, corners.length * 2);
            int at = used;
            corners[at] = Float.floatToRawIntBits(mx + x);
            corners[at + 1] = Float.floatToRawIntBits(my + y);
            corners[at + 2] = Float.floatToRawIntBits(mz + z);
            // red first in memory
            corners[at + COLOUR] = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN ? alpha << 24 | (rgb & 0xff) << 16 | rgb & 0xff00 | rgb >> 16 & 0xff : rgb << 8 | alpha;
            corners[at + OWN] = Float.floatToRawIntBits(u);
            corners[at + OWN + 1] = Float.floatToRawIntBits(v);
            corners[at + OWN + 2] = Float.floatToRawIntBits(mode);
            corners[at + OWN + 3] = Float.floatToRawIntBits(value);
            corners[at + NORMAL] = Float.floatToRawIntBits(nx);
            corners[at + NORMAL + 1] = Float.floatToRawIntBits(ny);
            corners[at + NORMAL + 2] = Float.floatToRawIntBits(nz);
            used += WORDS;
        };
    }

    void send() {
        if (used == 0)
            return;     // nothing of this layer now
        if (sent.capacity() < used * BYTES)
            sent = direct(corners.length);
        sent.clear();
        IntBuffer words = sent.asIntBuffer();
        words.put(corners, 0, used);
        int stride = WORDS * BYTES;
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL13.glClientActiveTexture(GL13.GL_TEXTURE1);
        GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GL13.glClientActiveTexture(GL13.GL_TEXTURE0);
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
        GL11.glVertexPointer(3, stride, from(0).asFloatBuffer());
        GL11.glColorPointer(4, true, stride, from(COLOUR));
        GL11.glTexCoordPointer(4, stride, from(OWN).asFloatBuffer());
        GL11.glNormalPointer(stride, from(NORMAL).asFloatBuffer());
        GL11.glDrawArrays(GL11.GL_QUADS, 0, used / WORDS);
        used = 0;
    }

    private ByteBuffer from(int word) {
        ByteBuffer part = sent.duplicate().order(ByteOrder.nativeOrder());
        part.position(word * BYTES);
        return part.slice().order(ByteOrder.nativeOrder());
    }

    // ── its program ──

    /** One without a number when this computer cannot make it: the hub has no holes then, and the log says why. */
    static Program program(String shader) {
        Program out = new Program();
        try {
            int program = GL20.glCreateProgram();
            GL20.glAttachShader(program, part(GL20.GL_VERTEX_SHADER, shader + ".vsh"));
            GL20.glAttachShader(program, part(GL20.GL_FRAGMENT_SHADER, shader + ".fsh"));
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
                throw new IOException(GL20.glGetProgramInfoLog(program, 4096));
            out.id = program;
            out.time = GL20.glGetUniformLocation(program, "GameTime");
            out.eye = GL20.glGetUniformLocation(program, "Eye");
            out.size = GL20.glGetUniformLocation(program, "Size");
            int before = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            GL20.glUseProgram(program);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "Sampler0"), 0);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "Sampler1"), 1);
            GL20.glUseProgram(before);
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger(ModId.ID).warn("the effect " + shader + " cannot be drawn", e);
        }
        return out;
    }

    private static int part(int type, String name) throws IOException {
        int part = GL20.glCreateShader(type);
        try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(new ResourceLocation(ModId.ID, "shaders/" + name)).getInputStream()) {
            GL20.glShaderSource(part, new String(IOUtils.toByteArray(in), StandardCharsets.UTF_8));
        }
        GL20.glCompileShader(part);
        if (GL20.glGetShaderi(part, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE)
            throw new IOException(name + ": " + GL20.glGetShaderInfoLog(part, 4096));
        return part;
    }
}
