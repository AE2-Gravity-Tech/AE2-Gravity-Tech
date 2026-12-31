package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.storage.Fe;
import com.lumina.ae2_gvt.storage.Storage;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.port.IBigStorage;
import com.lumina.bridge.port.World;
import com.lumina.bridge.port.WorldActions;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;

/** The storage cells in a running world: what fits, amounts beyond a long, what never runs out, and the disk that pours out. */
final class StorageCheck {
    /** In a row from west to east: a drive, an assembly to look through, the white hole cell. The front of the drive, to the north, joins nothing. */
    static final Pos DRIVE = Pos.of(40, 101, 90), LOOK = Pos.of(41, 101, 90);
    private static final Pos ENERGY = Pos.of(39, 101, 90), WHITE_HOLE = Pos.of(42, 101, 90);
    private static final String ID = "ae2_gvt:";
    private static final int SMALL = 0, GRAVITONS = 1, DISK = 2, RECOVERY = 3, ENDLESS = 4;
    private static final BigInteger HUGE = BigInteger.TEN.pow(30);
    private static final long LEFT = 12_345;

    private final World world;
    private final OrderCheck.Stage stage;
    private final Key coal, stone, disk = Hub.items.named(ID + "black_hole_storage_cell");
    private int step, passed;
    private long since;

    StorageCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
        coal = stage.item("coal");
        stone = stage.item("stone");
        since = world.getGameTime();
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    private static Network network(World world) {
        return ((Assembly) world.machine(LOOK)).network();
    }

    private void next() {
        step++;
        since = world.getGameTime();
    }

    static int after(World world, OrderCheck.Stage stage) {
        Network network = network(world);
        BigInteger coal = network.bigStorages().get(0).getAmount(stage.item("coal"));
        long stone = network.storage().extract(stage.item("stone"), Long.MAX_VALUE, true);
        if (!coal.equals(HUGE) || stone != LEFT)
            throw new AssertionError("the disks after a restart: " + coal + " coal, " + stone + " stone");
        return 2;
    }

