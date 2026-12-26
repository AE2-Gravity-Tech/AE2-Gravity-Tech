package com.lumina.ae2_gvt.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.lmb.api.Multiblocks;
import com.lumina.lmb.api.RoleBlocks;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Placement;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Transform;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * While a block that may stand in for the usual one of a structure is held (a structure port or an energy port for a casing of the
 * fusion tower's foot, a pattern assembly for a casing of the large factory...), the cells it may go in are boxed, in every such
 * structure near the player, finished or not. Which blocks and cells these are is read from the structures' definitions. The cell a
 * click would fill, or the block looked at if it is such a cell, is filled in too.
 */
@Mod.EventBusSubscriber(modid = AE2GravityTech.MODID, value = Dist.CLIENT)
public final class PortPlacesClient extends ShardBase {
    private static final RenderType FILL = fill("ae2_gvt_places_fill", RenderStateShard.LEQUAL_DEPTH_TEST);
    /** Through everything: for cells that lie in the ground. */
    private static final RenderType HIDDEN_FILL = fill("ae2_gvt_places_hidden_fill", RenderStateShard.NO_DEPTH_TEST);
    private static final RenderType LINES = lines("ae2_gvt_places_lines", 3, RenderStateShard.LEQUAL_DEPTH_TEST);
    /** For the nearest cells, faintly, through what covers them. */
    private static final RenderType HIDDEN_LINES = lines("ae2_gvt_places_hidden_lines", 1.5, RenderStateShard.NO_DEPTH_TEST);
    /** one source for each type, as in {@link LinkToolClient} */
    private static final MultiBufferSource.BufferSource FILL_BUFFERS = MultiBufferSource.immediate(new BufferBuilder(1 << 16));
    private static final MultiBufferSource.BufferSource LINE_BUFFERS = MultiBufferSource.immediate(new BufferBuilder(1 << 16));
    private static final MultiBufferSource.BufferSource HIDDEN_BUFFERS = MultiBufferSource.immediate(new BufferBuilder(1 << 14));

    /** Blue: the projection's boxes round what is in the way are orange. */
    private static final int BLUE = 0x1E78FF;
    /** A cell under a held controller that a block is in the way of. */
    private static final int RED = 0xFF1414;
    /** How far from the player cells are shown, and through other blocks; and controllers looked for, in chunks. */
    private static final int SHOWN = 40, HIDDEN_SHOWN = 5, CHUNKS = 5;
    /** Ticks between two looks for structures and cells. */
    private static final int REFRESH = 10;

    /** An edge of a block, from its low corner. */
    private record Edge(BlockPos from, Direction.Axis along) {
    }

    private static @Nullable Block held;
    private static @Nullable ClientLevel world;
    private static long next;
    private static Set<BlockPos> cells = Set.of();
    private static List<Edge> edges = List.of();

    private PortPlacesClient() {
    }

    private static RenderType fill(String name, RenderStateShard.DepthTestStateShard depth) {
        return RenderType.create(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 15, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionColorShader))
                        .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                        .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                        .setDepthTestState(depth)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .setCullState(RenderStateShard.NO_CULL)
                        .createCompositeState(false));
    }

    private static RenderType lines(String name, double width, RenderStateShard.DepthTestStateShard depth) {
        return RenderType.create(name, DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1 << 15, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getRendertypeLinesShader))
                        .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(width)))
                        .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                        .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                        .setDepthTestState(depth)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .setCullState(RenderStateShard.NO_CULL)
                        .createCompositeState(false));
    }

    @SubscribeEvent
    public static void afterParticles(RenderLevelStageEvent event) {
        if (!LevelPass.isDue(event))
            return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null)
            return;
        refresh(mc.level, mc.player);
        if (!cells.isEmpty())
            LevelPass.run(event, () -> draw(mc, event.getCamera().getPosition()));
    }

    // ── which cells ──

    private static void refresh(ClientLevel level, LocalPlayer player) {
        Block block = null;
        for (InteractionHand hand : InteractionHand.values())
            if (block == null && player.getItemInHand(hand).getItem() instanceof BlockItem item)
                block = item.getBlock();
        long now = level.getGameTime();
        if (block == held && level == world && now < next && now >= next - REFRESH)
            return;
        held = block;
        world = level;
        next = now + REFRESH;
        cells = block == null ? Set.of() : find(level, player.blockPosition(), block);
        edges = List.copyOf(edgesOf(cells));
    }

    /** Each edge once, however many of the cells it is of. */
    private static Set<Edge> edgesOf(Set<BlockPos> cells) {
        Set<Edge> found = new HashSet<>();
        for (BlockPos p : cells)
            for (int i = 0; i < 4; i++) {
                int a = i & 1, b = i >> 1;
                found.add(new Edge(p.offset(0, a, b), Direction.Axis.X));
                found.add(new Edge(p.offset(a, 0, b), Direction.Axis.Y));
                found.add(new Edge(p.offset(a, b, 0), Direction.Axis.Z));
            }
        return found;
    }

    private static Set<BlockPos> find(ClientLevel level, BlockPos player, Block block) {
        List<Definition<BlockState>> takes = new ArrayList<>();
        for (Definition<BlockState> def : Multiblocks.definitions().values())
            if (standsIn(def, block))
                takes.add(def);
        Set<BlockPos> found = new HashSet<>();
        if (takes.isEmpty())
            return found;
        int cx = SectionPos.blockToSectionCoord(player.getX()), cz = SectionPos.blockToSectionCoord(player.getZ());
        for (int x = cx - CHUNKS; x <= cx + CHUNKS; x++)
            for (int z = cz - CHUNKS; z <= cz + CHUNKS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null)
                    continue;
                for (BlockEntity be : chunk.getBlockEntities().values())
                    for (Definition<BlockState> def : takes)
                        if (def.anchorMatches(be.getBlockState()))
                            cellsOf(def, level, be.getBlockPos(), be.getBlockState(), player, block, found);
            }
        return found;
    }

    private static boolean standsIn(Definition<BlockState> def, Block block) {
        for (int[] params : def.paramCombos()) {
            RoleField<BlockState> field = def.field(params);
            for (int id = 1; id < field.paletteSize(); id++)
                if (standsIn(field.paletteRole(id), block))
                    return true;
        }
        return false;
    }

    /** Whether the role takes the block, but usually is another one. */
    private static boolean standsIn(@Nullable Role<BlockState> role, Block block) {
        if (role == null || role.matcher().test(block.defaultBlockState()) == null)
            return false;
        List<BlockState> blocks = RoleBlocks.of(role);
        return !blocks.isEmpty() && !blocks.get(0).is(block);
    }

    private static void cellsOf(Definition<BlockState> def, ClientLevel level, BlockPos controller, BlockState state, BlockPos player,
            Block block, Set<BlockPos> found) {
        for (int[] params : def.paramCombos()) {
            RoleField<BlockState> field = def.field(params);
            for (Transform turn : def.orientations(field, state))
                new Placement<>(def, field, turn, controller.asLong(), params).forEachCell((packed, role) -> {
                    BlockPos p = BlockPos.of(packed);
                    if (p.closerThan(player, SHOWN) && standsIn(role, block) && !level.getBlockState(p).is(block))
                        found.add(p);
                });
        }
    }

    // ── drawing ──

    private static void draw(Minecraft mc, Vec3 cam) {
        Matrix4f m = new PoseStack().last().pose();
        VertexConsumer hidden = HIDDEN_BUFFERS.getBuffer(HIDDEN_LINES), lines = LINE_BUFFERS.getBuffer(LINES), fill = FILL_BUFFERS.getBuffer(FILL);
        for (Edge e : edges) {
            line(lines, m, e, cam, BLUE, 230);
            if (e.from().getCenter().closerThan(cam, HIDDEN_SHOWN))
                line(hidden, m, e, cam, BLUE, 90);
        }
        BlockPos aimed = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? aimed(hit) : null;
        for (BlockPos p : cells)
            for (Direction side : Direction.values())
                if (!cells.contains(p.relative(side)) || p.equals(aimed))
                    face(fill, m, p, side, cam, BLUE, p.equals(aimed) ? 120 : 40);
        HIDDEN_BUFFERS.endBatch(HIDDEN_LINES);
        FILL_BUFFERS.endBatch(FILL);
        LINE_BUFFERS.endBatch(LINES);
    }

    /** The outlines of the cells, as plain through what covers them; those of {@code taken} in red and filled. */
    static void drawBoxes(Set<BlockPos> cells, Set<BlockPos> taken, Vec3 cam) {
        Matrix4f m = new PoseStack().last().pose();
        VertexConsumer hidden = HIDDEN_BUFFERS.getBuffer(HIDDEN_LINES), lines = LINE_BUFFERS.getBuffer(LINES), fill = FILL_BUFFERS.getBuffer(HIDDEN_FILL);
        for (BlockPos p : taken)
            for (Direction side : Direction.values())
                if (!taken.contains(p.relative(side)))
                    face(fill, m, p, side, cam, RED, 110);
        Set<Edge> red = edgesOf(taken);
        for (Edge e : edgesOf(cells)) {
            int color = red.contains(e) ? RED : BLUE;
            line(hidden, m, e, cam, color, 230);
            line(lines, m, e, cam, color, 230);
        }
        FILL_BUFFERS.endBatch(HIDDEN_FILL);
        HIDDEN_BUFFERS.endBatch(HIDDEN_LINES);
        LINE_BUFFERS.endBatch(LINES);
    }

    private static @Nullable BlockPos aimed(BlockHitResult hit) {
        BlockPos placed = hit.getBlockPos().relative(hit.getDirection());
        return cells.contains(placed) ? placed : cells.contains(hit.getBlockPos()) ? hit.getBlockPos() : null;
    }

    private static void line(VertexConsumer vc, Matrix4f m, Edge e, Vec3 cam, int color, int alpha) {
        float x = (float) (e.from().getX() - cam.x), y = (float) (e.from().getY() - cam.y), z = (float) (e.from().getZ() - cam.z);
        int nx = e.along() == Direction.Axis.X ? 1 : 0, ny = e.along() == Direction.Axis.Y ? 1 : 0, nz = e.along() == Direction.Axis.Z ? 1 : 0;
        for (int end = 0; end < 2; end++)
            vc.vertex(m, x + nx * end, y + ny * end, z + nz * end).color(color >> 16 & 0xff, color >> 8 & 0xff, color & 0xff, alpha).normal(nx, ny, nz).endVertex();
    }

    private static void face(VertexConsumer vc, Matrix4f m, BlockPos p, Direction side, Vec3 cam, int color, int alpha) {
        int axis = side.getAxis().ordinal(), out = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        for (int[] k : new int[][] {{0, 0}, {1, 0}, {1, 1}, {0, 1}}) {
            int[] c = new int[3];
            c[axis] = out;
            c[(axis + 1) % 3] = k[0];
            c[(axis + 2) % 3] = k[1];
            vc.vertex(m, (float) (p.getX() + c[0] - cam.x), (float) (p.getY() + c[1] - cam.y), (float) (p.getZ() + c[2] - cam.z))
                    .color(color >> 16 & 0xff, color >> 8 & 0xff, color & 0xff, alpha).endVertex();
        }
    }
}
