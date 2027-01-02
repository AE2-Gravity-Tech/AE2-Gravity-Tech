package com.lumina.bridge.legacy;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.screen.Beside;

import appeng.container.AEBaseContainer;
import appeng.container.implementations.ContainerCraftingCPU;
import net.minecraft.entity.player.EntityPlayerMP;
import org.jetbrains.annotations.Nullable;

/** AE2's screen that a player has open. On the server. */
record OpenScreen(TerminalOrders.From from) implements Beside.Open {
    static void asked(EntityPlayerMP player, Data said) {
        if (Beside.Line.all != null && player.openContainer instanceof AEBaseContainer open && open.canInteractWith(player))
            Beside.Line.all.asked(new LegacyPlayer(player), new OpenScreen(new TerminalOrders.From(player, open)), said, data -> LegacyScreens.beside(player, data));
    }

    @Override
    public @Nullable NetworkService network() {
        return from.network();
    }

    private @Nullable HubCpu cpu() {
        if (!(from.was() instanceof ContainerCraftingCPU open))
            return null;
        //? if >=1.8 {
        Object cpu = net.minecraftforge.fml.common.ObfuscationReflectionHelper.getPrivateValue(ContainerCraftingCPU.class, open, "monitor");
        //?} else {
        /*Object cpu = open.getCpu();
        *///?}
        return cpu instanceof HubCpu ours ? ours : null;
    }

    @Override
    public boolean isHub() {
        return cpu() != null;
    }

    @Override
    public @Nullable NetworkJob job() {
        HubCpu cpu = cpu();
        return cpu == null ? null : cpu.job;
    }

    @Override
    public void back(Player who) {
        from.back(who);
    }
}
