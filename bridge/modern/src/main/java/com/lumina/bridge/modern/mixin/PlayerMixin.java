package com.lumina.bridge.modern.mixin;

import com.lumina.bridge.content.Wear;
import com.lumina.bridge.modern.Wearers;
import net.minecraft.world.entity.player.Player;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whether a player goes through blocks is set anew at the start of each tick: armour that lets them has its say after that and before they move. */
@Mixin(value = Player.class, remap = false)
public abstract class PlayerMixin {
    //? if >=1.21 {
    @Inject(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Player;noPhysics:Z", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void lumina$through(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.getAbilities().flying && Wearers.any(self, Wear::goesThrough))
            self.noPhysics = true;
    }
    //?}
}
