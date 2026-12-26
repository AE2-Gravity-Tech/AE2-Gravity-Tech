package com.lumina.ae2_gvt.structure;

import com.lumina.ae2_gvt.blockentities.FusionControllerBlockEntity;
import com.lumina.ae2_gvt.blocks.FusionController;
import com.lumina.ae2_gvt.hub.HubStructureBlocks;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Test commands for the fusion tower. {@code /gvt fusion build [pos]} builds one with the middle of its foot plate at {@code pos}
 * (default: far enough north of the player to see it whole), a structure port at the plate's edge between two towers.
 * {@code /gvt fusion free} gives the nearest controller all the energy it can burn, as no test world has a source of tens of millions of FE/t (until a restart). {@code /gvt fusion info}
 * tells how it is doing.
 */
public final class FusionCommands {
    /** How far the nearest controller is looked for, in blocks. */
    private static final int REACH = 64;
    /** Where the port goes: at the plate's edge, between two towers. */
    private static final int PORT_X = 12, PORT_Z = 18;

    private FusionCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("gvt").requires(s -> s.hasPermission(2))
                .then(Commands.literal("fusion")
                        .then(Commands.literal("build")
                                .executes(c -> build(c.getSource(), BlockPos.containing(c.getSource().getPosition()).north(FusionTowerShape.R + 15)))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(c -> build(c.getSource(), BlockPosArgument.getBlockPos(c, "pos")))))
                        .then(Commands.literal("free").executes(c -> free(c.getSource())))
                        .then(Commands.literal("info").executes(c -> info(c.getSource())))));
    }

    private static int build(CommandSourceStack source, BlockPos foot) {
        ServerLevel level = source.getLevel();
        int lowest = level.getMinBuildHeight(), highest = level.getMaxBuildHeight() - FusionTowerShape.H;
        if (foot.getY() < lowest || foot.getY() > highest) {
            source.sendFailure(Component.translatable("message.ae2_gvt.hexagram_hub.too_high", foot.getY(), lowest, highest));
            return 0;
        }
        int r = FusionTowerShape.R;
        for (int y = 0; y < FusionTowerShape.H; y++)
            for (int z = -r; z <= r; z++)
                for (int x = -r; x <= r; x++) {
                    int role = FusionTowerShape.role(x, y, z);
                    if (role != 0 && role != FusionTowerShape.CTRL)
                        level.setBlock(foot.offset(x, y, z), FusionStructure.stateOf(role), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
        level.setBlock(foot.offset(PORT_X, 0, PORT_Z), HubStructureBlocks.PORT_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        // last, so the lib sees a complete structure at once
        level.setBlock(foot.above(FusionTowerShape.CTRL_Y), FusionStructure.stateOf(FusionTowerShape.CTRL).setValue(FusionController.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        source.sendSuccess(() -> Component.translatable("message.ae2_gvt.fusion.built"), true);
        return 1;
    }

    private static int free(CommandSourceStack source) {
        FusionControllerBlockEntity c = FusionControllerBlockEntity.nearest(source.getLevel(), BlockPos.containing(source.getPosition()), REACH);
        if (c == null) {
            source.sendFailure(Component.translatable("message.ae2_gvt.fusion.no_controller", REACH));
            return 0;
        }
        boolean on = c.toggleFree();
        source.sendSuccess(() -> Component.translatable(on ? "message.ae2_gvt.fusion.free_on" : "message.ae2_gvt.fusion.free_off"), true);
        return 1;
    }

    private static int info(CommandSourceStack source) {
        FusionControllerBlockEntity c = FusionControllerBlockEntity.nearest(source.getLevel(), BlockPos.containing(source.getPosition()), REACH);
        if (c == null) {
            source.sendFailure(Component.translatable("message.ae2_gvt.fusion.no_controller", REACH));
            return 0;
        }
        source.sendSuccess(c::describe, false);
        return 1;
    }
}
