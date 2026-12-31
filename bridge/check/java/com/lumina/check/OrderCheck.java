package com.lumina.check;

import java.math.BigInteger;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Future;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.Refusal;
import com.lumina.bridge.port.World;
import com.lumina.twinstar.algorithm.execution.Job;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.network.NetworkEngine;
import com.lumina.twinstar.network.Planned;
import com.lumina.twinstar.network.Started;

/**
 * The same for every version, on a real ME network: energy, a drive, something with patterns beside a molecular assembler and a chest,
 * and the engine. Orders run over many ticks, so it is asked once a tick. In Java 8, as it runs with the old versions too.
 */
public final class OrderCheck {
    /** What each version has to build with its own names. */
    public interface Stage {
        /** "oak_log", or one of AE2's things: "energy", "drive", "provider", "assembler" */
        Key item(String name);

        /** An encoded pattern of the crafting recipe that makes {@code count} of {@code made} of these. */
        Key recipe(String made, int count, String... grid);

        /** An encoded pattern for a machine. */
        Key forMachine(String in, int howMany, String out, int made);

        /** Puts a storage cell into the drive at {@code pos}. */
        void cell(Pos pos);

        /** The same with one of ours, in that place of the drive; null takes out what is there. */
        void cell(Pos pos, int slot, Key cell);

        boolean inDrive(Pos pos, int slot);

        /** A player nobody sees, there, with that on from the head down; the same one each time. */
        com.lumina.bridge.content.Wearer wearer(Pos at, Key... worn);

        /** A tick of theirs. */
        void wearerTick();

        /** @param how "fall", "fire", "magic"; how much of it they would feel, before what the game itself takes off */
        float strike(String how, float amount);

        void patterns(Pos provider, List<Key> patterns);

        HostNode host(Pos pos, NetworkHost host);

        /** Of the network that what stands at {@code pos} is in. */
        long stored(Pos pos, Key key);

        long store(Pos pos, Key key, long amount);

        /** What stands at {@code pos} has power and its channel. */
        boolean isOnline(Pos pos);

        // AE2's own screens, on the ME chest at pos, for a player nobody sees

        /** Orders as in the terminal: AE2's confirm screen starts to plan. */
        void orderAtTerminal(Pos pos, Key what, int amount);

        /** Null while it is planned; then "complete" or "missing". Asked once a tick, as the open screen is. */
        String planAtTerminal();

        /** The screen's start button. */
        void startAtTerminal();

        /** What AE2's crafting status screen shows when it is opened and has looked twice: the item of the job it selects, "" for none. */
        String statusScreen(Pos pos);

        /** The cancel button of that screen. */
        void cancelInStatusScreen();

        /** A machine asks AE2 for it: whether AE2 plans that itself. */
        boolean isPlannedByAe2ForMachines(Pos pos, Key what);

        /** Keeps the chunks loaded round it, so far in blocks. */
        void load(Pos pos, int blocks);

        /** Types it, standing there. */
        void command(String words, Pos at);

        /** A cable at {@code pos}, put onto the block below it. */
        void cable(Pos below, Pos pos);

        // materials

        /** A recipe of ours is in the game, by its name in the newest version's data. */
        boolean hasRecipe(String name);

        /** What a crafting table makes of it, three in a row; null for nothing. */
        com.lumina.bridge.network.NetworkPattern.Stack crafted(Key... grid);

        /** What the block gives when it is mined with a good pickaxe; it stays. */
        java.util.Map<Key, Long> drops(Pos pos, boolean silk);

        void randomTick(Pos pos);

        /** As TNT does, whose power is 4. */
        void explode(Pos pos, float power);

        /** Another world, loaded there for good. */
        World other(String name, Pos pos);

        /** One of the mod's natural things in the middle of its chunk, as the game would make it. */
        void natural(String id, Pos pos);

        /** What is neither item nor fluid is stored in the network there, too, for this test. */
        void holdsMatter(Pos pos);

        /** From a cable of energy; how much went in. */
        long charge(Pos pos, int energy);

        /** By one; how much came out. */
        long draw(Pos pos, int energy);

