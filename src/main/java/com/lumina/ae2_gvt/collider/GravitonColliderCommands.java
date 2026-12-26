package com.lumina.ae2_gvt.collider;

import com.lumina.lmb.assembly.AssemblyContent;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Test command.
 * <p>
 * {@code /gvt collider build [pos]}: builds a graviton collider with its bottom ring's middle at {@code pos} (default: ten
 * blocks north of the player), controller facing south, a pattern assembly in the middle of the top's back and a stock
 * assembly in the middle of its front.
 */
public final class GravitonColliderCommands {
    private GravitonColliderCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("gvt").requires(s -> s.hasPermission(2))
                .then(Commands.literal("collider")
                        .then(Commands.literal("build")
                                .executes(c -> build(c.getSource(), BlockPos.containing(c.getSource().getPosition()).north(10)))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(c -> build(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos")))))));
    }

    private static int build(CommandSourceStack source, BlockPos bottom) {
        ServerLevel level = source.getLevel();
        BlockPos corner = bottom.offset(-GravitonCollider.MID, 0, -GravitonCollider.MID);
        for (int y = 0; y < GravitonCollider.HEIGHT; y++) {
            for (int z = 0; z < GravitonCollider.WIDTH; z++) {
                for (int x = 0; x < GravitonCollider.WIDTH; x++) {
                    BlockState state = GravitonCollider.stateAt(x, y, z);
                    if (state != null) level.setBlock(corner.offset(x, y, z), state, Block.UPDATE_ALL);
                }
            }
        }
        // the top ring is one block in from the tube
        int top = GravitonCollider.HEIGHT - 1;
        level.setBlock(corner.offset(GravitonCollider.MID + 1, top, GravitonCollider.FRONT - 1), AssemblyContent.PATTERN.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(corner.offset(GravitonCollider.MID - 1, top, GravitonCollider.FRONT - 1), AssemblyContent.STOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        // last, so the lib sees a complete structure at once
        BlockPos controller = corner.offset(GravitonCollider.MID, GravitonCollider.CONTROLLER_Y, GravitonCollider.FRONT);
        level.setBlock(controller, GravitonCollider.CONTROLLER.get().defaultBlockState()
                .setValue(GravitonColliderBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        source.sendSuccess(() -> Component.translatable("message.ae2_gvt.graviton_collider.built", controller.toShortString()), true);
        return 1;
    }
}
