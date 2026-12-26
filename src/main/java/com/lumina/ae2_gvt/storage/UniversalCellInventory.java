package com.lumina.ae2_gvt.storage;

import appeng.api.config.Actionable;
import appeng.api.config.IncludeExclude;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.CellState;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.core.definitions.AEItems;
import appeng.util.ConfigInventory;
import appeng.util.prioritylist.IPartitionList;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * An open universal cell. AE2's own cell inventory is of one key type, so this is one for all of them, with the same rules for
 * bytes ({@link CellSpace}), partitions and upgrade cards, and saved in the item the same way.
 */
final class UniversalCellInventory implements StorageCell {
    /** as AE2's own cells are saved, and as these were when they were AE2's and held only FE */
    private static final String KEYS = "keys", AMOUNTS = "amts", COUNT = "ic";
    /** what the amounts fill, for {@link #status} */
    private static final String BYTES = "ae2_gvt:bytes";

    private final UniversalCell cell;
    private final ItemStack stack;
    private final ISaveProvider host;
    private final CellSpace space;
    private final IPartitionList partition;
    private final IncludeExclude partitionMode;
    private final boolean fuzzy, voids;
    /** with an equal distribution card, between how many keys the room is shared out; else 0 */
    private final int shares;

    private final Object2LongOpenHashMap<AEKey> contents = new Object2LongOpenHashMap<>();
    /** the amounts of each key type together */
    private final Reference2LongOpenHashMap<AEKeyType> stored = new Reference2LongOpenHashMap<>();
    private boolean saved = true;

    UniversalCellInventory(UniversalCell cell, ItemStack stack, ISaveProvider host) {
        this.cell = cell;
        this.stack = stack;
        this.host = host;
        this.space = new CellSpace(cell.totalBytes(), cell.bytesPerType(), UniversalCell.maxTypes());

        IUpgradeInventory upgrades = cell.getUpgrades(stack);
        ConfigInventory config = cell.getConfigInventory(stack);
        var filter = IPartitionList.builder();
        fuzzy = upgrades.isInstalled(AEItems.FUZZY_CARD);
        if (fuzzy)
            filter.fuzzyMode(cell.getFuzzyMode(stack));
        filter.addAll(config.keySet());
        partition = filter.build();
        partitionMode = upgrades.isInstalled(AEItems.INVERTER_CARD) ? IncludeExclude.BLACKLIST : IncludeExclude.WHITELIST;
        voids = upgrades.isInstalled(AEItems.VOID_CARD);
        if (!upgrades.isInstalled(AEItems.EQUAL_DISTRIBUTION_CARD))
            shares = 0;
        else if (!fuzzy && partitionMode == IncludeExclude.WHITELIST && !config.keySet().isEmpty())
            shares = config.keySet().size();
        else
            shares = UniversalCell.maxTypes();

        load();
    }

    private void load() {
        CompoundTag tag = stack.getTag();
        if (tag == null)
            return;
        long[] amounts = tag.getLongArray(AMOUNTS);
        ListTag keys = tag.getList(KEYS, Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(amounts.length, keys.size()); i++) {
            // null: of a mod that is gone. Several may be read as one: FE of ours is Applied Flux's when that is installed
            AEKey key = AEKey.fromTagGeneric(keys.getCompound(i));
            if (key != null && amounts[i] > 0)
                add(key, amounts[i]);
        }
    }

    @Override
    public void persist() {
        if (saved)
            return;
        CompoundTag tag = stack.getOrCreateTag();
        if (contents.isEmpty()) {
            tag.remove(KEYS);
            tag.remove(AMOUNTS);
            tag.remove(COUNT);
            tag.remove(BYTES);
        } else {
            ListTag keys = new ListTag();
            long[] amounts = new long[contents.size()];
            long count = 0;
            for (var entry : contents.object2LongEntrySet()) {
                amounts[keys.size()] = entry.getLongValue();
                count += entry.getLongValue();
                keys.add(entry.getKey().toTagGeneric());
            }
            tag.put(KEYS, keys);
            tag.putLongArray(AMOUNTS, amounts);
            tag.putLong(COUNT, count);
            tag.putLong(BYTES, amountBytes());
        }
        saved = true;
    }

