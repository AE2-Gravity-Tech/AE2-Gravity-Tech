package com.lumina.bridge.modern.mixin;

import appeng.api.stacks.AEKey;
//? if >=1.21 {
import appeng.menu.locator.MenuHostLocator;
//?} else {
/*import appeng.menu.locator.MenuLocator;
*///?}
import appeng.menu.me.crafting.CraftAmountMenu;
import com.lumina.bridge.modern.TerminalOrders;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every terminal and recipe viewer comes through here to order something. */
@Mixin(value = CraftAmountMenu.class, remap = false)
public abstract class CraftAmountMenuMixin {
    @Inject(method = "open", at = @At("HEAD"), cancellable = true)
    //? if >=1.21 {
    private static void lumina$open(ServerPlayer player, MenuHostLocator locator, AEKey what, int amount, CallbackInfo ci) {
    //?} else {
    /*private static void lumina$open(ServerPlayer player, MenuLocator locator, AEKey what, int amount, CallbackInfo ci) {
    *///?}
        if (TerminalOrders.open(player, locator, what, amount))
            ci.cancel();
    }
}
