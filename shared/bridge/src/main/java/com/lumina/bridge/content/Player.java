package com.lumina.bridge.content;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.ScreenSpec;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Who uses a block. */
public interface Player {
    UUID id();

    /** A line in the chat. */
    void tell(Text text);

    /** Over the hotbar, for a moment. */
    void hint(Text text);

    boolean isSneaking();

    /** What hangs on the mouse in an open screen; null for nothing. */
    @Nullable Key holding();

    /** Opens a screen of ours on a machine. */
    void open(ScreenSpec screen, Site machine);

    /** The same for one that fills the window; a screen that is open is closed first. */
    void open(PageSpec page, Site machine);
}
