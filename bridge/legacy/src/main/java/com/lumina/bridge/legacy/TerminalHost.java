package com.lumina.bridge.legacy;

import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.data.Data;

import appeng.api.networking.security.IActionHost;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

/** What a terminal's container is opened on: AE2's part or item with what ours remembers besides. */
interface TerminalHost extends IActionHost {
    TerminalSpec spec();

    Data kept();

    void keep(Data data);

    boolean isNear(EntityPlayer player);

    void show(EntityPlayerMP player);
}
