package com.lumina.bridge.modern.client;

import com.lumina.bridge.effect.Mark;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
//? if >=26.1 {
/*import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
*///?} else {
import com.lumina.bridge.ModId;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

import java.util.OptionalDouble;
//?}
//? if >=1.21 && <26.1 {
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
//?}
//? if <1.21 {
/*import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
*///?}

/** Draws the {@link Mark}s of the moment, through walls. */
final class Marks {
    private static final int FILL = 0x38, EDGE = 0xE6;

    private Marks() {
    }

    //? if >=26.1 {
    /*static void start() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            if (Mark.shown().isEmpty() || Minecraft.getInstance().level == null)
                return;
            try (var kept = Minecraft.getInstance().collectPerTickGizmos()) {
                for (Mark m : Mark.shown())
                    (m.line() ? Gizmos.line(new Vec3(m.x0(), m.y0(), m.z0()), new Vec3(m.x1(), m.y1(), m.z1()), EDGE << 24 | m.rgb(), 2)
                            : Gizmos.cuboid(new AABB(m.x0(), m.y0(), m.z0(), m.x1(), m.y1(), m.z1()), GizmoStyle.strokeAndFill(EDGE << 24 | m.rgb(), 2, FILL << 24 | m.rgb())))
                            .setAlwaysOnTop();
            }
        });
    }
    *///?} else {
    /** The game keeps its render states to those that extend them. */
    private static final class Types extends RenderStateShard {
        private Types() {
            super("", () -> { }, () -> { });
        }

        static final RenderType FACES = RenderType.create(ModId.ID + "_mark_faces", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 12, false, true,
                RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(NO_DEPTH_TEST)
                        .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));
        static final RenderType EDGES = RenderType.create(ModId.ID + "_mark_edges", DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1 << 12, false, true,
                RenderType.CompositeState.builder().setShaderState(RENDERTYPE_LINES_SHADER).setLineState(new LineStateShard(OptionalDouble.of(2)))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL)
                        .createCompositeState(false));
    }

    // its own: a mod may hold back what is drawn through the game's
    //? if >=1.21 {
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 15));
    //?} else {
    /*private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.BufferBuilder(1 << 15));
    *///?}

    static void start() {
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener(Marks::onStage);
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener(Marks::onStage);
        *///?}
    }

    /** Whether they wait for the end of the level, as with a shader pack all of ours does. */
    static boolean areLate() {
        return !Mark.shown().isEmpty() && ShaderPacks.inUse();
    }

    private static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || Mark.shown().isEmpty() || areLate())
            return;
        //? if >=1.21 {
        draw(new PoseStack(), event.getCamera().getPosition());
        //?} else {
        /*draw(event.getPoseStack(), event.getCamera().getPosition());
        *///?}
    }

    static void draw(PoseStack stack, Vec3 eye) {
        PoseStack.Pose pose = stack.last();
        // the render type that asks for none only leaves the test as it is
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        VertexConsumer to = BUFFERS.getBuffer(Types.FACES);
        for (Mark m : Mark.shown())
            for (double[] c : m.faces())
                //? if >=1.21 {
                to.addVertex(pose, (float) (c[0] - eye.x), (float) (c[1] - eye.y), (float) (c[2] - eye.z)).setColor(FILL << 24 | m.rgb());
                //?} else {
                /*to.vertex(pose.pose(), (float) (c[0] - eye.x), (float) (c[1] - eye.y), (float) (c[2] - eye.z)).color(FILL << 24 | m.rgb()).endVertex();
                *///?}
        BUFFERS.endBatch(Types.FACES);
        to = BUFFERS.getBuffer(Types.EDGES);
        for (Mark m : Mark.shown()) {
            double[][] ends = m.edges();
            for (int i = 0; i < ends.length; i++) {
                double[] a = ends[i & ~1], b = ends[i | 1], c = ends[i];
                double x = b[0] - a[0], y = b[1] - a[1], z = b[2] - a[2], length = Math.max(1e-6, Math.sqrt(x * x + y * y + z * z));
                //? if >=1.21 {
                to.addVertex(pose, (float) (c[0] - eye.x), (float) (c[1] - eye.y), (float) (c[2] - eye.z)).setColor(EDGE << 24 | m.rgb())
                        .setNormal(pose, (float) (x / length), (float) (y / length), (float) (z / length));
                //?} else {
                /*to.vertex(pose.pose(), (float) (c[0] - eye.x), (float) (c[1] - eye.y), (float) (c[2] - eye.z)).color(EDGE << 24 | m.rgb())
                        .normal(pose.normal(), (float) (x / length), (float) (y / length), (float) (z / length)).endVertex();
                *///?}
            }
        }
        BUFFERS.endBatch(Types.EDGES);
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
    }
    //?}
}
