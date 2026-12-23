package com.lumina.ae2_gvt.hole;

import com.lumina.twinstar.platform.BulkDrop;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;

/** What a hole has made of the items pushed into it and nothing has taken yet; any number of each. */
final class HoleOutput {
    /** kinds of result held at once */
    static final int KINDS = 9;

    private static final class Entry {
        private final ItemStack item;
        private long count;

        private Entry(ItemStack item, long count) {
            this.item = item;
            this.count = count;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    boolean isEmpty() {
        return entries.isEmpty();
    }

    private Entry find(ItemStack item) {
        return entries.stream().filter(e -> ItemStack.isSameItemSameComponents(e.item, item)).findFirst().orElse(null);
    }

    boolean fits(ItemStack item) {
        return entries.size() < KINDS || find(item) != null;
    }

    void add(ItemStack item, long count) {
        Entry entry = find(item);
        if (entry == null)
            entries.add(new Entry(item.copyWithCount(1), count));
        else
            entry.count += count;
    }

    ItemStack get(int index) {
        if (index < 0 || index >= entries.size())
            return ItemStack.EMPTY;
        Entry entry = entries.get(index);
        return entry.item.copyWithCount((int) Math.min(Integer.MAX_VALUE, entry.count));
    }

    ItemStack extract(int index, int amount, boolean simulate) {
        ItemStack there = get(index);
        if (there.isEmpty() || amount <= 0)
            return ItemStack.EMPTY;
        // past the stack size when asked for more: a pile of a million leaves in one go
        ItemStack taken = there.copyWithCount(Math.min(amount, there.getCount()));
        if (!simulate) {
            Entry entry = entries.get(index);
            entry.count -= taken.getCount();
            if (entry.count <= 0)
                entries.remove(index);
        }
        return taken;
    }

    /** Hands on what {@code target} has room for; true if anything moved. */
    boolean pushInto(IItemHandler target) {
        boolean moved = false;
        for (int i = entries.size() - 1; i >= 0; i--) {
            ItemStack offer = get(i);
            int count = offer.getCount();
            int taken = count - ItemHandlerHelper.insertItemStacked(target, offer, false).getCount();
            if (taken > 0) {
                extract(i, taken, false);
                moved = true;
            }
        }
        return moved;
    }

    /** The block is gone: what it held is left lying there. */
    void spill(ServerLevel level, double x, double y, double z) {
        for (Entry entry : entries)
            BulkDrop.spawn(level, x, y, z, entry.item, entry.count, 0);
        entries.clear();
    }

    ListTag save(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry entry : entries) {
            CompoundTag one = new CompoundTag();
            one.put("item", entry.item.save(registries));
            one.putLong("count", entry.count);
            list.add(one);
        }
        return list;
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        entries.clear();
        for (Tag element : tag.getList("output", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) element;
            ItemStack item = ItemStack.parseOptional(registries, one.getCompound("item"));
            if (!item.isEmpty())
                add(item, one.getLong("count"));
        }
    }
}
