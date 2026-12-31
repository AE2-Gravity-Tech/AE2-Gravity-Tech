package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assemblies;
import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.assembly.PatternAssembly;
import com.lumina.ae2_gvt.fusion.FusionController;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Pos;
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

/** The fusion generator in a running world: its shape, heating up, an order, energy by its ports, work without orders. */
final class FusionCheck {
    static final Pos FOOT = Pos.of(200, 101, 200), CONTROLLER = Pos.of(200, 104, 200);
    static final Pos PORT = Pos.of(200, 103, 201), PATTERN = Pos.of(201, 103, 200), STOCK = Pos.of(200, 103, 199), CABLES = Pos.of(199, 103, 200);
    private static final Pos ENERGY = Pos.of(200, 103, 202), DRIVE = Pos.of(201, 103, 202);        // its front, to the north, joins nothing
    private static final String ID = "ae2_gvt:";
    private static final int UNFORMED = 0, UNCONNECTED = 1, IDLE = 2, HEATING = 4, TOO_COLD = 5, RUNNING = 6, KELVIN = 200_000;

    private final World world;
    private final OrderCheck.Stage stage;
    private final Structures blocks = Multiblocks.game();
    private final Key gravity = Hub.items.named(ID + "gravity_dust"), anti = Hub.items.named(ID + "antigravity_dust"), paradox = Hub.items.named(ID + "paradox_dust");
    private int step, passed;
    private long since;

    FusionCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
        since = world.getGameTime();
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted + "; " + Multiblocks.problems(world, CONTROLLER, 5) + "; " + shown());
        passed++;
    }

    private Data shown() {
        Data out = new Data();
        if (world.machine(CONTROLLER) != null)
            FusionController.SCREEN.panel().apply(world.machine(CONTROLLER)).show(out);
        return out;
    }

    private int state() {
        return shown().getInt("state");
    }

    private void place(Pos pos, String id) {
        same(blocks.place(world, pos, new Block(blocks.named(id), null, Half.WHOLE)), true, "places " + id);
    }

    private Assembly assembly(Pos pos) {
        return (Assembly) world.machine(pos);
    }

    private void next() {
        step++;
        since = world.getGameTime();
    }

    private void target(int kelvin) {
        Data set = world.machine(CONTROLLER).settings();
        world.machine(CONTROLLER).settings(set.putLong("cap", (kelvin - 1500) * 2000L), null);
    }

    /** What makes paradox dust, as the engine sends it. */
    private boolean push(long runs) {
        Map<Key, Long> sent = new LinkedHashMap<>();
        sent.put(gravity, 256L);
        sent.put(anti, 256L);
        sent.put(paradox, 64L);
        return ((PatternAssembly) assembly(PATTERN)).push(new Asked(), sent, runs);
    }

    static int after(World world) {
        FusionController controller = (FusionController) world.machine(CONTROLLER);
        Data shown = new Data();
        FusionController.SCREEN.panel().apply(controller).show(shown);
        if (shown.getLong("goal") != KELVIN || shown.getLong("now") < KELVIN / 2 || shown.getInt("state") == UNFORMED)
            throw new AssertionError("the fusion generator after a restart: " + shown);
        return 3;
    }

    /** Once a tick; how many answers when it is done, 0 until then. */
    int tick() {
        long waited = world.getGameTime() - since;
        if (waited > 600)
            throw new AssertionError("step " + step + " of the fusion generator does not end; " + Multiblocks.problems(world, CONTROLLER, 5) + "; " + shown());
        switch (step) {
            case 0:
                stage.load(FOOT, 40);
                next();
                break;
            case 1:
                if (waited < 20)
                    break;
                stage.command("gvt fusion build", FOOT);
                same(world.machine(CONTROLLER) instanceof FusionController, true, "the command builds one");
                next();
                break;
            case 2:
                if (waited < 60)
                    break;
                same(state(), UNCONNECTED, "it is complete, and has no assembly");
                same(world.actions().place(ENERGY, stage.item("energy")), 1L, "energy beside its port");
                same(world.actions().place(DRIVE, stage.item("drive")), 1L, "and a drive");
                stage.cell(DRIVE);
                place(PATTERN, Assemblies.PATTERN);
                place(CABLES, ID + "energy_port");
                next();
                break;
            case 3:
                if (waited < 100)
                    break;
                same(state(), IDLE, "both take the place of a casing");
                same(assembly(PATTERN).network() != null, true, "the assembly is on the network");
                same(push(3), true, "an order for three");
                next();
                break;
            case 4:
                if (waited < 10)
                    break;
                same(state(), TOO_COLD, "it is set to nothing");
                same(shown().getInt("need"), 100_000, "and needs that");
                target(KELVIN);
                next();
                break;
            case 5:
                if (waited < 10)
                    break;
                same(state(), HEATING, "now it heats up");
                same(shown().getLong("in"), (KELVIN - 1500) * 2000L, "on that much");
                same(stage.charge(CABLES, 1_000_000), 1_000_000L, "cables bring energy, too");
                next();
                break;
            case 6:
                if (state() != RUNNING)
                    break;
                same(waited > 30 && waited < 90, true, "hot enough after " + waited);
                next();
                break;
            case 7:
                if (waited < 20)
                    break;
                same(stage.stored(DRIVE, paradox), 0L, "it takes its time");
                // the most there is: four times what the recipe, times two, gives at just its 100,000 K
                same(shown().getLong("out"), (100_000 - 1500) * 2000L * 2 * 4, "three reactions at once give the most");
                same(stage.draw(CABLES, 1_000_000), 1_000_000L, "which cables draw");
                next();
                break;
            case 8:
                if (waited < 40)
                    break;
                same(stage.stored(DRIVE, paradox), 3072L, "three at once");
                same(state(), IDLE, "and all is done");
                same(shown().getLong("out"), 0L, "nothing comes back now");
                place(STOCK, Assemblies.STOCK);
                stage.store(DRIVE, gravity, 600);
                stage.store(DRIVE, anti, 600);
                next();
                break;
            case 9:
                if (waited < 60)
                    break;
                DataList marks = new DataList();
                Key[] marked = {gravity, anti, paradox};
                for (int i = 0; i < marked.length; i++)
                    marks.add(new Data().putInt("slot", i).put("key", Hub.items.write(marked[i])));
                assembly(STOCK).settings(new Data().put("marks", marks), null);
                next();
                break;
            case 10:
                if (waited < 80)
                    break;
                same(stage.stored(DRIVE, gravity), 88L, "two batches of what is marked");
                same(stage.stored(DRIVE, paradox), 3072L - 128 + 2048, "became dust without an order");
                blocks.place(world, PORT, new Block(ID + "antigravity_machine_casing", null, Half.WHOLE));
                next();
                break;
            case 11:
                if (waited < 60)
                    break;
                same(state() == UNFORMED, false, "without a port the assemblies do its work");
                place(PORT, ID + "hub_port");
                blocks.place(world, Pos.of(200, 101, 200), Block.AIR);
                next();
                break;
            case 12:
                if (waited < 40)
                    break;
                same(state(), UNFORMED, "a block is missing");
                same(shown().getLong("in"), 0L, "and nothing is burnt");
                place(Pos.of(200, 101, 200), ID + "gravity_machine_casing");
                next();
                break;
            case 13:
                if (waited < 40 || shown().getLong("now") < KELVIN * 0.9)
                    break;
                same(state(), IDLE, "whole again, and hot");
                return passed;
            default:
                throw new IllegalStateException();
        }
        return 0;
    }

    /** A pattern as far as an assembly reads it. */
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
            return Collections.singletonList(new Stack(paradox, 1024));
        }
    }
}
