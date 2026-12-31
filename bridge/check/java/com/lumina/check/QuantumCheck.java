package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.quantum.Quantum;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Channels;
import com.lumina.bridge.port.World;
import com.lumina.bridge.port.WorldActions;

/** Two networks apart from each other, joined by quantum controllers on one frequency. */
final class QuantumCheck {
    /** From west to east: energy, the controller, a drive or an assembly, whose fronts to the north join nothing. */
    static final Pos MASTER = Pos.of(61, 101, 120), SLAVE = Pos.of(61, 101, 150);
    private static final Pos DRIVE = MASTER.offset(1, 0, 0), ENERGY = MASTER.offset(-1, 0, 0), LOOK = SLAVE.offset(1, 0, 0), FAR_ENERGY = SLAVE.offset(-1, 0, 0);
    private static final long FEW = 100;

    private final World world;
    private final OrderCheck.Stage stage;
    private final Key coal, controller = Hub.items.named("ae2_gvt:quantum_controller");
    private int step, passed;
    private long since;

    QuantumCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
        coal = stage.item("coal");
        since = world.getGameTime();
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted + "; " + Quantum.about(world, MASTER) + " and " + Quantum.about(world, SLAVE));
        passed++;
    }

    private static long coal(World world, Key coal) {
        Assembly look = (Assembly) world.machine(LOOK);
        return look == null || look.network() == null ? -1 : look.network().storage().extract(coal, Long.MAX_VALUE, true);
    }

    private void next() {
        step++;
        since = world.getGameTime();
    }

    static int after(World world, OrderCheck.Stage stage) {
        if (coal(world, stage.item("coal")) != FEW)
            throw new AssertionError("the quantum link after a restart: " + coal(world, stage.item("coal")) + "; " + Quantum.about(world, MASTER) + " and " + Quantum.about(world, SLAVE));
        return 1;
    }

    /** Once a tick; how many answers when it is done, 0 until then. */
    int tick() {
        long waited = world.getGameTime() - since;
        if (waited > 600)
            throw new AssertionError("step " + step + " of the quantum check does not end; " + Quantum.about(world, MASTER) + " and " + Quantum.about(world, SLAVE));
        switch (step) {
            case 0:
                WorldActions hands = world.actions();
                stage.load(MASTER, 40);
                same(hands.place(ENERGY, stage.item("energy")), 1L, "energy");
                same(hands.place(MASTER, controller), 1L, "a quantum controller");
                same(hands.place(DRIVE, stage.item("drive")), 1L, "a drive at it");
                stage.cell(DRIVE);
                same(hands.place(FAR_ENERGY, stage.item("energy")), 1L, "energy far off");
                same(hands.place(SLAVE, controller), 1L, "another there");
                same(hands.place(LOOK, Hub.items.named("ae2_gvt:pattern_assembly")), 1L, "an assembly at that");
                next();
                break;
            case 1:
                Channels channels = world.channels(MASTER);
                if (waited < 80 || !stage.isOnline(DRIVE) || channels == null || !channels.online())
                    break;
                same(channels.all() == -1 || channels.all() == 6 * 32, true, "a controller's channels: " + channels);
                same(stage.store(DRIVE, coal, FEW), FEW, "coal in the first network");
                same(coal(world, coal), 0L, "none in the second");
                Quantum.set(world, MASTER, "master", "home");
                Quantum.set(world, SLAVE, "slave", "away");
                next();
                break;
            case 2:
                if (waited < 60)
                    break;
                same(Quantum.about(world, SLAVE).contains("NO_MASTER"), true, "nobody else is on that frequency");
                same(coal(world, coal) != FEW, true, "still two networks");
                Quantum.set(world, SLAVE, "slave", "home");
                next();
                break;
            case 3:
                if (waited < 60 || coal(world, coal) != FEW)
                    break;
                same(Quantum.about(world, SLAVE).contains("SLAVE"), true, "joined");
                same(Quantum.about(world, MASTER).contains("MASTER 1"), true, "with one slave");
                same(stage.isOnline(DRIVE), true, "and no two controllers in one network");
                Quantum.set(world, SLAVE, "off", "home");
                next();
                break;
            case 4:
                if (waited < 60 || coal(world, coal) != 0)
                    break;
                same(coal(world, coal), 0L, "a network of its own again");
                Quantum.set(world, SLAVE, "slave", "home");
                next();
                break;
            case 5:
                if (waited < 60 || coal(world, coal) != FEW)
                    break;
                same(coal(world, coal), FEW, "and joined once more");
                return passed;
            default:
                throw new IllegalStateException();
        }
        return 0;
    }
}
