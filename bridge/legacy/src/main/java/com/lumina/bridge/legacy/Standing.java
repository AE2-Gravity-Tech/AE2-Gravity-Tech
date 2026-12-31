package com.lumina.bridge.legacy;

import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.screen.ScreenSpec;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

/** Where a {@link Machine} stands, for the screens on it: a block, or a part on a cable. On the server. */
interface Standing extends Site {
    Machine machine();

    /** It is there still, and the player is by it. */
    boolean isNear(EntityPlayer player);

    void open(EntityPlayerMP player, ScreenSpec screen);
}
