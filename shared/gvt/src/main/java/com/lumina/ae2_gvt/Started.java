package com.lumina.ae2_gvt;

import com.lumina.bridge.Platform;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.World;
import com.lumina.twinstar.usage.Usage;

/** What is done anew with each server: its first world tells that one starts. */
final class Started implements Structures.Watcher {
    private static final String HOME = "minecraft:overworld";

    private Started(World world) {
        if (world.name().equals(HOME)) {
            Settings.read();
            Usage.start();
        }
    }

    static void start(Platform platform) {
        platform.structures().watch("started", (world, dirty) -> new Started(world));
    }

    @Override
    public void load(Data saved) {
    }

    @Override
    public void save(Data out) {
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
    }
}