    private void changed() {
        saved = false;
        if (host != null)
            host.saveChanges();     // it calls persist() when it is saved itself
        else
            persist();
    }

    private void add(AEKey key, long amount) {
        contents.addTo(key, amount);
        stored.addTo(key.getType(), amount);
    }

    private long amountBytes() {
        long bytes = 0;
        for (var type : stored.reference2LongEntrySet())
            bytes += CellSpace.bytes(type.getLongValue(), type.getKey().getAmountPerByte());
        return bytes;
    }

    long usedBytes() {
        return space.used(contents.size(), amountBytes());
    }

    int storedTypes() {
        return contents.size();
    }

    boolean isPartitioned() {
        return !partition.isEmpty();
    }

    boolean isFuzzy() {
        return fuzzy;
    }

    IncludeExclude partitionMode() {
        return partitionMode;
    }

    private long room(AEKey key) {
        int perByte = key.getType().getAmountPerByte();
        long room = space.room(contents.size(), amountBytes(), !contents.containsKey(key), stored.getLong(key.getType()), perByte);
        return shares == 0 ? room : Math.min(room, Math.max(0, space.evenShare(shares, perByte) - contents.getLong(key)));
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount <= 0 || !partition.matchesFilter(what, partitionMode) || !fitsInside(what))
            return 0;
        long in = Math.min(amount, room(what));
        if (in > 0 && mode == Actionable.MODULATE) {
            add(what, in);
            changed();
        }
        // a void card destroys what does not fit of the keys the cell is for: the partition's, else those it holds
        return voids && (isPartitioned() || in > 0 || contents.containsKey(what)) ? amount : in;
    }

    /** As in AE2, a cell goes into another one only when empty. A black hole disk is just an id: its contents are in the world. */
    private static boolean fitsInside(AEKey what) {
        if (!(what instanceof AEItemKey item) || item.getItem() instanceof BlackHoleCell)
            return true;
        StorageCell inner = StorageCells.getCellInventory(item.toStack(), null);
        return inner == null || inner.canFitInsideCell();
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        long have = contents.getLong(what);
        long out = Math.min(amount, have);
        if (out <= 0)
            return 0;
        if (mode == Actionable.MODULATE) {
            if (out == have)
                contents.removeLong(what);
            else
                contents.put(what, have - out);
            stored.addTo(what.getType(), -out);
            changed();
        }
        return out;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        for (var entry : contents.object2LongEntrySet())
            out.add(entry.getKey(), entry.getLongValue());
    }

    @Override
    public CellState getStatus() {
        return status(cell, space, contents.size(), amountBytes());
    }

    private static CellState status(UniversalCell cell, CellSpace space, int keys, long amountBytes) {
        if (keys == 0)
            return CellState.EMPTY;
        long free = space.free(keys, amountBytes);
        if (free <= 0)
            return CellState.FULL;
        return free > cell.bytesPerType() && keys < UniversalCell.maxTypes() ? CellState.NOT_EMPTY : CellState.TYPES_FULL;
    }

    /** Of a cell in an inventory, whose light is drawn every frame: without reading all its keys. */
    static CellState status(UniversalCell cell, ItemStack stack) {
        CompoundTag tag = stack.getTag();
        int keys = tag == null ? 0 : tag.getLongArray(AMOUNTS).length;
        if (keys > 0 && !tag.contains(BYTES))
            return new UniversalCellInventory(cell, stack, null).getStatus();     // from when it held only FE
        return status(cell, new CellSpace(cell.totalBytes(), cell.bytesPerType(), UniversalCell.maxTypes()), keys,
                tag == null ? 0 : tag.getLong(BYTES));
    }

    @Override
    public double getIdleDrain() {
        return cell.idleDrain();
    }

    @Override
    public boolean canFitInsideCell() {
        return contents.isEmpty();
    }

    @Override
    public Component getDescription() {
        return stack.getHoverName();
    }
}
