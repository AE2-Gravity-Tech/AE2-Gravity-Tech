package com.lumina.ae2_gvt.structure;

import com.lumina.ae2_gvt.config.ServerConfig;
import com.lumina.lmb.assembly.AssemblyRecipes;
import com.lumina.lmb.assembly.OrderMachineBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The controller of the graviton collider or the space elevator: the lib's, with our config and screen. */
public abstract class GravityMachineBlockEntity extends OrderMachineBlockEntity {
    protected GravityMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, String machineId, AssemblyRecipes recipes, int lines) {
        super(type, pos, state, machineId, recipes, lines);
    }

    /** The translation key of how to connect an assembly. */
    public abstract String connectHint();

    @Override
    protected int energyCapacity() {
        return ServerConfig.of(ServerConfig.MULTIBLOCK_ENERGY);
    }
}
