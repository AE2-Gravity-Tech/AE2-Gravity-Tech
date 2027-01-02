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

/** Draws the {@link Mark}s of the moment. */
final class Marks {
    /** So much nearer to the eye than they are: what lies on the side of a block is not lost in it. */
    private static final double NEARER = 0.999;

    private Marks() {
    }

    //? if >=26.1 {
    /*private static Vec3 nearer(double x, double y, double z, Vec3 eye) {
        return new Vec3(x, y, z).subtract(eye).scale(NEARER).add(eye);
    }

    static void start() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            Held.tick();
            if (Mark.shown().isEmpty() || Minecraft.getInstance().level == null)
                return;
            Vec3 eye = Minecraft.getInstance().player.getEyePosition();
            try (var kept = Minecraft.getInstance().collectPerTickGizmos()) {
                for (Mark m : Mark.shown()) {
                    Vec3 from = nearer(m.x0(), m.y0(), m.z0(), eye), to = nearer(m.x1(), m.y1(), m.z1(), eye);
                    GizmoStyle style = m.fill() == 0 ? GizmoStyle.stroke(m.edge() << 24 | m.rgb(), 2) : m.edge() == 0 ? GizmoStyle.fill(m.fill() << 24 | m.rgb())
                            : GizmoStyle.strokeAndFill(m.edge() << 24 | m.rgb(), 2, m.fill() << 24 | m.rgb());
                    var shown = m.line() ? Gizmos.line(from, to, m.edge() << 24 | m.rgb(), 2) : Gizmos.cuboid(new AABB(from, to), style);
                    if (m.through())
                        shown.setAlwaysOnTop();
                }
            }
        });
    }
    *///?} else {
    /** The game keeps its render states to those that extend them. */
    private static final class Types extends RenderStateShard {
        private Types() {
            super("", () -> { }, () -> { });
        }

        static final RenderType FACES = faces("faces", NO_DEPTH_TEST), SEEN_FACES = faces("seen_faces", LEQUAL_DEPTH_TEST);
        static final RenderType EDGES = edges("edges", NO_DEPTH_TEST), SEEN_EDGES = edges("seen_edges", LEQUAL_DEPTH_TEST);

        private static RenderType faces(String name, DepthTestStateShard depth) {
            return RenderType.create(ModId.ID + "_mark_" + name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 12, false, true,
                    RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(depth)
                            .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));
        }

        private static RenderType edges(String name, DepthTestStateShard depth) {
            return RenderType.create(ModId.ID + "_mark_" + name, DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1 << 12, false, true,
                    RenderType.CompositeState.builder().setShaderState(RENDERTYPE_LINES_SHADER).setLineState(new LineStateShard(OptionalDouble.of(2)))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(depth).setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL)
                            .createCompositeState(false));
        }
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
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> Held.tick());
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener(Marks::onStage);
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
            if (event.phase == net.minecraftforge.event.TickEvent.Phase.END)
                Held.tick();
        });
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
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        draw(stack.last(), eye, false, Types.SEEN_FACES, Types.SEEN_EDGES);
        // the render type that asks for none only leaves the test as it is
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        draw(stack.last(), eye, true, Types.FACES, Types.EDGES);
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
    }

    private static void draw(PoseStack.Pose pose, Vec3 at, boolean through, RenderType faces, RenderType edges) {
        java.util.List<Mark> marks = Mark.shown().stream().filter(m -> m.through() == through).toList();
        if (marks.isEmpty())
            return;
        VertexConsumer to = BUFFERS.getBuffer(faces);
        for (Mark m : marks)
            for (double[] c : m.fill() == 0 ? new double[0][] : m.faces())
                //? if >=1.21 {
                to.addVertex(pose, (float) ((c[0] - at.x) * NEARER), (float) ((c[1] - at.y) * NEARER), (float) ((c[2] - at.z) * NEARER)).setColor(m.fill() << 24 | m.rgb());
                //?} else {
                /*to.vertex(pose.pose(), (float) ((c[0] - at.x) * NEARER), (float) ((c[1] - at.y) * NEARER), (float) ((c[2] - at.z) * NEARER)).color(m.fill() << 24 | m.rgb()).endVertex();
                *///?}
        BUFFERS.endBatch(faces);
        to = BUFFERS.getBuffer(edges);
        for (Mark m : marks) {
            double[][] ends = m.edge() == 0 ? new double[0][] : m.edges();
            for (int i = 0; i < ends.length; i++) {
                double[] a = ends[i & ~1], b = ends[i | 1], c = ends[i];
                double x = b[0] - a[0], y = b[1] - a[1], z = b[2] - a[2], length = Math.max(1e-6, Math.sqrt(x * x + y * y + z * z));
                //? if >=1.21 {
                to.addVertex(pose, (float) ((c[0] - at.x) * NEARER), (float) ((c[1] - at.y) * NEARER), (float) ((c[2] - at.z) * NEARER)).setColor(m.edge() << 24 | m.rgb())
                        .setNormal(pose, (float) (x / length), (float) (y / length), (float) (z / length));
                //?} else {
                /*to.vertex(pose.pose(), (float) ((c[0] - at.x) * NEARER), (float) ((c[1] - at.y) * NEARER), (float) ((c[2] - at.z) * NEARER)).color(m.edge() << 24 | m.rgb())
                        .normal(pose.normal(), (float) (x / length), (float) (y / length), (float) (z / length)).endVertex();
                *///?}
            }
        }
        BUFFERS.endBatch(edges);
    }
    //?}
}
