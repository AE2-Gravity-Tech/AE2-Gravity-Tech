package com.lumina.bridge.content;

import com.lumina.bridge.Pos;
import com.lumina.bridge.port.World;

/** What an operator types; the text it gives is shown to them. */
@FunctionalInterface
public interface Command {
    /** @param at where who typed it stands */
    Text run(World world, Pos at);
}
