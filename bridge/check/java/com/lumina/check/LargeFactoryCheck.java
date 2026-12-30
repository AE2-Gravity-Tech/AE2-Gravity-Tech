package com.lumina.check;

import com.lumina.ae2_gvt.assembly.Assemblies;
import com.lumina.ae2_gvt.assembly.Assembly;
import com.lumina.ae2_gvt.assembly.PatternAssembly;
import com.lumina.ae2_gvt.assembly.StockAssembly;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.factory.LargeFactory;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

import java.util.Collections;

/** The large gravity factory with its assemblies, in a running world: orders of AE2's own CPU, cancelled ones, the parallel, work without orders. */
final class LargeFactoryCheck {
    /** The front of a drive, which joins nothing, looks north. The controller looks south; the pattern assembly is in the middle of its back. */
    static final Pos FACTORY = Pos.of(40, 101, 52);
    private static final Pos BACK = Pos.of(40, 101, 50), TOP = Pos.of(40, 104, 51), DRIVE = Pos.of(40, 101, 49), ENERGY = Pos.of(41, 101, 49),
            TERMINAL = Pos.of(42, 101, 49), CPU = Pos.of(39, 101, 49);
    private static final String ID = "ae2_gvt:";

    private final World world;
    private final OrderCheck.Stage stage;
    private final Structures blocks = Multiblocks.game();
    private final Key dust = Hub.items.named(ID + "gravity_alloy_dust"), ingot = Hub.items.named(ID + "gravity_alloy_ingot"), powder = Hub.items.named(ID + "antigravity_dust"),
            crystal = Hub.items.named(ID + "antigravity_crystal");
    private int step, passed;
    private long since;

    LargeFactoryCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
        since = world.getGameTime();
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted + state());
        passed++;
    }

    private String state() {
        StringBuilder out = new StringBuilder("; " + Multiblocks.problems(world, FACTORY, 5));
        for (Pos pos : new Pos[]{FACTORY, BACK, TOP})
            if (world.machine(pos) != null) {
                Data data = new Data();
                world.machine(pos).save(data);
                out.append("; ").append(data);
            }
        return out.toString();
    }

    private Assembly assembly(Pos pos) {
        return (Assembly) world.machine(pos);
    }

    private LargeFactory factory() {
        return (LargeFactory) world.machine(FACTORY);
    }

    private void place(Pos pos, String id) {
        same(blocks.place(world, pos, new Block(blocks.named(id), null, Half.WHOLE)), true, "places " + id);
    }

    private void put(Pos pos, String what) {
        same(world.actions().place(pos, stage.item(what)), 1L, "places " + what);
    }

    private long left() {
        return assembly(BACK).orders().stream().mapToLong(o -> o.left()).sum();
    }

    private void next() {
        step++;
        since = world.getGameTime();
    }

    private Key pattern() {
        return stage.forMachine(ID + "gravity_alloy_dust", 64, ID + "gravity_alloy_ingot", 64);
    }

    /** So many runs at once, as the engine sends them. */
    private boolean push(long runs) {
        return ((PatternAssembly) assembly(BACK)).push(Hub.items.pattern(pattern(), world), Collections.singletonMap(dust, 64L), runs);
    }

    private Data shown(Pos pos) {
        Data out = new Data();
        (pos.equals(TOP) ? StockAssembly.SCREEN : PatternAssembly.SCREEN).panel().apply(world.machine(pos)).show(out);
        return out;
    }

    static int after(World world, OrderCheck.Stage stage) {
        LargeFactoryCheck check = new LargeFactoryCheck(world, stage);
        check.same(world.machine(FACTORY) instanceof LargeFactory && check.factory().isFormed(), true, "the large factory is there after the restart");
        check.same(check.left(), 5L, "with the order it had no gravitons for");
        check.same(check.factory().settings().getInt("steps"), 3, "and its parallel");
        return check.passed;
    }

    /** Once a tick; how many answers when it is done, 0 until then. */
    int tick() {
        long waited = world.getGameTime() - since;
        if (waited > 600)
            throw new AssertionError("step " + step + " of the large factory does not end" + state());
        switch (step) {
            case 0:
                stage.load(FACTORY, 16);
                stage.command("gvt factory build", FACTORY);
                same(world.machine(FACTORY) instanceof LargeFactory, true, "the command builds one");
                put(ENERGY, "energy");
                put(DRIVE, "drive");
                stage.cell(DRIVE);
                put(TERMINAL, "terminal");
                put(CPU, "cpu");
                ((PatternAssembly) assembly(BACK)).shelf().insert(pattern(), 1, false);
                ((PatternAssembly) assembly(BACK)).shelf().insert(stage.forMachine("iron_ore", 1, "iron_ingot", 1), 1, false);
                next();
                break;
            case 1:
                if (waited < 60 || !stage.isOnline(TERMINAL))
                    break;
                same(factory().isFormed(), true, "it is complete");
                same(assembly(BACK).isAttached(), true, "the assembly is in it");
                same(assembly(BACK).network() != null, true, "and on the network");
                same(((PatternAssembly) assembly(BACK)).patterns(), Collections.singletonList(pattern()), "the pattern it has a recipe for is offered");
                same(shown(BACK).getLong("unknown"), 2L, "the other is marked");
                same(stage.store(DRIVE, dust, 640), 640L, "alloy dust");
                stage.orderAtTerminal(TERMINAL, ingot, 256);
                next();
                break;
            case 2:
                String plan = stage.planAtTerminal();
                if (plan == null)
                    break;
                same(plan, "complete", "AE2 plans with it");
                stage.startAtTerminal();
                next();
                break;
            case 3:
                if (waited < 80 && left() < 4 || waited < 40)
                    break;
                same(left(), 4L, "all four runs are kept, for want of gravitons");
                same(stage.stored(DRIVE, dust), 384L, "with their materials");
                same(shown(BACK).getList("materials").getData(0).getLong("amount"), 256L, "which its screen lists");
                stage.statusScreen(TERMINAL);
                stage.cancelInStatusScreen();
                next();
                break;
            case 4:
                if (waited < 25)
                    break;
                same(stage.stored(DRIVE, dust), 640L, "the job is cancelled and they come back");
                same(assembly(BACK).orders().size(), 0, "nothing is kept");
                stage.holdsMatter(DRIVE);
                next();
                break;
            case 5:
                if (waited < 5)
                    break;
                same(stage.store(DRIVE, Gravitons.graviton(), 1000) + stage.store(DRIVE, Gravitons.antigraviton(), 1000), 2000L, "gravitons");
                same(push(10), true, "ten runs");
                next();
                break;
            case 6:
                if (waited < 20)
                    break;
                same(stage.stored(DRIVE, ingot), 640L, "a run a tick, into the network");
                same(stage.stored(DRIVE, Gravitons.graviton()), 920L, "eight gravitons each");
                same(stage.stored(DRIVE, Gravitons.antigraviton()), 1000L, "and no more");
                LargeFactory.SCREEN.panel().apply(factory()).act(null, "steps", 3);
                same(push(16), true, "sixteen runs");
                next();
                break;
            case 7:
                if (waited < 20)
                    break;
                same(stage.stored(DRIVE, ingot), 1664L, "all done");
                same(stage.stored(DRIVE, Gravitons.graviton()), 920L - 128 - 192, "eight at once cost 96 a tick, and took two");
                same(stage.stored(DRIVE, Gravitons.antigraviton()), 1000L - 192, "of the other kind, too");
                place(TOP, Assemblies.STOCK);
                next();
                break;
            case 8:
                if (waited < 40)
                    break;
                same(factory().isFormed(), true, "a stock assembly in place of a casing");
                same(assembly(TOP).network() != null, true, "is on the network through the other assembly");
                DataList marks = new DataList();
                marks.add(new Data().putInt("slot", 0).put("key", Hub.items.write(powder)));
                assembly(TOP).settings(new Data().put("marks", marks), null);
                same(stage.store(DRIVE, powder, 100), 100L, "antigravity dust");
                int circuit = 0;
                for (Data choice : shown(TOP).getList("choices"))
                    if (crystal.equals(Hub.items.read(choice.getData("key"))))
                        circuit = (int) choice.getLong("amount");
                same(circuit > 0, true, "it says which circuit makes crystals of that: " + shown(TOP).getList("choices").size());
                assembly(TOP).settings(new Data().put("marks", marks).putInt("circuit", circuit), null);
                next();
                break;
            case 9:
                if (waited < 60)
                    break;
                same(stage.stored(DRIVE, crystal), 100L, "made without an order");
                same(stage.stored(DRIVE, powder), 0L, "of what is marked");
                assembly(TOP).network().storage().extract(Gravitons.graviton(), Long.MAX_VALUE, false);
                same(push(5), true, "five runs without gravitons");
                next();
                break;
            case 10:
                if (waited < 20)
                    break;
                same(left(), 5L, "they wait");
                same(stage.stored(DRIVE, dust), 640L, "that much was there");
                stage.breakBlock(BACK);
                next();
                break;
            case 11:
                if (waited < 20)
                    break;
                same(stage.stored(DRIVE, dust), 960L, "an assembly that is broken gives all back to the network");
                same(factory().isFormed(), false, "the factory is not whole");
                place(BACK, Assemblies.PATTERN);
                next();
                break;
            case 12:
                if (waited < 60)
                    break;
                same(factory().isFormed(), true, "whole again");
                same(push(5), true, "an order that is there after the restart");
                return passed;
            default:
                throw new IllegalStateException();
        }
        return 0;
    }
}
