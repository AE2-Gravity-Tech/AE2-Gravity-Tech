package com.lumina.ae2_gvt.hole;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Where a black hole once was and is no more, kept with each dimension, so the 引力波探測器 passes over
 * it even while its chunk is unloaded.
 */
public final class GoneHoles extends SavedData {
    private static final String NAME = "ae2_gvt_gone_holes";

    private final LongOpenHashSet positions = new LongOpenHashSet();

    private GoneHoles() {
    }

    public static GoneHoles of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(GoneHoles::new, GoneHoles::load), NAME);
    }

    public boolean contains(BlockPos pos) {
        return positions.contains(pos.asLong());
    }

    public void set(BlockPos pos, boolean gone) {
        if (gone ? positions.add(pos.asLong()) : positions.remove(pos.asLong()))
            setDirty();
    }

    private static GoneHoles load(CompoundTag tag, HolderLookup.Provider registries) {
        GoneHoles data = new GoneHoles();
        for (long pos : tag.getLongArray("positions"))
            data.positions.add(pos);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("positions", positions.toLongArray());
        return tag;
    }
}