        /** As AE2's pattern provider beside it does with an encoded pattern: whether the machine took it. */
        boolean hand(Pos pos, Key pattern);

        /** A player copies the settings of a machine to another with AE2's memory card. */
        void copy(Pos from, Pos to);

        /** The player who does that has these in their slots; how many were there before. */
        int pocket(Key key, int count);

        /** A sneaking player clicks it with AE2's wrench. */
        void wrench(Pos pos);

        // our pattern terminal

        /** Puts a part of ours on one side of a cable. */
        void part(Pos cable, Face side, String id);

        Key water();

        /**
         * Lays a pattern out in it, with a blank one in its slot, and has it written.
         *
         * @param machine clicked onto the machine's place; null to clear that
         * @param in      place by place
         * @return what is in the slot for the written one then, which is emptied; null for nothing
         */
        Key write(Pos cable, Key machine, com.lumina.bridge.network.NetworkPattern.Stack[] in, com.lumina.bridge.network.NetworkPattern.Stack out);

        /** Whether {@link #write} presses the button that turns the products into marks, too. */
        void marks(boolean on);

        /** Puts a written pattern into its slot and takes it out again. */
        void look(Pos cable, Key pattern);

        /** What the terminal remembers. */
        com.lumina.bridge.data.Data terminalData(Pos cable);

        /** Breaks the block as a player does, with what falls out of it. */
        void breakBlock(Pos pos);

        /** The block with its state, when something went wrong. */
        String block(Pos pos);
    }

    private static final Pos ENERGY = Pos.of(4, 108, 4), DRIVE = Pos.of(5, 108, 4), PROVIDER = Pos.of(6, 108, 4), ASSEMBLER = Pos.of(7, 108, 4),
            // a second one for the machine: the older interfaces put any pattern's materials into whatever chest is beside them
            FOR_MACHINE = Pos.of(5, 109, 4), CHEST = Pos.of(5, 110, 4), TERMINAL = Pos.of(3, 108, 4), HUB = Pos.of(4, 112, 4);

    private final World world;
    private final Stage stage;
    private final Key log, planks, stick, ore, ingot;
    private final StringBuilder said = new StringBuilder("order check passed:");
    private int step, waited, up;
    private Hub hub;
    private HostNode node;
    private Future<Planned> planning;
    private NetworkJob competing;

    public OrderCheck(World world, Stage stage) {
        this.world = world;
        this.stage = stage;
        log = stage.item("oak_log");
        planks = stage.item("oak_planks");
        stick = stage.item("stick");
        ore = stage.item("iron_ore");
        ingot = stage.item("iron_ingot");
    }

    /** A hub's block, as far as the engine asks. It holds the pattern for sticks itself. */
    private final class Hub implements NetworkHost {
        private Data parked;
        private int changes;

        @Override
        public BigInteger parallelism() {
            return null;
        }

        @Override
        public BigInteger capacity() {
            return BigInteger.valueOf(1_000_000);
        }

        @Override
        public boolean isActive() {
            return true;
        }

        @Override
        public List<Key> patterns() {
            return Collections.singletonList(stage.recipe("stick", 4, "oak_planks", null, null, "oak_planks"));
        }

        @Override
        public void park(Data jobs) {
            parked = jobs;
        }

        @Override
        public Data takeParked() {
            Data jobs = parked;
            parked = null;
            return jobs;
        }

        @Override
        public void changed() {
            changes++;
        }
    }

