package com.lumina.bridge.legacy;

import net.minecraft.entity.player.EntityPlayerMP;

/** A container whose view asks it for something, on the server. */
public interface Talks {
    void act(EntityPlayerMP from, String what, int value);
}
