package com.lumina.bridge.content;

import com.lumina.bridge.screen.ScreenSpec;

import java.util.UUID;

/** Who uses a block. */
public interface Player {
    UUID id();

    /** A line in the chat. */
    void tell(Text text);

    /** Opens a screen of ours on a machine. */
    void open(ScreenSpec screen, Site machine);
}
