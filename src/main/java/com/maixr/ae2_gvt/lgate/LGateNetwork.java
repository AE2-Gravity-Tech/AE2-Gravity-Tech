package com.maixr.ae2_gvt.lgate;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** World-wide L-Gate state: the unlock, which fixed structures have been built, and populated L-Cluster chunks. */
public final class LGateNetwork extends SavedData {
    private static final String NAME = "ae2_gvt_l_gate_network";
    private boolean unlocked;
    private boolean centralBuilt;
    private int ruinsBuilt;
    private boolean ruinPlatformCleaned;
    private final LongOpenHashSet populatedChunks = new LongOpenHashSet();
    private final LongOpenHashSet legacyChunks = new LongOpenHashSet();
    private boolean voidVersion;

    private LGateNetwork() {
    }

    public static LGateNetwork of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(LGateNetwork::new, LGateNetwork::load), NAME);
    }

    public boolean unlocked() {
        return unlocked;
    }

    public void unlock(MinecraftServer server) {
        if (unlocked)
            return;
        unlocked = true;
        setDirty();
        server.getPlayerList().broadcastSystemMessage(
                net.minecraft.network.chat.Component.translatable("message.ae2_gvt.l_gate.network_opened")
                        .withStyle(net.minecraft.ChatFormatting.GREEN), false);
    }

    public boolean centralBuilt() {
        return centralBuilt;
    }

    public void markCentralBuilt() {
        if (!centralBuilt) {
            centralBuilt = true;
            setDirty();
        }
    }

    public int ruinsBuilt() {
        return ruinsBuilt;
    }

    /** Whether the old sky-stone ruin safety discs have already been removed from this world. */
    public boolean ruinPlatformCleaned() {
        return ruinPlatformCleaned;
    }

    public void markRuinPlatformCleaned() {
        if (!ruinPlatformCleaned) {
            ruinPlatformCleaned = true;
            setDirty();
        }
    }

    public void setRuinsBuilt(int count) {
        if (ruinsBuilt != count) {
            ruinsBuilt = count;
            setDirty();
        }
    }

    public boolean markChunk(long pos) {
        if (populatedChunks.add(pos)) {
            setDirty();
            return true;
        }
        return false;
    }

    /** Old saves used this set as the set of chunks that had the pre-void island pass. */
    public void migrateVoidVersion() {
        if (voidVersion)
            return;
        legacyChunks.addAll(populatedChunks);
        populatedChunks.clear();
        voidVersion = true;
        setDirty();
    }

    public boolean takeLegacyChunk(long pos) {
        if (legacyChunks.remove(pos)) {
            setDirty();
            return true;
        }
        return false;
    }

    private static LGateNetwork load(CompoundTag tag, HolderLookup.Provider registries) {
        LGateNetwork data = new LGateNetwork();
        data.unlocked = tag.getBoolean("unlocked");
        data.centralBuilt = tag.getBoolean("central_built");
        data.ruinsBuilt = tag.getInt("ruins_built");
        data.ruinPlatformCleaned = tag.getBoolean("ruin_platform_cleaned");
        for (long chunk : tag.getLongArray("portal_chunk_markers"))
            data.populatedChunks.add(chunk);
        for (long chunk : tag.getLongArray("legacy_chunk_markers"))
            data.legacyChunks.add(chunk);
        data.voidVersion = tag.getBoolean("void_version");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("unlocked", unlocked);
        tag.putBoolean("central_built", centralBuilt);
        tag.putInt("ruins_built", ruinsBuilt);
        tag.putBoolean("ruin_platform_cleaned", ruinPlatformCleaned);
        tag.putLongArray("portal_chunk_markers", populatedChunks.toLongArray());
        tag.putLongArray("legacy_chunk_markers", legacyChunks.toLongArray());
        tag.putBoolean("void_version", voidVersion);
        return tag;
    }
}
