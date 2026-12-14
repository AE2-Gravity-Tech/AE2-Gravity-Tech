package com.lumina.ae2_gvt.mixins;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AE2 Crafting Tree follows a plan's patterns from input to input without looking for loops, which AE2's plans never have and
 * twin-star plans can. A key already on the branch is drawn without inputs. Without that mod nothing happens.
 */
@Pseudo
@Mixin(targets = "com.neuvillette.ae2ct.api.CraftingTreeHelper", remap = false)
public abstract class CraftingTreeLoopMixin {
    @Unique
    private final Deque<AEKey> ae2_gvt$branch = new ArrayDeque<>();

    @ModifyVariable(method = "buildNode", at = @At("HEAD"), argsOnly = true, require = 0)
    private List<GenericStack> ae2_gvt$cutLoop(List<GenericStack> inputs, GenericStack stack) {
        boolean loop = ae2_gvt$branch.contains(stack.what());
        ae2_gvt$branch.push(stack.what());
        return loop ? List.of() : inputs;
    }

    @Inject(method = "buildNode", at = @At("RETURN"), require = 0)
    private void ae2_gvt$leave(CallbackInfoReturnable<Object> cir) {
        ae2_gvt$branch.poll();
    }
}
