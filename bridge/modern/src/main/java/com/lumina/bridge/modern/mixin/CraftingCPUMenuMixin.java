package com.lumina.bridge.modern.mixin;

import appeng.api.networking.crafting.ICraftingCPU;
//? if >=1.21 {
import appeng.core.network.clientbound.CraftingStatusPacket;
//?} else {
/*import appeng.core.sync.packets.CraftingStatusPacket;
*///?}
import appeng.menu.AEBaseMenu;
import appeng.menu.me.crafting.CraftingCPUMenu;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.modern.HubCpu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

/** AE2's crafting status screen knows only its own CPUs: for one of the hub's, what it shows and its buttons come from here. */
@Mixin(value = CraftingCPUMenu.class, remap = false)
public abstract class CraftingCPUMenuMixin extends AEBaseMenu implements HubCpu.Shown {
    /** The job is sent whole, so not every tick. */
    @Unique
    private static final int lumina$EVERY = 5;

    @Unique
    private HubCpu lumina$cpu;
    @Unique
    private Map<Key, Long> lumina$serials;
    @Unique
    private int lumina$ticks;

    private CraftingCPUMenuMixin(MenuType<?> type, int id, Inventory inventory, Object host) {
        super(type, id, inventory, host);
    }

    @Override
    public HubCpu lumina$cpu() {
        return lumina$cpu;
    }

    @Inject(method = "setCPU", at = @At("HEAD"))
    private void lumina$select(ICraftingCPU cpu, CallbackInfo ci) {
        lumina$cpu = cpu instanceof HubCpu ours ? ours : null;
        lumina$serials = new HashMap<>();
        lumina$ticks = 0;
    }

    @Inject(method = "cancelCrafting", at = @At("HEAD"), cancellable = true)
    private void lumina$cancel(CallbackInfo ci) {
        if (isServerSide() && lumina$cpu != null) {
            lumina$cpu.cancelJob();
            ci.cancel();
        }
    }

    //? if >=1.21 {
    @Inject(method = "toggleScheduling", at = @At("HEAD"), cancellable = true)
    private void lumina$pause(CallbackInfo ci) {
        if (isServerSide() && lumina$cpu != null) {
            if (lumina$cpu.job() != null)
                lumina$cpu.job().setSuspended(!lumina$cpu.job().isSuspended());
            lumina$ticks = 0;
            ci.cancel();
        }
    }
    //?}

    // Minecraft's own method: 1.20.1 has it by another name outside the development runs
    @Inject(method = {"broadcastChanges", "m_38946_"}, at = @At("HEAD"))
    private void lumina$show(CallbackInfo ci) {
        if (isServerSide() && lumina$cpu != null && lumina$ticks++ % lumina$EVERY == 0)
            sendPacketToClient(new CraftingStatusPacket(containerId, lumina$cpu.status(key -> lumina$serials.computeIfAbsent(key, k -> (long) lumina$serials.size()))));
    }
}
