package com.lumina.bridge.content;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.screen.Desk;
import com.lumina.bridge.screen.PageSpec;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** An open terminal as its {@link Terminal} sees it. */
public interface TerminalSite {
    /** The engine of the network it is on; null when it is on none. */
    @Nullable NetworkService service();

    /** What it remembers while it is closed; empty at first. Never changed itself: {@link #remember} does that. */
    Data data();

    void remember(Data data);

    /** Patterns naming it are the game's own recipes: a crafting table, and where there are such, a stonecutter and a smithing table. */
    boolean isWorkstation(Key machine);

    /** Whose recipe a pattern is; null for one that is for a machine. */
    @Nullable Key workstationOf(Key pattern);

    /**
     * The recipe that is laid out, as AE2's pattern of it.
     *
     * @param in  place by place, three in a row, null for an empty one
     * @param out what it makes, as the player wrote it
     * @return null when that workstation makes no such thing of it
     */
    @Nullable Key recipe(Key workstation, List<NetworkPattern.@Nullable Stack> in, List<NetworkPattern.Stack> out);

    /** The products that are laid out, place by place; null for an empty one. */
    List<NetworkPattern.@Nullable Stack> products();

    /** Lays out others: as many places as {@link #products} has. */
    void products(List<NetworkPattern.@Nullable Stack> products);

    /** Shows a page in its place. */
    void open(Player player, PageSpec page, Desk desk);

    /** Shows the terminal again. */
    void open(Player player);
}
