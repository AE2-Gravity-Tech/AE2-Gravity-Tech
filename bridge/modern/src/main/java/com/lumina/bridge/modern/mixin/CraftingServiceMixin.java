package com.lumina.bridge.modern.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.me.service.CraftingService;
import com.google.common.collect.ImmutableSet;
import com.lumina.bridge.modern.Ae2Orders;
import com.lumina.bridge.modern.HubCpu;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.concurrent.Future;

/** Lets {@link Ae2Orders} answer first; without a hub on the network AE2 runs unchanged. */
@Mixin(value = CraftingService.class, remap = false)
public abstract class CraftingServiceMixin {
    @Shadow
    @Final
    private IGrid grid;

    @Unique
    private Ae2Orders lumina$orders() {
        return Ae2Orders.of(grid);
    }

    @Inject(method = "beginCraftingCalculation", at = @At("HEAD"), cancellable = true)
    private void lumina$plan(Level level, ICraftingSimulationRequester asks, AEKey what, long amount, CalculationStrategy strategy,
                             CallbackInfoReturnable<Future<ICraftingPlan>> cir) {
        Future<ICraftingPlan> ours = lumina$orders().plan(asks, what, amount, strategy);
        if (ours != null)
            cir.setReturnValue(ours);
    }

    @Inject(method = "submitJob", at = @At("HEAD"), cancellable = true)
    private void lumina$submit(ICraftingPlan plan, ICraftingRequester requester, ICraftingCPU cpu, boolean prioritizePower, IActionSource source,
                               CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        ICraftingSubmitResult ours = lumina$orders().submit(plan, cpu, source);
        if (ours != null)
            cir.setReturnValue(ours);
    }

    @Inject(method = "getCpus", at = @At("RETURN"), cancellable = true)
    private void lumina$cpus(CallbackInfoReturnable<ImmutableSet<ICraftingCPU>> cir) {
        cir.setReturnValue(lumina$orders().withHub(cir.getReturnValue()));
    }

    @Inject(method = "hasCpu", at = @At("HEAD"), cancellable = true)
    private void lumina$hasCpu(ICraftingCPU cpu, CallbackInfoReturnable<Boolean> cir) {
        if (cpu instanceof HubCpu ours)
            cir.setReturnValue(lumina$orders().has(ours));
    }

    @Inject(method = "getCraftingFor", at = @At("RETURN"), cancellable = true)
    private void lumina$patterns(AEKey what, CallbackInfoReturnable<Collection<IPatternDetails>> cir) {
        cir.setReturnValue(lumina$orders().forAe2((CraftingService) (Object) this, cir.getReturnValue()));
    }

    @Inject(method = "isRequesting", at = @At("RETURN"), cancellable = true)
    private void lumina$isRequesting(AEKey what, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && lumina$orders().requested(what) > 0)
            cir.setReturnValue(true);
    }

    @Inject(method = "getRequestedAmount", at = @At("RETURN"), cancellable = true)
    private void lumina$requested(AEKey what, CallbackInfoReturnable<Long> cir) {
        long ours = lumina$orders().requested(what), sum = ours + cir.getReturnValueJ();
        if (ours > 0)
            cir.setReturnValue(sum < 0 ? Long.MAX_VALUE : sum);
    }

    @Inject(method = "isRequestingAny", at = @At("RETURN"), cancellable = true)
    private void lumina$isRequestingAny(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && lumina$orders().isRequestingAny())
            cir.setReturnValue(true);
    }
}
