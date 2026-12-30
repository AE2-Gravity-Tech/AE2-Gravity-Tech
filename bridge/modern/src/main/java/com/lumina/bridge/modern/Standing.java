package com.lumina.bridge.modern;

import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Site;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** Where a {@link Machine} stands, for the screens on it: a block, or a part on a cable. On the server. */
interface Standing extends Site {
    Machine machine();

    /** It is there still, and the player is by it. */
    boolean isNear(Player player);

    Component title();
}
