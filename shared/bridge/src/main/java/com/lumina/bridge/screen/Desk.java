package com.lumina.bridge.screen;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;

import java.util.function.Consumer;

/** An open {@link Page} on the server. It is there until the player closes the page, opens another or walks away from the machine. */
public interface Desk {
    /** @param tell to the page; may be used as long as the desk is there */
    void opened(Player player, Consumer<Data> tell);

    /** The page says something. Everything in here comes from a player's computer: check it. */
    void told(Data said);
}
