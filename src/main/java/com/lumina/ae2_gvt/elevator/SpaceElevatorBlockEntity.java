package com.lumina.ae2_gvt.elevator;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.lumina.ae2_gvt.config.ServerConfig;
import com.lumina.ae2_gvt.blockentities.BlockEntities;
import com.lumina.ae2_gvt.recipes.MiningRecipe;
import com.lumina.ae2_gvt.structure.GravityMachineBlockEntity;
import com.lumina.lmb.assembly.AssemblyOrder;
import com.lumina.lmb.assembly.AssemblyRecipe;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** The space elevator's controller: sends probes out for minerals ({@link MiningRecipes}). */
public class SpaceElevatorBlockEntity extends GravityMachineBlockEntity {
    public SpaceElevatorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntities.SPACE_ELEVATOR.get(), pos, state, SpaceElevator.ID, MiningRecipes.INSTANCE,
                ServerConfig.of(ServerConfig.ELEVATOR_LINES));
    }

    @Override
    public String connectHint() {
        return "gui.ae2_gvt.space_elevator.connect";
    }

    @Override
    protected @Nullable Run runOf(AssemblyRecipe recipe) {
        return recipe instanceof MiningRecipes.Entry entry
                ? new Run(entry.inputs(), entry.outputs(), entry.time(), entry.recipe().energy()) : null;
    }

    /** The mineral alone: the rock goes without saying, and there are up to 8 of them. */
    @Override
    protected List<GenericStack> shown(Run run) {
        return run.results().subList(0, 1);
    }

    /** With the mineral, the probes that did not break. */
    @Override
    protected List<GenericStack> made(AssemblyOrder order, Run run, Level level) {
        if (!(order.recipe(level) instanceof MiningRecipes.Entry entry))
            return run.results();
        MiningRecipe recipe = entry.recipe();
        int whole = 0;
        for (int i = 0; i < recipe.probes(); i++)
            if (level.random.nextDouble() >= recipe.breakChance())
                whole++;
        List<GenericStack> made = new ArrayList<>(run.results());
        if (whole > 0)
            made.add(new GenericStack(AEItemKey.of(recipe.probe()), whole));
        return made;
    }
}