    /** Once a tick; how many answers when it is done, 0 until then. */
    int tick() {
        long waited = world.getGameTime() - since;
        if (waited > 400)
            throw new AssertionError("step " + step + " of the storage check does not end");
        switch (step) {
            case 0:
                stage.load(DRIVE, 4);
                WorldActions hands = world.actions();
                same(hands.place(ENERGY, stage.item("energy")), 1L, "energy");
                same(hands.place(DRIVE, stage.item("drive")), 1L, "a drive");
                same(hands.place(LOOK, Hub.items.named(ID + "pattern_assembly")), 1L, "an assembly");
                stage.cell(DRIVE, SMALL, Hub.items.named(ID + "fe_storage_cell_1k"));
                next();
                break;
            case 1:
                if (waited < 60 || !stage.isOnline(DRIVE) || network(world) == null)
                    break;
                // 1024 bytes: two for the kind of thing, 8 items in each of the others
                Network network = network(world);
                same(network.storage().insert(coal, 1_000_000, true), 1022 * 8L, "a kilobyte of coal, asked");
                same(network.storage().insert(coal, 1_000_000, false), 1022 * 8L, "and stored");
                same(network.storage().insert(stone, 1, false), 0L, "it is full");
                same(network.storage().extract(coal, 1022 * 8 - 80, false), 1022 * 8L - 80, "taken out again, but for ten bytes");
                // where FE is Applied Flux's, its settings say how much a byte holds
                long fe = network.storage().insert(Fe.key(), Long.MAX_VALUE, false);
                same(Fe.key().id().startsWith(ID) ? fe == 1010 * 10_000L : fe > 0 && fe % 1010 == 0, true, "FE, ten thousand a byte: " + fe);
                same(network.storage().extract(Fe.key(), Long.MAX_VALUE, false), fe, "and out");
                same(network.storage().extract(coal, 100, false), 80L, "the last coal");
                same(network.storage().insert(stage.water(), 5000, false), 5000L, "water beside them");
                same(network.storage().extract(stage.water(), Long.MAX_VALUE, false), 5000L, "and out");
                same(network.storage().insert(disk, 1, false), 1L, "an empty disk may lie in a cell");
                same(network.storage().extract(disk, 1, false), 1L, "and comes out");
                stage.cell(DRIVE, GRAVITONS, Hub.items.named(ID + "graviton_storage_cell_4k"));
                stage.cell(DRIVE, SMALL, null);
                next();
                break;
            case 2:
                if (waited < 5)
                    break;
                network = network(world);
                same(network.storage().insert(coal, 10, false), 0L, "no coal in a graviton cell");
                same(network.storage().insert(Gravitons.graviton(), 1_000_000, false), (4096 - 32) * 8L, "four kilobytes of gravitons");
                same(network.isEndless(Gravitons.graviton()), false, "which end");
                stage.cell(DRIVE, ENDLESS, Hub.items.named(ID + "infinite_graviton_storage_cell"));
                stage.cell(DRIVE, DISK, disk);
                next();
                break;
            case 3:
                if (waited < 5)
                    break;
                network = network(world);
                same(network.isEndless(Gravitons.antigraviton()) && !network.isEndless(coal), true, "the creative cell has no end");
                same(network.storage().extract(Gravitons.antigraviton(), 1L << 60, false), 1L << 60, "it gives any amount");
                stage.cell(DRIVE, ENDLESS, null);
                same(network.bigStorages().size(), 1, "one that counts beyond a long");
                IBigStorage big = network.bigStorages().get(0);
                same(big.insertBig(coal, HUGE, false), HUGE, "a quintillion trillion coal");
                same(network.storage().extract(coal, Long.MAX_VALUE, true), Long.MAX_VALUE, "AE2 sees as much of it as it can count");
                same(big.insertBig(disk, BigInteger.ONE, false), BigInteger.ZERO, "no disk into a disk");
                same(network.storage().insert(coal, Long.MAX_VALUE, false), Long.MAX_VALUE, "more through AE2");
                same(network.storage().extract(coal, Long.MAX_VALUE, false), Long.MAX_VALUE, "and back");
                same(big.getAmount(coal), HUGE, "to the last one");
                long[] listed = {0};
                network.storage().forEach((key, amount) -> listed[0] += key.equals(coal) ? 1 : 0);
                same(listed[0], 1L, "once in the network's list");
                Map<Key, Long> held = new LinkedHashMap<>();
                held.put(stone, LEFT);
                Storage.recover(held, (key, count) -> stage.cell(DRIVE, RECOVERY, key));
                next();
                break;
            case 4:
                if (waited < 45)
                    break;
                network = network(world);
                same(network.bigStorages().get(0).getAmount(stone), BigInteger.valueOf(LEFT), "the recovery disk gave all to the other");
                same(stage.inDrive(DRIVE, RECOVERY), false, "and is gone");
                same(network.bigStorages().size(), 1, "only the black hole disk is left");
                same(world.actions().place(WHITE_HOLE, Hub.items.named(ID + "white_hole_energy_cell")), 1L, "a white hole cell");
                next();
                break;
            case 5:
                if (waited < 45)
                    break;
                network = network(world);
                same(network.isEndless(Fe.key()), true, "FE without end");
                same(network.storage().extract(Fe.key(), 1L << 61, false), 1L << 61, "as much as is asked");
                same(network.power().extract(1e12, false), 1e12, "and power");
                same(network.storage().insert(Fe.key(), 5, true) <= 5, true, "it takes none in");
                // a machine it feeds
                same(world.storage().energy(WHITE_HOLE, Face.UP) == null, true, "it shows no energy to cables");
                return passed;
            default:
                throw new IllegalStateException();
        }
        return 0;
    }
}
