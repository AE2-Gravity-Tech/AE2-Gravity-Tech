package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assemblies;
import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.power.Generator;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.bridge.screen.ScreenSpec;
import com.lumina.lmb.world.Multiblocks;

import java.util.Collections;

/** The three generators on a network that has no other energy, in a running world. */
final class PowerCheck {
    /** The front of the drive looks north. */
    static final Pos CRYSTAL = Pos.of(51, 101, 20), GRAVITON = Pos.of(54, 101, 20), ACCRETION = Pos.of(55, 101, 20);
    private static final Pos BATTERY = Pos.of(50, 101, 20), DRIVE = Pos.of(52, 101, 20), ASSEMBLY = Pos.of(53, 101, 20);
    private static final String ID = "ae2_gvt:";

    private final World world;
    private final OrderCheck.Stage stage;
    private final Structures blocks = Multiblocks.game();
    private final Key dust = Hub.items.named(ID + "gravity_dust"), paradox = Hub.items.named(ID + "paradox_dust");
    private int step, passed;
    private long since;

    PowerCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
        since = world.getGameTime();
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    private void near(double got, double wanted, double off, String what) {
        same(Math.abs(got - wanted) <= off, true, what + ": " + got + " for " + wanted);
    }

    private void place(Pos pos, String id) {
        same(blocks.place(world, pos, new Block(ID + id, null, Half.WHOLE)), true, "places " + id);
    }

    private double energy() {
        return ((Assembly) world.machine(ASSEMBLY)).network().power().extract(1e15, true);
    }

    private void empty() {
        ((Assembly) world.machine(ASSEMBLY)).network().power().extract(energy() - 1000, false);
    }

    private Data shown(Pos pos, ScreenSpec screen) {
        Data out = new Data();
        screen.panel().apply(world.machine(pos)).show(out);
        return out;
    }

    private void next() {
        step++;
        since = world.getGameTime();
    }

    /** Once a tick; how many answers when it is done, 0 until then. */
    int tick() {
        long waited = world.getGameTime() - since;
        if (waited > 600)
            throw new AssertionError("step " + step + " of the generators does not end");
        switch (step) {
            case 0:
                stage.load(CRYSTAL, 16);
                same(world.actions().place(BATTERY, stage.item("battery")), 1L, "an energy cell without energy");
                place(CRYSTAL, "crystal_generator");
                same(world.actions().place(DRIVE, stage.item("drive")), 1L, "a drive");
                stage.cell(DRIVE);
                same(blocks.place(world, ASSEMBLY, new Block(Assemblies.STOCK, null, Half.WHOLE)), true, "something of ours on the network");
                next();
                break;
            case 1:
                if (waited < 60)
                    break;
                same(stage.isOnline(DRIVE), false, "nothing works without energy");
                same(world.storage().insert(CRYSTAL, Collections.singletonList(Face.UP), stage.item("coal"), 1), 0L, "coal does not burn");
                same(world.storage().insert(CRYSTAL, Collections.singletonList(Face.UP), dust, 3), 3L, "dust by a pipe");
                same(world.storage().retrieve(CRYSTAL, dust, 1, (k, n) -> { }), 0L, "which does not come out again");
                next();
                break;
            case 2:
                if (waited < 60)
                    break;
                same(stage.isOnline(DRIVE), true, "the network has started");
                same(shown(CRYSTAL, Generator.CRYSTAL_SCREEN).getLong("output"), 1000L, "2,000 FE are 1,000 AE a tick");
                next();
                break;
            case 3:
                if (waited < 80)
                    break;
                same(shown(CRYSTAL, Generator.CRYSTAL_SCREEN).getLong("output"), 0L, "three dust last six seconds");
                near(energy(), 120_000, 6_000, "all of it is in the network");
                same(stage.store(DRIVE, paradox, 1), 1L, "paradox dust in the network");
                empty();
                next();
                break;
            case 4:
                if (waited < 60)
                    break;
                same(stage.stored(DRIVE, paradox), 0L, "is taken from there");
                near(energy(), 81_000, 3_000, "and gives twice as much");
                place(GRAVITON, "graviton_generator");
                next();
                break;
            case 5:
                if (waited < 40)
                    break;
                stage.holdsMatter(DRIVE);
                next();
                break;
            case 6:
                if (waited < 5)
                    break;
                Generator.PLAIN_SCREEN.panel().apply(world.machine(GRAVITON)).act(null, "take", 2);
                same(stage.store(DRIVE, Gravitons.graviton(), 3) + stage.store(DRIVE, Gravitons.antigraviton(), 3), 6L, "gravitons");
                next();
                break;
            case 7:
                if (waited < 70)
                    break;
                same(stage.stored(DRIVE, Gravitons.antigraviton()), 0L, "an antigraviton a second");
                same(stage.stored(DRIVE, Gravitons.graviton()), 3L, "and no other, as it is set");
                same(energy() > 150_000, true, "the cell is full: " + energy());
                place(ACCRETION, "accretion_generator");
                next();
                break;
            case 8:
                if (waited < 10)
                    break;
                same(shown(ACCRETION, Generator.PLAIN_SCREEN).getLong("output"), 0L, "nothing without a hole");
                place(ACCRETION.relative(Face.UP, 1), "white_hole");
                empty();
                next();
                break;
            case 9:     // AE2 says a network has no energy for a while after it has some again
                if (waited < 60)
                    break;
                same(shown(ACCRETION, Generator.PLAIN_SCREEN).getLong("output"), 500_000L, "a white hole feeds it");
                same(shown(ACCRETION, Generator.PLAIN_SCREEN).getInt("holes"), 1, "one it is");
                same(energy() > 150_000, true, "full again: " + energy());
                blocks.erase(world, ACCRETION.relative(Face.UP, 1));
                same(world.storage().insert(CRYSTAL, Collections.singletonList(Face.UP), dust, 9), 9L, "nine dust");
                stage.breakBlock(CRYSTAL);
                int fell = 0;
                for (com.lumina.bridge.content.Life.Lying item : world.life().lying(CRYSTAL.x() + 0.5, CRYSTAL.y() + 0.5, CRYSTAL.z() + 0.5, 3))
                    fell += item.key().equals(dust) ? item.count() : 0;
                same(fell, 9, "fall out of a broken one");
                place(CRYSTAL, "crystal_generator");
                return passed;
            default:
                throw new IllegalStateException();
        }
        return 0;
    }
}
