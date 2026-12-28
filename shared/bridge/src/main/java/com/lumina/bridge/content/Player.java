package com.lumina.bridge.content;

import java.util.UUID;

/** Who uses a block. */
public interface Player {
    UUID id();

    /** A line in the chat. */
    void tell(Text text);
}
