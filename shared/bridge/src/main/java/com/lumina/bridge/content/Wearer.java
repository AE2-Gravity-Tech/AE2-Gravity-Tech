package com.lumina.bridge.content;

import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

/** A player as armour sees them. On the server. */
public interface Wearer {
    Player player();

    World world();

    /** What the piece of ours at that place remembers; null for none of ours. */
    @Nullable Data piece(Wear.Piece place);

    void piece(Wear.Piece place, Data data);

    /** Kept with the player, for as long as they live. */
    Data memory();

    void memory(Data data);

    /** Ticks since they came. */
    int ticks();

    /** From 0 to 1. */
    float random();

    /** Flies and is not hurt anyway. */
    boolean isCreative();

    void mayFly(boolean on);

    boolean isFlying();

    void stopFlying();

    float health();

    float maxHealth();

    void health(float to);

    /** The yellow hearts. */
    float absorption();

    /** Full is 20. */
    int food();

    void feed(int food, float saturation);

    /** The first food they carry. */
    void eat();

    /** Without bubbles; renewed when half of it is over. */
    void potion(Wear.Potion potion, int ticks, int level);

    /** Takes away what harms. */
    void cleanse();

    void putOut();

    /** Things and experience lying around come to them. */
    void pull(int blocks);

    /** Where they look. */
    void dash(double speed);

    /** A crafting table's screen. */
    void craftingTable();

    /** Of the network one of the pieces is linked to, as AE2 links its wireless terminals; null while there is none in reach. */
    @Nullable NetworkService service();

    // ── what they carry: 0 to 8 lies ready, HAND_SLOTS is the other hand, the rest after it ──

    int READY = 9;

    int slots();

    @Nullable Key key(int slot);

    int count(int slot);

    /** More of the same, or something into an empty one. */
    void add(int slot, Key key, int count);

    int chosen();

    void choose(int slot);

    /** Charges what lies there; returns how much FE went in. */
    long charge(int slot, long energy, boolean simulate);

    /** What picking the block there would give; null for nothing. */
    @Nullable Key blockAt(Pos pos);
}
