package com.lumina.ae2_gvt.storage;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

import com.lumina.ae2_gvt.AE2GravityTech;

import appeng.api.stacks.AEKey;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;

/**
 * What a black hole disk holds, kept with the world: it may hold more than an item could carry, so the item has only its id. Each disk
 * has a file of its own, read when it is first used and written only when it changed. Amounts are saved as text, any number of digits.
 */
public final class BlackHoleDisk extends SavedData {
    /** The folder of the disks, and the name of the file that used to hold all of them. */
    private static final String NAME = "ae2_gvt_black_hole_disks";
    /** The server whose old file has been seen to, and whether that went well. */
    private static WeakReference<MinecraftServer> seen = new WeakReference<>(null);
    private static boolean readable;

    final Map<AEKey, BigInteger> contents = new ConcurrentHashMap<>();

    private BlackHoleDisk() {
    }

    /** Null if what it holds cannot be read: it must not pass for empty then, and be saved so. */
    @Nullable
    static synchronized BlackHoleDisk of(MinecraftServer server, UUID id) {
        DimensionDataStorage storage = server.overworld().getDataStorage();
        Path data = server.getWorldPath(LevelResource.ROOT).resolve("data");
        if (seen.get() != server) {
            seen = new WeakReference<>(server);
            readable = false;
            try {
                Files.createDirectories(data.resolve(NAME));
                if (Files.exists(data.resolve(NAME + ".dat")))
                    split(data, storage.readTagFromDisk(NAME, null, SharedConstants.getCurrentVersion().getDataVersion().getVersion()).getCompound("data"));
                readable = true;
            } catch (IOException | RuntimeException e) {
                AE2GravityTech.LOGGER.error("could not split {}.dat into a file for each black hole disk; those without one stay closed", NAME, e);
            }
        }
        String name = NAME + "/" + id;
        BlackHoleDisk disk = storage.get(new Factory<>(BlackHoleDisk::new, BlackHoleDisk::load), name);
        if (disk == null && readable && !Files.exists(data.resolve(name + ".dat"))) {
            disk = new BlackHoleDisk();
            storage.set(name, disk);
        }
        return disk;
    }

    /** A new one, holding that. */
    static synchronized UUID create(MinecraftServer server, Map<AEKey, BigInteger> contents) {
        UUID id = UUID.randomUUID();
        BlackHoleDisk disk = of(server, id);
        if (disk == null) {
            // nothing of it can be in the old file
            disk = new BlackHoleDisk();
            server.overworld().getDataStorage().set(NAME + "/" + id, disk);
        }
        disk.contents.putAll(contents);
        disk.setDirty();
        return id;
    }

    /**
     * Gives each disk of the old file its own. The old one is renamed only after all are written, and those already there are
     * left alone, so that it can be broken off anywhere and begun again.
     */
    static void split(Path data, CompoundTag old) throws IOException {
        ListTag list = old.getList("disks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag disk = list.getCompound(i);
            Path file = data.resolve(NAME).resolve(disk.getUUID("id") + ".dat");
            if (Files.exists(file))
                continue;
            // as it stands, so that things of mods that are not there now are kept too
            CompoundTag one = new CompoundTag();
            one.put("stored", disk.getList("stored", Tag.TAG_COMPOUND));
            write(one, file);
        }
        Files.move(data.resolve(NAME + ".dat"), data.resolve(NAME + "_old.dat"), StandardCopyOption.REPLACE_EXISTING);
        AE2GravityTech.LOGGER.info("black hole disks: {} moved to files of their own; {}_old.dat is a backup", list.size(), NAME);
    }

    /** All at once or not at all. */
    private static void write(CompoundTag data, Path file) throws IOException {
        CompoundTag tag = new CompoundTag();
        tag.put("data", data);
        NbtUtils.addCurrentDataVersion(tag);
        IOUtilities.writeNbtCompressed(tag, file);
    }

    private static BlackHoleDisk load(CompoundTag tag, HolderLookup.Provider registries) {
        BlackHoleDisk disk = new BlackHoleDisk();
        ListTag stored = tag.getList("stored", Tag.TAG_COMPOUND);
        for (int i = 0; i < stored.size(); i++) {
            CompoundTag entry = stored.getCompound(i);
            AEKey key = AEKey.fromTagGeneric(registries, entry.getCompound("key"));
            if (key == null)
                continue;
            try {
                BigInteger amount = new BigInteger(entry.getString("amount"));
                if (amount.signum() > 0)
                    disk.contents.put(key, amount);
            } catch (NumberFormatException ignored) {
                // a broken entry is dropped rather than the whole disk
            }
        }
        return disk;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag stored = new ListTag();
        contents.forEach((key, amount) -> {
            CompoundTag entry = new CompoundTag();
            entry.put("key", key.toTagGeneric(registries));
            entry.putString("amount", amount.toString());
            stored.add(entry);
        });
        tag.put("stored", stored);
        return tag;
    }

    /** An empty disk needs no file. */
    @Override
    public void save(File file, HolderLookup.Provider registries) {
        if (!isDirty() || !contents.isEmpty()) {
            super.save(file, registries);
            return;
        }
        // after a write that may still be waiting
        IOUtilities.withIOWorker(() -> {
            try {
                Files.deleteIfExists(file.toPath());
            } catch (IOException e) {
                AE2GravityTech.LOGGER.error("could not delete the file of an empty black hole disk: {}", file, e);
            }
        });
        setDirty(false);
    }
}