    private static void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
    }

    private NetworkEngine engine() {
        return (NetworkEngine) node.service();
    }

    /** For 5 ticks on end, so that what looks at it once a tick has seen it. */
    private boolean isUp() {
        boolean all = engine().hasHub();
        for (Pos pos : new Pos[]{DRIVE, PROVIDER, FOR_MACHINE, ASSEMBLER, TERMINAL})
            all &= stage.isOnline(pos);
        up = all ? up + 1 : 0;
        return up > 5;
    }

    private void next() {
        up = 0;
        step++;
        waited = 0;
    }

    private void join(Data parked) {
        hub = new Hub();
        hub.parked = parked;
        node = stage.host(HUB, hub);
        same(node.connect(ENERGY, Face.UP), true, "the hub joins the network");
    }

    /** The plan being made, once it is there; null until then. */
    private Planned planned() throws Exception {
        return planning.isDone() ? planning.get() : null;
    }

    private Job start(Planned plan) {
        Started started = engine().start(plan, null);
        if (started.job() == null)
            throw new AssertionError("not started: " + started.refusal() + ", missing " + plan.plan().missing);
        return started.job();
    }

    /** Null while it goes on; what it found when it is done. Throws when something is wrong. */
    public String tick() throws Exception {
        if (++waited > 600)
            throw new AssertionError("step " + step + " does not end; jobs " + (node == null || node.service() == null ? "?" : describe()));
        switch (step) {
            case 0:
                same(world.actions().place(ENERGY, stage.item("energy")), 1L, "places the energy cell");
                same(world.actions().place(DRIVE, stage.item("drive")), 1L, "places the drive");
                same(world.actions().place(PROVIDER, stage.item("provider")), 1L, "places what has the patterns");
                same(world.actions().place(FOR_MACHINE, stage.item("provider")), 1L, "and another");
                same(world.actions().place(ASSEMBLER, stage.item("assembler")), 1L, "places the molecular assembler");
                same(world.actions().place(CHEST, stage.item("chest")), 1L, "places the chest");
                same(world.actions().place(TERMINAL, stage.item("terminal")), 1L, "places the ME chest");
                next();
                break;
            case 1:         // the network starts
                if (waited < 40)
                    break;
                stage.cell(DRIVE);
                stage.patterns(PROVIDER, Collections.singletonList(stage.recipe("oak_planks", 4, "oak_log")));
                stage.patterns(FOR_MACHINE, Collections.singletonList(stage.forMachine("iron_ore", 2, "iron_ingot", 3)));
                join(null);
                next();
                break;
            case 2:         // joining starts the network anew, which takes as long as it takes
                if (!isUp())
                    break;
                said.append(" network up after ").append(waited).append(" ticks;");
                same(stage.store(DRIVE, log, 16), 16L, "16 logs into the network");
                same(stage.store(DRIVE, ore, 10), 10L, "10 ore into the network");
                planning = engine().plan(stick, Amount.of(32), false);
                next();
                break;
            case 3: {       // logs to planks in the assembler, planks to sticks in the hub
                Planned plan = planned();
                if (plan == null)
                    break;
                same(plan.isComplete(), true, "32 sticks can be made; missing " + plan.plan().missing);
                start(plan);
                same(stage.stored(DRIVE, log), 12L, "the job has its 4 logs");
                next();
                break;
            }
            case 4:
                if (!engine().jobs().isEmpty())
                    break;
                same(stage.stored(DRIVE, stick), 32L, "sticks");
                same(stage.stored(DRIVE, planks), 0L, "planks left");
                same(stage.stored(DRIVE, log), 12L, "logs left");
                said.append(" 32 sticks in ").append(waited).append(" ticks;");
                planning = engine().plan(stick, Amount.of(100_000), false);
                next();
                break;
            case 5: {
                Planned plan = planned();
                if (plan == null)
                    break;
                same(plan.isComplete(), false, "100000 sticks lack logs");
                same(engine().start(plan, null).refusal(), Refusal.INCOMPLETE, "and are refused");
                planning = engine().plan(ingot, Amount.of(9), false);
                next();
                break;
            }
            case 6: {       // a machine: the chest gets the ore
                Planned plan = planned();
                if (plan == null)
                    break;
                start(plan);
                next();
                break;
            }
            case 7:
                if (world.storage().count(CHEST, ore::equals) < 6)
                    break;
                same(world.storage().count(CHEST, ore::equals), 6L, "3 runs of 2 ore");
                same(stage.stored(DRIVE, ore), 4L, "ore left");
                same(hub.changes > 0, true, "the hub's block is saved while jobs run");
                // the chunk unloads and loads again
                node.destroy();
                same(hub.parked != null, true, "the hub takes its job along");
                join(hub.parked);
                next();
                break;
            case 8:
                if (!isUp() || engine().jobs().isEmpty())
                    break;
                same(engine().jobs().size(), 1, "the job is back");
                same(stage.stored(DRIVE, ingot), 0L, "no ingot yet");
                // the machine is done: what it made comes into the network, and to the job first
                same(stage.store(DRIVE, ingot, 4), 4L, "the network takes the ingots");
                same(stage.stored(DRIVE, ingot), 0L, "but the job has them");
                same(stage.store(DRIVE, ingot, 7), 7L, "and more than it waits for");
                next();
                break;
            case 9:
                if (!engine().jobs().isEmpty())
                    break;
                same(stage.stored(DRIVE, ingot), 11L, "9 ordered and 2 more");
                said.append(" 9 ingots by a machine, over a reload;");
                planning = engine().plan(ingot, Amount.of(3), false);
                next();
                break;
            case 10: {
                Planned plan = planned();
                if (plan == null)
                    break;
                engine().cancel(start(plan));
                same(engine().jobs().size(), 0, "a cancelled job is gone");
                same(stage.stored(DRIVE, ore), 4L, "and what it held is back");
                said.append(" refused and cancelled ones;");
                stage.orderAtTerminal(TERMINAL, stick, 8);
                next();
                break;
            }
            case 11:        // the same from AE2's own terminal
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "complete", "AE2's confirm screen has the engine's plan");
                same(engine().jobs().size(), 0, "nothing runs before the button");
                stage.startAtTerminal();
                same(engine().jobs().size(), 1, "the button starts the engine's job");
                next();
                break;
            case 12:
                if (!engine().jobs().isEmpty())
                    break;
                same(stage.stored(DRIVE, stick), 40L, "8 more sticks");
                stage.orderAtTerminal(TERMINAL, stick, 100_000);
                next();
                break;
            case 13:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "missing", "the confirm screen shows what is missing");
                stage.startAtTerminal();
                same(engine().jobs().size(), 0, "and its button does nothing");
                stage.orderAtTerminal(TERMINAL, ingot, 3);
                next();
                break;
            case 14:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.statusScreen(TERMINAL), "", "the status screen has no job yet");
                stage.startAtTerminal();
                same(engine().jobs().size(), 1, "a job for the machine");
                same(stage.statusScreen(TERMINAL), ingot.id(), "the status screen shows it");
                stage.cancelInStatusScreen();
                same(engine().jobs().size(), 0, "and its button cancels it");
                same(stage.stored(DRIVE, ore), 4L, "the ore is back");
                same(stage.isPlannedByAe2ForMachines(TERMINAL, planks), true, "what machines ask for stays with AE2");
                stage.orderAtTerminal(TERMINAL, ingot, 6);
                next();
                break;
            case 15:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "complete", "all four ore available at preview");
                // The earlier three-ingot plan takes two ore just before the player confirms.
                start(planned());
                competing = engine().jobs().get(0);
                competing.setSuspended(true);
                stage.startAtTerminal();
                same(engine().jobs().size(), 2, "the stale order waits for a new plan");
                next();
                break;
            case 16:
                if (engine().jobs().size() > 1)
                    break;
                same(engine().jobs(), Collections.singletonList(competing), "only the competing order remains");
                same(stage.stored(DRIVE, ore), 2L, "the failed retry kept no ore");
                competing.cancel();
                same(stage.stored(DRIVE, ore), 4L, "all ore accounted for after a stale preview");
                node.destroy();
                return said.append(" ordered, watched, cancelled and replanned in AE2's own screens").toString();
            default:
                throw new IllegalStateException();
        }
        return null;
    }

    private String describe() {
        StringBuilder out = new StringBuilder();
        for (NetworkJob job : engine().jobs())
            out.append(job.target()).append(" lacks ").append(job.left()).append(" of ").append(job.total()).append("; ");
        for (Pos pos : new Pos[]{ENERGY, DRIVE, PROVIDER, FOR_MACHINE, ASSEMBLER})
            out.append(stage.block(pos)).append(stage.isOnline(pos) ? " online; " : " OFFLINE; ");
        return out + "hub " + engine().hasHub() + ", logs " + stage.stored(DRIVE, log) + ", planks " + stage.stored(DRIVE, planks) + ", sticks " + stage.stored(DRIVE, stick);
    }
}
