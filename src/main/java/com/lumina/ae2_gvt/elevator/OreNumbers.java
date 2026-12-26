package com.lumina.ae2_gvt.elevator;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The circuit number of each ore, by what mining it gives, kept with the world: an ore keeps its own for ever, and the ones that mods bring later come
 * after, so a stock assembly never turns to another ore by itself.
 */
final class OreNumbers extends SavedData {
    private static final String NAME = "ae2_gvt_ore_numbers";

    /** Item ids; the first has number 1. */
    private final List<String> ores = new ArrayList<>();

    private OreNumbers() {
    }

    static OreNumbers of(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(new Factory<>(OreNumbers::new, OreNumbers::load), NAME);
    }

    int number(Item kind) {
        String id = BuiltInRegistries.ITEM.getKey(kind).toString();
        int at = ores.indexOf(id);
        if (at < 0) {
            at = ores.size();
            ores.add(id);
            setDirty();
        }
        return at + 1;
    }

    private static OreNumbers load(CompoundTag tag, HolderLookup.Provider registries) {
        OreNumbers numbers = new OreNumbers();
        for (Tag id : tag.getList("ores", Tag.TAG_STRING))
            numbers.ores.add(id.getAsString());
        return numbers;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        ores.forEach(id -> list.add(StringTag.valueOf(id)));
        tag.put("ores", list);
        return tag;
    }
}
