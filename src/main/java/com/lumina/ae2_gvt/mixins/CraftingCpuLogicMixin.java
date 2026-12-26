package com.lumina.ae2_gvt.mixins;

import appeng.crafting.execution.CraftingCpuLogic;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.lumina.ae2_gvt.factory.CancelledOrders;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** A job cancelled on one of AE2's CPUs gets its materials back from the pattern assemblies. */
@Mixin(value = CraftingCpuLogic.class, remap = false)
public abstract class CraftingCpuLogicMixin {
    @Shadow
    @Final
    CraftingCPUCluster cluster;

    @WrapMethod(method = "cancel")
    private void ae2_gvt$returnMaterials(Operation<Void> original) {
        var grid = cluster.getGrid();
        var before = CancelledOrders.waitedFor(grid);
        original.call();
        CancelledOrders.returnMaterials(grid, before);
    }
}
