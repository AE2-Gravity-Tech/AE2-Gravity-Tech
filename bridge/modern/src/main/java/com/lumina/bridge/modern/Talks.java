package com.lumina.bridge.modern;

import com.lumina.bridge.data.Data;
import net.minecraft.server.level.ServerPlayer;

/** A menu whose panel and view send each other what {@link ModernScreens} carries. */
public interface Talks {
    /** On the player's computer. */
    void shown(Data data);

    /** On the server, from the player's computer. */
    void act(ServerPlayer from, String what, int value);
}
