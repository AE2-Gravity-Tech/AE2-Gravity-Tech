package com.lumina.ae2_gvt.collider;

import org.jetbrains.annotations.Nullable;

import com.lumina.ae2_gvt.blockentities.BlockEntities;
import com.lumina.ae2_gvt.recipes.ColliderRecipe;
import com.lumina.ae2_gvt.structure.OrderMachineBlockEntity;
import com.lumina.lmb.assembly.AssemblyRecipe;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The graviton collider's controller. */
public class GravitonColliderBlockEntity extends OrderMachineBlockEntity {
    public GravitonColliderBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntities.GRAVITON_COLLIDER.get(), pos, state, GravitonCollider.ID, ColliderRecipes.INSTANCE, 1);
    }

    @Override
    public String connectHint() {
        return "gui.ae2_gvt.collider.connect";
    }

    @Override
    protected @Nullable Run runOf(AssemblyRecipe recipe) {
        ColliderRecipe r = ColliderRecipes.of(recipe);
        return r == null ? null : new Run(r.inputs(), r.results(), r.time(), r.energy());
    }

    @Override
    protected void showWorking(ServerLevel level, BlockState state, boolean working) {
        if (state.getValue(GravitonColliderBlock.WORKING) != working)
            level.setBlock(worldPosition, state.setValue(GravitonColliderBlock.WORKING, working), Block.UPDATE_ALL);
    }
}
