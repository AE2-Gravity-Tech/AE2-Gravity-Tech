package com.lumina.bridge.content;

import com.lumina.bridge.Pos;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

/** What an operator types with more words after it. */
@FunctionalInterface
public interface Typed {
    /** Who typed it; can be answered later, too. */
    interface Asker {
        void say(Text text);

        void fail(Text text);

        /** Null for the server itself. */
        @Nullable Player player();
    }

    /**
     * @param at   where who typed it stands
     * @param rest the words after the command's own; empty for none
     */
    void run(World world, Pos at, Asker who, String rest);
}
