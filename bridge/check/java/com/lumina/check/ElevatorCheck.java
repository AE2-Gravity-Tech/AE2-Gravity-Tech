package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.assembly.PatternAssembly;
import com.lumina.ae2_gvt.assembly.StockAssembly;
import com.lumina.ae2_gvt.elevator.Elevator;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The space elevator in a running world: its shape, the ores it finds, an order, and mining without one. */
final class ElevatorCheck {
    static final Pos FOOT = Pos.of(100, 80, 300), CONTROLLER = Pos.of(100, 86, 304), PATTERN = Pos.of(102, 86, 304), STOCK = Pos.of(98, 86, 304);
    /** The front of the drive, to the north, joins nothing. */
    static final Pos DRIVE = Pos.of(103, 86, 305);
    private static final Pos ENERGY = Pos.of(102, 86, 305);
    private static final String ID = "ae2_gvt:";
    private static final int UNFORMED = 0, UNCONNECTED = 1, IDLE = 2, RUNNING = 5, A_RUN = 512;

    private final World world;
    private final OrderCheck.Stage stage;
    private final Key probe = Hub.items.named(ID + "gravity_mining_probe"), best = Hub.items.named(ID + "paradox_mining_probe"), stone, iron, coal;
    private int step, passed;
    private long since;

    ElevatorCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
        stone = stage.item("stone");
        iron = stage.item("iron_ore");
        coal = stage.item("coal_ore");
        since = world.getGameTime();
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted + "; " + Multiblocks.problems(world, CONTROLLER, 5) + "; " + shown(world) + " " + stock(world));
        passed++;
    }

    private static Data shown(World world) {
        Data out = new Data();
        if (world.machine(CONTROLLER) != null)
            Elevator.SCREEN.panel().apply(world.machine(CONTROLLER)).show(out);
        return out;
    }

    private static Data stock(World world) {
        Data out = new Data();
        if (world.machine(STOCK) instanceof StockAssembly)
            StockAssembly.SCREEN.panel().apply(world.machine(STOCK)).show(out);
        return out;
    }

    private int state() {
        return shown(world).getInt("state");
    }

    private Assembly assembly(Pos pos) {
        return (Assembly) world.machine(pos);
    }

    private void next() {
        step++;
        since = world.getGameTime();
    }

    private static int circuit(World world, Key ore) {
        for (Data choice : stock(world).getList("choices"))
            if (ore.equals(Hub.items.read(choice.getData("key"))))
                return (int) choice.getLong("amount");
        return 0;
    }

    static int after(World world, OrderCheck.Stage stage) {
        int circuit = circuit(world, stage.item("coal_ore"));
        if (shown(world).getInt("state") == UNFORMED || circuit == 0 || circuit != world.machine(STOCK).settings().getInt("circuit"))
            throw new AssertionError("the elevator after a restart: " + shown(world) + ", coal has " + circuit);
        return 3;
    }

    /** Once a tick; how many answers when it is done, 0 until then. */
    int tick() {
        long waited = world.getGameTime() - since;
        if (waited > 600)
            throw new AssertionError("step " + step + " of the elevator does not end; " + Multiblocks.problems(world, CONTROLLER, 5) + "; " + shown(world));
        switch (step) {
            case 0:
                stage.load(FOOT, 48);
                next();
                break;
            case 1:
                if (waited < 20)
                    break;
                stage.command("gvt elevator build", FOOT);
                same(world.machine(CONTROLLER) instanceof Elevator, true, "the command builds one");
                next();
                break;
            case 2:
                if (waited < 60)
                    break;
                same(state(), UNCONNECTED, "it is complete");
                same(world.actions().place(ENERGY, stage.item("energy")), 1L, "energy");
                same(world.actions().place(DRIVE, stage.item("drive")), 1L, "a drive");
                stage.cell(DRIVE);
                stage.command("gvt elevator ores", FOOT);
                next();
                break;
            case 3:
                if (waited < 80 || !stage.isOnline(DRIVE))
                    break;
                same(state(), IDLE, "it waits for work");
                Map<Key, Long> sent = new LinkedHashMap<>();
                sent.put(probe, 32L);
                sent.put(stone, 128L);
                same(((PatternAssembly) assembly(PATTERN)).push(new Asked(), sent, 1), true, "probes for iron");
                next();
                break;
            case 4:
                if (waited < 40)
                    break;
                same(state(), RUNNING, "on their way");
                same(stage.stored(DRIVE, iron), 0L, "for four seconds");
                next();
                break;
            case 5:
                if (waited < 140)
                    break;
                same(stage.stored(DRIVE, iron), 2L * A_RUN, "iron ore");
                same(stage.stored(DRIVE, stone), 256L, "with more of the stone");
                long back = stage.stored(DRIVE, probe);
                same(back > 10 && back <= 32, true, "most probes come back: " + back);
                same(stage.store(DRIVE, best, 64), 64L, "better ones");
                DataList marks = new DataList();
                marks.add(new Data().putInt("slot", 0).put("key", Hub.items.write(best)));
                marks.add(new Data().putInt("slot", 1).put("key", Hub.items.write(stone)));
                assembly(STOCK).settings(new Data().put("marks", marks), null);
                same(stock(world).getList("choices").size() >= 4, true, "stone holds several ores");
                int number = circuit(world, coal);
                same(number > 0, true, "coal is one of them");
                assembly(STOCK).settings(new Data().put("marks", marks).putInt("circuit", number), null);
                next();
                break;
            case 6:
                if (waited < 45)
                    break;
                long found = stage.stored(DRIVE, coal);
                same(found >= A_RUN && found % A_RUN == 0, true, "chosen by its circuit, and four times as fast with the best probe: " + found);
                same(stage.stored(DRIVE, iron), 2L * A_RUN, "and nothing else");
                return passed;
            default:
                throw new IllegalStateException();
        }
        return 0;
    }

    /** A pattern as far as an assembly reads it: two runs, without the stone that comes along. */
    private final class Asked implements NetworkPattern {
        @Override
        public Object source() {
            return this;
        }

        @Override
        public Kind kind() {
            return Kind.PROCESSING;
        }

        @Override
        public List<Input> inputs() {
            return Collections.emptyList();
        }

        @Override
        public List<Stack> outputs() {
            return Collections.singletonList(new Stack(iron, 2 * A_RUN));
        }
    }
}
