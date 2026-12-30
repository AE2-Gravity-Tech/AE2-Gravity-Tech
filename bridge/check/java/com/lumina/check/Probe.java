package com.lumina.check;

import com.lumina.bridge.Face;
import com.lumina.bridge.ModContent;
import com.lumina.bridge.Platform;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;

/** A block that only writes down what its machine is told, so that each version can be asked whether it says all of it. */
public final class Probe implements ModContent {
    @Override
    public void register(Registrar registrar) {
        registrar.block(BlockSpec.of("probe", "ae2_gvt", BlockSpec.Material.STONE, 1, 1).turned(BlockSpec.Turn.FRONT).withMachine(Told::new));
    }

    @Override
    public void start(Platform platform) {
    }

    static final class Told implements Machine {
        final Site site;
        int loaded, started, stopped, broken, ticks, used, before;
        Face at;

        Told(Site site) {
            this.site = site;
        }

        @Override
        public void load(Data saved) {
            loaded++;
            used = before = saved.getInt("used");       // its chunk may come and go while the server runs
        }

        @Override
        public void save(Data out) {
            out.putInt("used", used);
        }

        @Override
        public void started() {
            started++;
        }

        @Override
        public void stopped() {
            stopped++;
        }

        @Override
        public int every() {
            return 5;
        }

        @Override
        public void tick() {
            ticks++;
        }

        @Override
        public void broken(java.util.function.BiConsumer<com.lumina.bridge.key.Key, Long> drops) {
            broken += stopped == 0 ? 1 : 100;       // before it is stopped
        }

        @Override
        public boolean used(Player player, Face face) {
            used++;
            at = face;
            site.changed();
            return player.id() != null;
        }
    }
}
