package com.lumina.ae2_gvt.factory;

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
 * {@code /gvt factory build [pos]}: builds a large gravity factory with the middle of its bottom layer at
 * {@code pos} (default: three blocks north of the player), controller facing south
 * and a pattern assembly in the middle of its back.
 */
public final class LargeGravityFactoryCommands {
    private LargeGravityFactoryCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("gvt").requires(s -> s.hasPermission(2))
                .then(Commands.literal("factory")
                        .then(Commands.literal("build")
                                .executes(c -> build(c.getSource(), BlockPos.containing(c.getSource().getPosition()).north(3)))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(c -> build(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos")))))));
    }

    private static int build(CommandSourceStack source, BlockPos bottom) {
        ServerLevel level = source.getLevel();
        for (int y = 0; y < LargeGravityFactory.HEIGHT; y++) {
            for (int z = -1; z <= 1; z++) {
                for (int x = -1; x <= 1; x++) {
                    BlockState state = LargeGravityFactory.stateAt(x, y, z);
                    if (state != null) level.setBlock(bottom.offset(x, y, z), state, Block.UPDATE_ALL);
                }
            }
        }
        // last, so the lib sees a complete structure at once
        BlockPos controller = bottom.south();
        level.setBlock(controller, LargeGravityFactory.CONTROLLER.get().defaultBlockState()
                .setValue(LargeGravityFactoryBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        source.sendSuccess(() -> Component.translatable("message.ae2_gvt.large_gravity_factory.built", controller.toShortString()), true);
        return 1;
    }
}
