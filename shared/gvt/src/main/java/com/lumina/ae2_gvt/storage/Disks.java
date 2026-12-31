package com.lumina.ae2_gvt.storage;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Platform;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the black hole disks hold, kept with the world: a file for each, read when it is first used and written with the world when it has changed. Amounts are
 * saved as text, any number of digits.
 */
final class Disks implements Structures.Watcher {
    private static final String HOME = "minecraft:overworld", FOLDER = "data/ae2_gvt_disks";
    private static @Nullable Platform platform;
    private static @Nullable Disks here;

    private final Runnable dirty;
    private final Path folder;
    private final Map<String, Disk> open = new HashMap<>();

    static final class Disk {
        private final String name;
        final Map<Key, BigInteger> amounts = new LinkedHashMap<>();
        /** Of mods that are not there now; they stay in the file. */
        private final List<Data> unread = new ArrayList<>();
        private boolean changed;

        private Disk(String name) {
            this.name = name;
        }
    }

    private Disks(World world, Runnable dirty) {
        this.dirty = dirty;
        folder = platform.worldFolder().resolve(FOLDER);
        if (world.name().equals(HOME))
            here = this;
    }

    static void start(Platform with) {
        platform = with;
        with.structures().watch("disks", Disks::new);
    }

    /** False on a player's computer in another's world. */
    static boolean isOpen() {
        return here != null;
    }

    private Path file(String name) {
        return folder.resolve(name + ".dat");
    }

    /** Null if what it holds cannot be read: it must not pass for empty then, and be saved so. */
    static @Nullable Disk of(String name) {
        if (here == null)
            return null;
        Disk known = here.open.get(name);
        if (known != null || here.open.containsKey(name))
            return known;
        Disk disk = null;
        try {
            // it comes from an item, which could say anything
            disk = new Disk(UUID.fromString(name).toString());
            Path file = here.file(disk.name);
            if (Files.exists(file))
                read(disk, platform.read(file));
        } catch (IOException | RuntimeException e) {
            platform.warn("The black hole disk " + name + " cannot be read and stays shut", e);
            disk = null;
        }
        here.open.put(name, disk);
        return disk;
    }

    /** A new one, holding that. */
    static String create(Map<Key, BigInteger> amounts) {
        Disk disk = new Disk(UUID.randomUUID().toString());
        disk.amounts.putAll(amounts);
        here.open.put(disk.name, disk);
        changed(disk);
        return disk.name;
    }

    static void changed(Disk disk) {
        disk.changed = true;
        if (here != null)
            here.dirty.run();
    }

    private static void read(Disk disk, Data in) {
        for (Data each : in.getList("stored")) {
            Key key = Hub.items.read(each.getData("key"));
            if (key == null) {
                disk.unread.add(each);
                continue;
            }
            BigInteger amount = new BigInteger(each.getString("amount"));
            if (amount.signum() > 0)
                disk.amounts.merge(key, amount, BigInteger::add);
        }
    }

    private void write(Disk disk) throws IOException {
        Path file = file(disk.name);
        if (disk.amounts.isEmpty() && disk.unread.isEmpty()) {
            Files.deleteIfExists(file);
            return;
        }
        DataList stored = new DataList();
        disk.amounts.forEach((key, amount) -> stored.add(new Data().put("key", Hub.items.write(key)).putString("amount", amount.toString())));
        disk.unread.forEach(stored::add);
        Files.createDirectories(file.getParent());
        platform.write(file, new Data().put("stored", stored));
    }

    private void writeAll() {
        for (Disk disk : open.values())
            if (disk != null && disk.changed)
                try {
                    write(disk);
                    disk.changed = false;
                } catch (IOException | RuntimeException e) {
                    platform.warn("The black hole disk " + disk.name + " could not be saved; it is tried again", e);
                    dirty.run();
                }
    }

    /** The world is being saved. */
    @Override
    public void save(Data out) {
        writeAll();
    }

    @Override
    public void load(Data saved) {
    }

    @Override
    public void changed(Pos pos, Structures.Block now) {
    }

    @Override
    public void loaded(int chunkX, int chunkZ) {
    }

    @Override
    public void tick() {
    }

    @Override
    public void closed() {
        writeAll();
        open.clear();
        if (here == this)
            here = null;
    }
}
