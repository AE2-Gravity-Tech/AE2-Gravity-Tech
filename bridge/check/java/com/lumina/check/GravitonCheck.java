package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assemblies;
import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.assembly.PatternAssembly;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.graviton.Collector;
import com.lumina.ae2_gvt.graviton.Collider;
import com.lumina.ae2_gvt.hole.Hole;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Life;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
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

/** Gravitons in a running world: those a hole lets go, caught by collectors, and those the collider makes. */
final class GravitonCheck {
    static final Pos COLLECTOR = Pos.of(82, 101, 40), HOLE = Pos.of(82, 101, 52), LONELY = Pos.of(86, 101, 42);
    static final Pos RING = Pos.of(110, 101, 60), CONTROLLER = Pos.of(110, 102, 67), PATTERN = Pos.of(111, 103, 66), STOCK = Pos.of(109, 103, 66), RING_DRIVE = Pos.of(112, 104, 66);
    /** The front of a drive, to the north, joins nothing. */
    private static final Pos ENERGY = Pos.of(80, 101, 40), DRIVE = Pos.of(81, 101, 40), RING_ENERGY = Pos.of(111, 104, 66);
    private static final String ID = "ae2_gvt:";
    private static final int HIGH = 5, FOOD = 10, UNFORMED = 0, UNCONNECTED = 1, IDLE = 2, RUNNING = 5;
    private static final long A_RUN = 262_144;

    private final World world;
    private final OrderCheck.Stage stage;
    private final Structures blocks = Multiblocks.game();
    private final Key tower = Hub.items.named(ID + "graviton_collector"), gravity = Hub.items.named(ID + "gravity_dust"), paradox = Hub.items.named(ID + "paradox_dust"), singularity;
    private int step, passed;
    private long since;

    GravitonCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
        singularity = stage.item("singularity");
        since = world.getGameTime();
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted + "; " + Multiblocks.problems(world, CONTROLLER, 5) + "; " + shown(world));
        passed++;
    }

    private static Data shown(World world) {
        Data out = new Data();
        if (world.machine(CONTROLLER) != null)
            Collider.SCREEN.panel().apply(world.machine(CONTROLLER)).show(out);
        return out;
    }

    private int state() {
        return shown(world).getInt("state");
    }

    private void put(Pos pos, String what) {
        same(world.actions().place(pos, stage.item(what)), 1L, "places " + what);
    }

    private int parts(Pos foot) {
        int n = 0;
        for (int i = 0; i < HIGH; i++)
            n += blocks.at(world, foot.offset(0, i, 0)).id().equals(ID + "graviton_collector") ? 1 : 0;
        return n;
    }

    private long gravitons() {
        return stage.stored(DRIVE, Gravitons.graviton());
    }

    private Assembly assembly(Pos pos) {
        return (Assembly) world.machine(pos);
    }

    private void next() {
        step++;
        since = world.getGameTime();
    }

    private boolean push(long runs) {
        Map<Key, Long> sent = new LinkedHashMap<>();
        sent.put(gravity, 64L);
        sent.put(singularity, 1L);
        return ((PatternAssembly) assembly(PATTERN)).push(new Asked(), sent, runs);
    }

    static int after(World world) {
        int state = shown(world).getInt("state");
        if (state == UNFORMED || state == UNCONNECTED || ((Assembly) world.machine(PATTERN)).orders().isEmpty() || !(world.machine(COLLECTOR) instanceof Collector))
            throw new AssertionError("collector and collider after a restart: " + shown(world) + ((Assembly) world.machine(PATTERN)).orders().size());
        return 4;
    }

    /** Once a tick; how many answers when it is done, 0 until then. */
    int tick() {
        long waited = world.getGameTime() - since;
        if (waited > 600)
            throw new AssertionError("step " + step + " of the gravitons does not end; " + Multiblocks.problems(world, CONTROLLER, 5) + "; " + shown(world));
        switch (step) {
            case 0:
                stage.load(COLLECTOR, 32);
                put(ENERGY, "energy");
                put(DRIVE, "drive");
                stage.cell(DRIVE);
                same(world.actions().place(COLLECTOR, tower), 1L, "a collector");
                same(parts(COLLECTOR), HIGH, "is five blocks high");
                same(world.machine(COLLECTOR) instanceof Collector, true, "with its machine at the foot");
                same(world.machine(COLLECTOR.offset(0, 1, 0)) == null, true, "and there only");
                blocks.place(world, LONELY.offset(0, 3, 0), new Block("minecraft:stone", null, Half.WHOLE));
                world.actions().place(LONELY, tower);
                same(parts(LONELY), 0, "not where something is in its way");
                blocks.erase(world, LONELY.offset(0, 3, 0));
                same(world.actions().place(LONELY, tower), 1L, "one without a network");
                blocks.place(world, HOLE, new Block(ID + "black_hole", null, Half.WHOLE));
                next();
                break;
            case 1:
                if (waited < 60 || !stage.isOnline(DRIVE))
                    break;
                stage.holdsMatter(DRIVE);
                world.life().drop(HOLE.x() + 0.5, HOLE.y() + 0.5, HOLE.z() + 0.5, stage.item("cobblestone"), FOOD, 0);
                next();
                break;
            case 2:
                if (waited < 5)
                    break;
                same(gravitons(), 0L, "nothing yet");
                for (int i = 0; i < 2000 && ((Hole) world.machine(HOLE)).nutrients() > 0; i++)
                    stage.randomTick(HOLE);
                same(((Hole) world.machine(HOLE)).nutrients(), 0L, "all its food went into crystals");
                same(gravitons(), (long) FOOD * Hole.FOR_A_STEP, "each step of them let gravitons go, which the collector caught");
                for (Face side : Face.values())
                    blocks.erase(world, HOLE.relative(side, 1));
                stage.explode(HOLE.offset(0, 0, 1), 4);
                next();
                break;
            case 3:
                if (waited < 5)
                    break;
                same(world.machine(HOLE) == null, true, "the hole is blown up");
                same(gravitons(), (long) FOOD * Hole.FOR_A_STEP + Hole.WHEN_BLOWN, "and lets the rest go");
                stage.breakBlock(LONELY.offset(0, 3, 0));
                next();
                break;
            case 4:
                if (waited < 5)
                    break;
                same(parts(LONELY), 0, "broken at one, all are gone");
                int fell = 0;
                for (Life.Lying item : world.life().lying(LONELY.x() + 0.5, LONELY.y() + 1.5, LONELY.z() + 0.5, 4))
                    if (item.key().equals(tower)) {
                        fell += item.count();
                        item.take(item.count());
                    }
                same(fell, 1, "one falls out");
                stage.load(RING, 16);
                stage.command("gvt collider build", RING);
                same(world.machine(CONTROLLER) instanceof Collider, true, "the command builds a collider");
                next();
                break;
            case 5:
                if (waited < 40)
                    break;
                same(state(), UNCONNECTED, "it is complete, and on no network");
                same(assembly(PATTERN).isAttached() && assembly(STOCK).isAttached(), true, "with both assemblies in it");
                put(RING_ENERGY, "energy");
                put(RING_DRIVE, "drive");
                stage.cell(RING_DRIVE);
                next();
                break;
            case 6:
                if (waited < 80 || !stage.isOnline(RING_DRIVE))
                    break;
                stage.holdsMatter(RING_DRIVE);
                same(state(), IDLE, "it waits for work");
                same(stage.charge(CONTROLLER, 1_000_000), 1_000_000L, "cables bring energy");
                same(push(1), true, "an order");
                next();
                break;
            case 7:
                if (waited < 10)
                    break;
                same(state(), RUNNING, "at work");
                same(shown(world).getLong("power"), 250_000_000L, "on five billion FE in a second");
                same(stage.stored(RING_DRIVE, Gravitons.graviton()), 0L, "which it takes");
                next();
                break;
            case 8:
                if (waited < 25)
                    break;
                same(stage.stored(RING_DRIVE, Gravitons.graviton()), A_RUN, "gravitons");
                same(state(), IDLE, "and it is done");
                assembly(PATTERN).network().storage().extract(Gravitons.graviton(), A_RUN, false);
                stage.store(RING_DRIVE, paradox, 100);
                stage.store(RING_DRIVE, singularity, 3);
                DataList marks = new DataList();
                Key[] marked = {paradox, singularity};
                for (int i = 0; i < marked.length; i++)
                    marks.add(new Data().putInt("slot", i).put("key", Hub.items.write(marked[i])));
                assembly(STOCK).settings(new Data().put("marks", marks), null);
                next();
                break;
            case 9:
                if (waited < 50)
                    break;
                same(stage.stored(RING_DRIVE, paradox), 36L, "without an order, of what is marked");
                same(stage.stored(RING_DRIVE, Gravitons.antigraviton()) > 0 && stage.stored(RING_DRIVE, Gravitons.graviton()) > 0, true, "both kinds");
                same(push(500), true, "an order that is there after the restart");
                return passed;
            default:
                throw new IllegalStateException();
        }
        return 0;
    }

    /** A pattern as far as an assembly reads it. */
    private static final class Asked implements NetworkPattern {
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
            return Collections.singletonList(new Stack(Gravitons.graviton(), A_RUN));
        }
    }
}
