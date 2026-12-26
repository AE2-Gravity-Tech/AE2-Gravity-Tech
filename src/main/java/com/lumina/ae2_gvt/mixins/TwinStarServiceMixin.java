package com.lumina.ae2_gvt.mixins;

import appeng.api.networking.IGrid;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.lumina.ae2_gvt.factory.CancelledOrders;
import com.lumina.twinstar.cpu.TwinStarCpu;
import com.lumina.twinstar.service.TwinStarService;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** As {@link CraftingCpuLogicMixin}, for a job of the twin-star engine. Here because the engine knows no machine of this mod. */
@Mixin(value = TwinStarService.class, remap = false)
public abstract class TwinStarServiceMixin {
    @Shadow
    @Final
    private IGrid grid;

    @WrapMethod(method = "cancel")
    private void ae2_gvt$returnMaterials(TwinStarCpu cpu, Operation<Void> original) {
        var before = CancelledOrders.waitedFor(grid);
        original.call(cpu);
        CancelledOrders.returnMaterials(grid, before);
    }
}
