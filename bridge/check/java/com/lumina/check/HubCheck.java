package com.lumina.check;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import com.lumina.ae2_gvt.access.MachineAccess;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.hub.HubShape;
import com.lumina.ae2_gvt.hub.TwinStarHub;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;
import com.lumina.twinstar.graph.GraphNode;
import com.lumina.twinstar.graph.NodeKind;
import com.lumina.twinstar.network.NetworkEngine;
import com.lumina.twinstar.network.Restock;

/**
 * The same for every version: the whole hub, built by its command, on a real ME network by a cable at its port, and orders from AE2's own terminal. It
 * stops when a block is missing. The first run leaves a job that waits for a machine; the second is after the server ended and started again. In Java 8, as with the old versions.
 */
public final class HubCheck {
    /** Away from the other checks: it is 235 blocks wide. */
    private static final Pos HUB = Pos.of(400, 10, 400), PORT = HUB.offset(0, 1, 0), ENERGY = HUB.offset(1, 0, 0), CABLE = HUB.offset(1, 1, 0),
            TERMINAL = HUB.offset(1, 0, 1), DRIVE = HUB.offset(2, 0, 0), PROVIDER = HUB.offset(3, 0, 0), ASSEMBLER = HUB.offset(4, 0, 0),
            FOR_MACHINE = HUB.offset(2, 1, 0), CHEST = HUB.offset(2, 2, 0), ACCESS = HUB.offset(1, 2, 0), FURNACE = HUB.offset(4, 2, 0), KEPT = HUB.offset(1, 1, -1), CPU = HUB.offset(3, 1, 0);

    private final World world;
    private final OrderCheck.Stage stage;
    private final Key log, planks, stick, ore, ingot, coal, sand, glass, linker;
    private int step, up, passed;
    private long since;

    /** @param again the second run */
    public HubCheck(World world, OrderCheck.Stage stage, boolean again) {
        this.world = world;
        this.stage = stage;
        step = again ? 20 : 0;
        since = world.getGameTime();
        log = stage.item("oak_log");
        planks = stage.item("oak_planks");
        stick = stage.item("stick");
        ore = stage.item("iron_ore");
        ingot = stage.item("iron_ingot");
        coal = stage.item("coal");
        sand = stage.item("sand");
        glass = stage.item("glass");
        linker = Hub.items.named("ae2_gvt:machine_link_tool");
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    private TwinStarHub hub() {
        return (TwinStarHub) world.machine(HUB);
    }

    private com.lumina.bridge.screen.Desk desk;
    private int ordered;
    private final java.util.List<Data> answers = new java.util.ArrayList<>();
    private long sticks;

    /** As the page asks; null when nothing is said to it. */
    private Data ask(String what, Key key, String amount) {
        answers.clear();
        Data said = new Data().putString("asked", what);
        if (key != null)
            said.put("what", engine().write(key));
        if (amount != null)
            said.putString("amount", amount);
        desk.told(said);
        return answers.isEmpty() ? null : answers.get(answers.size() - 1);
    }

    private Data typed(String what, String text) {
        answers.clear();
        desk.told(new Data().putString("asked", what).putString("text", text));
        return answers.isEmpty() ? null : answers.get(0);
    }

    private NetworkEngine engine() {
        return (NetworkEngine) hub().node().service();
    }

    private Key sticks() {
        return stage.recipe("stick", 4, "oak_planks", null, null, "oak_planks");
    }

    /** Glass by the furnace: a pattern in the hub, which says no machine itself. */
    private Key glassPattern() {
        return stage.forMachine("sand", 1, "glass", 1);
    }

    private MachineAccess onCable() {
        return (MachineAccess) world.machine(CABLE, Face.NORTH);
    }

    private MachineAccess access() {
        return (MachineAccess) world.machine(ACCESS);
    }

    /** Puts all in, waits for as much glass and takes it; {@code more}: what else is attached to the pattern. */
    private void attach(GraphNode... more) {
        java.util.List<GraphNode> all = new java.util.ArrayList<>(java.util.Arrays.asList(more));
        all.add(GraphNode.of(NodeKind.FLOW).withKids(java.util.Arrays.asList(
                GraphNode.of(NodeKind.MACHINE).with("item", engine().write(stage.item("furnace"))),
                GraphNode.of(NodeKind.PUT), GraphNode.of(NodeKind.WAIT), GraphNode.of(NodeKind.TAKE))));
        engine().patternBook().set(glassPattern(), all);
    }

    private long waited() {
        return world.getGameTime() - since;
    }

    private void next() {
        step++;
        up = 0;
        since = world.getGameTime();
    }

    /** The hub works, and has for some ticks, so that what looks once a tick has seen it. */
    private boolean isUp() {
        boolean all = hub() != null && hub().node() != null && engine() != null && engine().hasHub();
        for (Pos pos : new Pos[]{DRIVE, PROVIDER, FOR_MACHINE, ASSEMBLER, TERMINAL})
            all &= stage.isOnline(pos);
        up = all ? up + 1 : 0;
        return up > 10;
    }

    /** The first cell of the hub, which looks south, that is made of it; {@code upper}: a slab in the upper half. */
    private static Pos cell(String id, boolean upper) {
        for (int y = 0; y < HubShape.H; y++)
            for (int z = -HubShape.R; z <= HubShape.R; z++)
                for (int x = -HubShape.R; x <= HubShape.R; x++) {
                    int cell = HubShape.cell(x, y, z);
                    if (cell != 0 && id.equals(HubShape.BLOCK_IDS[cell & HubShape.ROLE_MASK]) && (cell & HubShape.TOP) != 0 == upper)
                        return HUB.offset(x, y, z);
                }
        throw new AssertionError("no " + id);
    }

    private static boolean put(World world, Pos pos, String id, Structures.Half half) {
        return Multiblocks.game().place(world, pos, new Structures.Block(id, null, half));
    }

    private static final String CRYSTAL = "ae2_gvt:paradox_block", SLAB = "ae2:smooth_quartz_slab";
    private long built, sandBefore, glassBefore, sticksBefore, planksWanted, most;
    private Key mark;

    /** In the network and in the furnace that is to have some. */
    private long allPlanks() {
        return stage.stored(DRIVE, planks) + world.storage().count(KEPT, planks::equals);
    }

    private boolean loaded;

    /** Null while it goes on; what it found when it is done. */
    public String tick() {
        if (waited() > (step == 66 ? 900 : 400))
            throw new AssertionError("step " + step + " does not end: " + describe());
        switch (step) {
            case 0:
                stage.load(HUB, HubShape.R);
                built = System.nanoTime();
                stage.command("gvt hub build", HUB);
                built = (System.nanoTime() - built) / 1_000_000;
                same(world.machine(HUB) instanceof TwinStarHub, true, "the command builds the hub");
                same(world.machine(PORT) != null, true, "with a port");
                same(hub().site().front(), Face.SOUTH, "it looks south");
                for (Object[] at : new Object[][]{{ENERGY, "energy"}, {TERMINAL, "terminal"}, {DRIVE, "drive"}, {PROVIDER, "provider"}, {ASSEMBLER, "assembler"},
                        {FOR_MACHINE, "provider"}, {CHEST, "chest"}})
                    same(world.actions().place((Pos) at[0], stage.item((String) at[1])), 1L, "places " + at[1]);
                stage.cable(ENERGY, CABLE);
                hub().units().insert(0, Hub.craftingUnit(0), 1, false);
                hub().units().insert(1, Hub.computingUnit(0), 1, false);
                next();
                break;
            case 1:         // the network starts
                if (waited() < 40)
                    break;
                stage.cell(DRIVE);
                stage.patterns(PROVIDER, Collections.singletonList(stage.recipe("oak_planks", 4, "oak_log")));
                stage.patterns(FOR_MACHINE, Collections.singletonList(stage.forMachine("iron_ore", 2, "iron_ingot", 3)));
                same(world.storage().insert(HUB, Collections.singletonList(Face.WEST), sticks(), 1), 1L, "a pattern into the hub");
                same(hub().isFormed(), true, "all its blocks are there: formed; wrong " + Multiblocks.problems(world, HUB, 5));
                next();
                break;
            case 2:
                if (!isUp())
                    break;
                same(stage.store(DRIVE, log, 8), 8L, "logs into the network");
                same(stage.store(DRIVE, ore, 10), 10L, "ore too");
                stage.orderAtTerminal(TERMINAL, stick, 8);
                next();
                break;
            case 3:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "complete", "AE2's confirm screen has the plan");
                stage.startAtTerminal();
                same(engine().jobs().size(), 1, "the engine has the job, on the hub's own network");
                next();
                break;
            case 4:         // planks in the assembler, sticks in the hub, by the pattern that lies in it
                if (!engine().jobs().isEmpty())
                    break;
                same(stage.stored(DRIVE, stick), 8L, "sticks");
                same(stage.stored(DRIVE, log), 7L, "logs left");
                // the button that brings the network's patterns here, and one of them back again by the screen
                Key made = stage.recipe("oak_planks", 4, "oak_log");
                same(hub().takeAssemblerPatterns(), 1, "it takes the assembler's pattern, not the machine's");
                same(hub().patterns(), java.util.Arrays.asList(sticks(), made), "it is behind its own");
                same(hub().takeAssemblerPatterns(), 0, "there is no other");
                same(world.actions().extractViaGui(HUB, Face.SOUTH, Collections.singletonMap(made, 4), (k, n) -> { }, (k, n) -> { }), 1L, "taken out by the screen");
                stage.patterns(PROVIDER, Collections.singletonList(made));
                stage.breakBlock(cell(CRYSTAL, false));
                next();
                break;
            case 5:         // not formed any more: cut off, and AE2 is on its own
                if (engine().hasHub())
                    break;
                same(waited() <= 25, true, "one block less and it stops within a second: " + waited());
                same(stage.stored(DRIVE, stick), 8L, "the network goes on");
                same(put(world, cell(CRYSTAL, false), "ae2_gvt:gravity_block", Structures.Half.WHOLE), true, "another crystal in its place");
                next();
                step = 50;
                break;
            case 50:
                if (waited() < 25)
                    break;
                same(hub().isFormed(), false, "that is not the right one");
                same(put(world, cell(CRYSTAL, false), CRYSTAL, Structures.Half.WHOLE), true, "the right one");
                next();
                break;
            case 51:
                if (!hub().isFormed())
                    break;
                String slab = Multiblocks.game().named(SLAB);
                same(put(world, cell(SLAB, true), slab, Structures.Half.LOWER), true, "a slab in the wrong half");
                next();
                break;
            case 52:
                if (waited() < 5)
                    break;
                same(hub().isFormed(), false, "a slab counts only in its own half");
                same(put(world, cell(SLAB, true), Multiblocks.game().named(SLAB), Structures.Half.UPPER), true, "and in the right one");
                next();
                step = 60;
                break;
            // a machine at the network by the interface, for a pattern whose nodes say which
            case 60:
                if (!isUp())
                    break;
                for (Pos free : new Pos[]{ACCESS, FURNACE})
                    same(HubShape.cell(free.x() - HUB.x(), free.y() - HUB.y(), free.z() - HUB.z()), 0, "not a place of the hub");
                same(world.actions().place(ACCESS, stage.item("ae2_gvt:machine_access_block")), 1L, "places the interface");
                same(world.actions().place(FURNACE, stage.item("furnace")), 1L, "and a furnace");
                same(world.storage().insert(FURNACE, Collections.singletonList(Face.NORTH), coal, 1), 1L, "with fuel");
                same(world.storage().insert(HUB, Collections.singletonList(Face.WEST), glassPattern(), 1), 1L, "a pattern for it into the hub");
                same(stage.store(DRIVE, sand, 5), 5L, "sand");
                attach();
                next();
                break;
            case 61:
                if (waited() < 30)
                    break;
                stage.orderAtTerminal(TERMINAL, glass, 2);
                next();
                break;
            case 62:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "missing", "no such machine is linked yet");
                // as a player does: pick the interface, then the furnace
                Key picked = world.actions().click(ACCESS, Face.UP, linker, false, true, (k, n) -> { });
                same(picked != null && !picked.equals(linker), true, "the linker remembers the interface: " + world.actions().lastClick());
                same(world.actions().click(FURNACE, Face.UP, picked, false, false, (k, n) -> { }), picked, "and stays as it is");
                same(access().machines().size(), 1, "the furnace is linked: " + world.actions().lastClick());
                attach(GraphNode.of(NodeKind.MAX_RUNS).with("n", 1));
                next();
                break;
            case 63:
                if (waited() < 30)
                    break;
                stage.orderAtTerminal(TERMINAL, glass, 2);
                next();
                break;
            case 64:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "missing", "only one run of it is allowed");
                attach();
                stage.orderAtTerminal(TERMINAL, glass, 2);
                next();
                break;
            case 65:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "complete", "two by the furnace");
                stage.startAtTerminal();
                next();
                break;
            case 66:
                if (!engine().jobs().isEmpty())
                    break;
                same(stage.stored(DRIVE, glass), 2L, "glass in the network");
                same(stage.stored(DRIVE, sand), 3L, "sand left");
                // it burns still, which in the oldest version is a block of its own
                same(engine().look(access().machines().get(0)).state().name(), "IDLE", "the furnace is known while it burns: " + stage.block(FURNACE));
                next();
                step = 67;
                break;
            // the page of what there is to know of a network
            case 67:
                desk = new com.lumina.twinstar.network.NetworkDesk(this::engine, player -> { }, player -> { }, (player, what) -> { });
                desk.opened(stage.wearer(HUB).player(), answers::add);
                Data stored = ask("stored", null, null);
                long there = 0;
                for (Data each : stored.getList("all"))
                    if (glass.equals(engine().read(each.getData("what"))))
                        there = each.getLong("amount");
                same(there, 2L, "it lists the glass");
                Data found = ask("find", glass, null);
                same(found.getList("all").size(), 1, "which lies in one cell");
                same(found.getList("all").getData(0).getString("amount"), "2", "all of it");
                same(new Pos(found.getList("all").getData(0).getLong("pos")), DRIVE, "in the drive");
                same(found.getList("all").getData(0).getString("world"), world.name(), "of this world, by the name it is found by");
                long used = 0;
                for (Data each : ask("usage", null, null).getData("all").getList("all"))
                    if (new Pos(each.getLong("pos")).equals(FURNACE))
                        for (Data row : each.getList("rows"))
                            used += sand.equals(engine().read(row.getData("what"))) ? row.getLong("totals2") : 0;
                same(used, 2L, "the furnace used up two sand");
                Data theory = ask("theory", stick, null);
                same(theory.getBoolean("known") && theory.getList("routes").size() > 0, true, "there is a way to make sticks");
                sticks = stage.stored(DRIVE, stick);
                answers.clear();
                desk = new com.lumina.twinstar.network.OrderDesk(this::engine, stick, 3, true, new com.lumina.twinstar.network.OrderDesk.Ways() {
                    @Override
                    public void back(com.lumina.bridge.content.Player player) {
                        ordered = 1;
                    }

                    @Override
                    public void original(com.lumina.bridge.content.Player player) {
                    }

                    @Override
                    public void theory(com.lumina.bridge.content.Player player) {
                    }
                });
                desk.opened(stage.wearer(HUB).player(), answers::add);
                same(answers.get(0).getString("text"), "3", "an order starts with what it was picked with");
                same(answers.get(0).getInt("routes") > 0 && stick.equals(engine().read(answers.get(0).getData("what"))), true, "and knows a way to make it");
                same(typed("check", "2k").getInt("verdict"), com.lumina.twinstar.network.OrderDesk.FINE, "2k is an amount");
                same(typed("check", "two").getInt("verdict"), com.lumina.twinstar.network.OrderDesk.NO_AMOUNT, "two is none");
                answers.clear();
                desk.told(new Data().putString("asked", "step").putString("text", "1").putLong("by", 10));
                same(answers.get(0).getString("text"), "10", "+10 from one");
                typed("plan", "4");
                next();
                break;
            case 68:
                Data told = ask("poll", null, null);
                if (told == null)
                    break;
                com.lumina.twinstar.order.PlanView plan = com.lumina.twinstar.order.PlanView.read(told.getData("view"), engine()::read);
                same(plan.complete() && plan.fits() && plan.missing().isEmpty(), true, "four sticks can be made");
                same(plan.rows().get(0).key().equals(stick) && plan.rows().get(0).amount().equals("4") && plan.rows().size() > 1, true, "from what is listed under them");
                same(plan.graph().items().get(0).key().equals(stick) && !plan.graph().recipes().isEmpty(), true, "and the graph has it too");
                answers.clear();
                desk.told(new Data().putString("asked", "mark").putInt("row", 1).putInt("mark", com.lumina.twinstar.order.ItemMark.AVOID.ordinal()).putString("keep", ""));
                same(answers.get(0).getString("asked"), "plan", "a mark has it planned again");
                next();
                break;
            case 69:
                if (ordered == 0) {
                    if (ask("poll", null, null) == null)
                        break;
                    ask("start", null, null);
                    same(ordered, 1, "it starts, and leads back");
                }
                if (!engine().jobs().isEmpty())
                    break;
                same(stage.stored(DRIVE, stick), sticks + 4, "four more sticks");
                next();
                step = 70;
                break;
            // our own pattern terminal, on the cable
            case 70:
                stage.part(CABLE, Face.SOUTH, "ae2_gvt:twin_star_pattern_terminal");
                next();
                break;
            case 71:
                if (waited() < 20 || !isUp())
                    break;
                int had = hub().patterns().size();
                same(stage.write(CABLE, null, new Stack[]{new Stack(sand, 2)}, new Stack(glass, 2)) == null, false, "without a machine it stays in the terminal");
                same(hub().patterns().size(), had, "and not in the hub");
                same(stage.write(CABLE, stage.item("furnace"), new Stack[]{new Stack(sand, 2)}, new Stack(glass, 2)) == null, true, "with one it is gone from the terminal; it remembers " + stage.terminalData(CABLE).raw() + ", hub " + hub().patterns().size());
                same(hub().patterns().size(), had + 1, "into the hub");
                Key wrote = hub().patterns().get(had);
                java.util.List<GraphNode> attached = engine().patternBook().of(wrote);
                same(attached.size(), 1, "with one node");
                same(attached.get(0).key("item", engine()::read), stage.item("furnace"), "which says the machine");
                same(stage.write(CABLE, stage.item("furnace"), new Stack[]{new Stack(sand, 2)}, new Stack(glass, 2)), wrote, "a second one is the same, and stays");
                same(hub().patterns().size(), had + 1, "the hub has it once");
                same(stage.write(CABLE, stage.item("anvil"), new Stack[]{new Stack(sand, 2)}, new Stack(glass, 2)), wrote, "written for another machine");
                same(engine().patternBook().of(wrote).get(0).key("item", engine()::read), stage.item("anvil"), "it is for that one now");
                same(engine().patternBook().of(wrote).size(), 1, "and only that");
                // with a crafting table it is the game's recipe, the same as AE2's own terminal writes
                Key table = stage.item("crafting_table");
                same(stage.write(CABLE, table, new Stack[]{new Stack(planks, 1), null, null, new Stack(planks, 1)}, new Stack(stick, 4)), sticks(), "sticks, which the hub has");
                same(stage.write(CABLE, table, new Stack[]{new Stack(planks, 1), new Stack(planks, 1)}, new Stack(stick, 4)) == null, true, "that is no recipe: nothing is written");
                same(stage.write(CABLE, table, new Stack[]{new Stack(planks, 1), null, null, new Stack(planks, 1)}, new Stack(stick, 5)) == null, true, "nor with another count");
                stage.look(CABLE, wrote);
                same(Hub.items.read(stage.terminalData(CABLE).getData("machine")), stage.item("anvil"), "a pattern put in brings its machine");
                stage.look(CABLE, sticks());
                same(Hub.items.read(stage.terminalData(CABLE).getData("machine")), table, "and a recipe the crafting table");
                next();
                step = 80;
                break;
            // the interface on the cable: it works the block it sits on, here as an ME interface
            case 80:
                same(HubShape.cell(KEPT.x() - HUB.x(), KEPT.y() - HUB.y(), KEPT.z() - HUB.z()), 0, "not a place of the hub");
                same(world.actions().place(KEPT, stage.item("furnace")), 1L, "a furnace beside the cable");
                stage.part(CABLE, Face.NORTH, "ae2_gvt:machine_access_interface");
                next();
                break;
            case 81:
                if (waited() < 20 || !isUp() || onCable() == null || !onCable().isAccessActive())
                    break;
                same(onCable().machines().size(), 1, "it has the block it sits on");
                same(onCable().machines().get(0).getMachinePos(), KEPT, "the furnace");
                same(stage.store(DRIVE, coal, 9), 9L, "coal into the network");
                same(world.storage().insert(KEPT, Collections.singletonList(Face.UP), sand, 2), 2L, "something it is not to keep");
                sandBefore = stage.stored(DRIVE, sand);
                glassBefore = stage.stored(DRIVE, glass);
                same(onCable().stocks(true), true, "as an ME interface");
                onCable().machines().get(0).stock(0, coal, 5);
                same(world.storage().insert(CABLE, Collections.singletonList(Face.NORTH), glass, 3), 3L, "a pipe puts glass into it");
                same(world.storage().insert(CABLE, Collections.singletonList(Face.NORTH), stage.water(), 1000), 1000L, "and water");
                same(engine().patterns().isEmpty(), false, "the hub goes on");
                next();
                break;
            case 82:
                if (waited() < 70)
                    break;
                same(world.storage().count(KEPT, coal::equals), 5L, "it keeps 5 coal in the furnace");
                same(stage.stored(DRIVE, coal), 4L, "from the network");
                same(stage.stored(DRIVE, sand), sandBefore + 2, "and the rest is taken back");
                same(stage.stored(DRIVE, glass), glassBefore + 3, "what is put into it goes into the network");
                same(world.storage().count(CABLE, stage.water()::equals) + engine().stored().extract(stage.water(), 1_000_000, true), 1000L, "water stays while nothing stores it; in the network "
                        + engine().stored().extract(stage.water(), 1_000_000, true));
                same(onCable().accessPoints().size(), 0, "the hub leaves its machine alone");
                // all furnaces round it at once; then the linker on the part itself
                access().linkSame(world, FURNACE, Face.UP);
                same(access().machines().size(), 2, "the other furnace is linked too");
                access().linkSame(world, FURNACE, Face.UP);
                same(access().machines().size(), 2, "and only once");
                access().toggle(world, KEPT, Face.UP);
                Key onPart = world.actions().click(CABLE, Face.NORTH, linker, false, true, (k, n) -> { });
                same(onPart != null && !onPart.equals(linker), true, "the linker remembers the part: " + world.actions().lastClick());
                same(world.actions().click(FURNACE, Face.UP, onPart, false, false, (k, n) -> { }), onPart, "and links to it");
                same(onCable().machines().get(0).getMachinePos(), FURNACE, "that one instead of its own");
                onCable().toggle(world, FURNACE, Face.UP);
                same(onCable().machines().get(0).getMachinePos(), KEPT, "let go of, its own again");
                next();
                step = 90;
                break;
            // a stock that is kept: sticks, some at a time
            case 90:
                stage.store(DRIVE, log, 4);
                sticksBefore = stage.stored(DRIVE, stick);
                engine().requests().set(stick, sticksBefore + 8, 4, true);
                most = 0;
                next();
                break;
            case 91:
                for (NetworkJob job : engine().jobs())
                    most = Math.max(most, job.amount());
                if (stage.stored(DRIVE, stick) < sticksBefore + 8 || !engine().jobs().isEmpty() || engine().requests().all().get(0).state() != Restock.State.IDLE)
                    break;
                same(stage.stored(DRIVE, stick), sticksBefore + 8, "as many sticks as asked for, and no more");
                same(most, 4L, "four at a time");
                // the interface keeps coal; now planks too, which are not there
                same(Hub.items.named("ae2_gvt:hub_port").equals(Hub.items.craftingCard()), false, "a card is a card");
                same(onCable().card().insert(0, coal, 1, false), 0, "only a crafting card goes in");
                planksWanted = stage.stored(DRIVE, planks) + 4;
                onCable().machines().get(0).stock(1, planks, planksWanted);
                next();
                break;
            case 92:
                if (waited() < 30)
                    break;
                same(engine().jobs().isEmpty(), true, "without the card nothing is ordered");
                same(onCable().card().insert(0, Hub.items.craftingCard(), 1, false), 1, "the card");
                next();
                break;
            case 93:
                if (allPlanks() < planksWanted || !engine().jobs().isEmpty() || waited() < 60)
                    break;
                same(allPlanks(), planksWanted, "what was missing is made, once");
                same(onCable().crafting(planks), Restock.State.IDLE, "and that is all");
                onCable().machines().get(0).stock(1, null, 0);
                // glass that would not come back: a mark for it
                stage.marks(true);
                same(stage.write(CABLE, stage.item("furnace"), new Stack[]{new Stack(sand, 1)}, new Stack(glass, 3)) == null, true, "a pattern with a mark goes into the hub");
                stage.marks(false);
                same(hub().patterns().size(), 4, "behind the others");
                mark = engine().pattern(hub().patterns().get(3)).pattern().outputs().get(0).key();
                same(Hub.items.isMark(mark), true, "its product is a mark");
                same(Hub.items.origin(mark), glass, "which stands for glass");
                same(mark.displayName(), glass.displayName(), "and is called so");
                stage.store(DRIVE, sand, 2);
                sandBefore = stage.stored(DRIVE, sand);
                next();
                break;
            case 94:
                if (waited() < 30)
                    break;
                stage.orderAtTerminal(TERMINAL, mark, 6);
                next();
                break;
            case 95:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "complete", "marks can be ordered");
                stage.startAtTerminal();
                next();
                break;
            case 96:
                if (!engine().jobs().isEmpty())
                    break;
                same(waited() < 150, true, "done long before the furnace is: " + waited());
                same(stage.stored(DRIVE, sand), sandBefore - 2, "the sand is in the furnace");
                same(stage.stored(DRIVE, mark), 0L, "there is no such thing in the network");
                next();
                step = 6;
                break;
            case 6:
                if (!isUp())
                    break;
                stage.orderAtTerminal(TERMINAL, ingot, 3);
                next();
                break;
            case 7:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "complete", "ingots by a machine");
                stage.startAtTerminal();
                next();
                break;
            case 8:
                if (world.storage().count(CHEST, ore::equals) < 2)
                    break;
                same(engine().jobs().size(), 1, "the job waits for the machine");
                return "hub on a network passed: " + passed + " answers; built in " + built + " ms";

            case 20:        // everything is loaded again
                if (!loaded)
                    stage.load(HUB, HubShape.R);
                loaded = true;
                if (!isUp() || engine().jobs().isEmpty())
                    break;
                same(hub().isFormed(), true, "still formed");
                same(engine().jobs().size(), 1, "the job is back after the restart");
                same(hub().patterns().subList(0, 2), java.util.Arrays.asList(sticks(), glassPattern()), "and the patterns");
                same(hub().patterns().size(), 4, "with those from the terminal");
                same(Hub.items.isMark(engine().pattern(hub().patterns().get(3)).pattern().outputs().get(0).key()), true, "one makes a mark");
                same(engine().requests().all().size(), 1, "the stock asked for");
                same(engine().requests().all().get(0).what, stick, "sticks");
                same(onCable().card().count(0), 1, "the interface has its card");
                same(engine().patternBook().of(hub().patterns().get(2)).size(), 1, "which is for its machine still");
                same(Hub.items.read(stage.terminalData(CABLE).getData("machine")), stage.item("furnace"), "the terminal remembers its own");
                same(onCable().stocks(), true, "the interface on the cable is an ME interface still");
                same(world.storage().count(CABLE, stage.water()::equals) + engine().stored().extract(stage.water(), 1_000_000, true), 1000L, "with the water in it");
                same(engine().patternBook().of(glassPattern()).size(), 1, "with what is attached to one");
                same(access().machines().size(), 1, "and the furnace is linked still");
                same(stage.stored(DRIVE, ingot), 0L, "no ingot yet");
                same(stage.store(DRIVE, ingot, 3), 3L, "the machine is done");
                next();
                break;
            case 21:
                if (!engine().jobs().isEmpty())
                    break;
                same(stage.stored(DRIVE, ingot), 3L, "the ingots are in the network");
                // a machine that takes nothing: the next job keeps its ore
                world.storage().take(CHEST, ore::equals, 2, (k, n) -> { });
                same(world.storage().insert(CHEST, Collections.singletonList(Face.UP), coal, 27 * 64), 27L * 64, "the chest is full");
                stage.orderAtTerminal(TERMINAL, ingot, 6);
                next();
                break;
            case 22:
                if (stage.planAtTerminal() == null)
                    break;
                stage.startAtTerminal();
                same(engine().jobs().size(), 1, "a job that cannot go on");
                same(stage.stored(DRIVE, ore), 4L, "it has 4 of the 8 ore");
                next();
                break;
            case 23:
                if (waited() < 20)
                    break;
                Key third = hub().patterns().get(2), fourth = hub().patterns().get(3);
                stage.breakBlock(HUB);
                same(world.machine(HUB) == null, true, "the controller is gone");
                same(stage.stored(DRIVE, ore), 8L, "and the ore is back in the network");
                Map<Key, Long> fell = new HashMap<>(), wanted = new HashMap<>();
                world.actions().pickUp(HUB, k -> true, (k, n) -> fell.merge(k, n, Long::sum));
                for (Key key : new Key[]{Hub.items.named("ae2_gvt:twin_star_hub"), Hub.craftingUnit(0), Hub.computingUnit(0), sticks(), glassPattern(), third, fourth})
                    wanted.put(key, 1L);
                same(fell, wanted, "what was in it fell");
                stage.orderAtTerminal(TERMINAL, planks, 4);
                next();
                break;
            case 24:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "complete", "AE2 plans by itself again");
                // the interface goes on with a CPU of AE2's
                same(HubShape.cell(CPU.x() - HUB.x(), CPU.y() - HUB.y(), CPU.z() - HUB.z()), 0, "not a place of the hub");
                stage.breakBlock(ACCESS);       // a network without a controller has no more than 8 channels
                same(world.actions().place(CPU, stage.item("cpu")), 1L, "a crafting storage");
                planksWanted = allPlanks() + 4;
                same(stage.stored(DRIVE, log) > 0, true, "there are logs");
                onCable().machines().get(0).stock(1, planks, planksWanted);
                next();
                step = 26;
                break;
            case 26:
                if (allPlanks() < planksWanted)
                    break;
                if (++up < 60)
                    break;
                same(allPlanks(), planksWanted, "AE2 made what was missing, once");
                same(onCable().crafting(planks), Restock.State.IDLE, "and it is done");
                onCable().machines().get(0).stock(1, null, 0);
                // a controller put back finds the structure, and the command takes all of it down
                Multiblocks.game().place(world, HUB, new Structures.Block("ae2_gvt:twin_star_hub", Face.SOUTH, Structures.Half.WHOLE));
                next();
                step = 25;
                break;
            case 25:
                if (waited() < 10)
                    break;
                same(hub().isFormed(), true, "a new controller forms at once");
                stage.command("gvt hub clear", HUB);
                same(world.machine(HUB) == null && world.machine(PORT) == null, true, "the command clears it");
                for (String id : new String[]{CRYSTAL, "ae2_gvt:hub_ring", "ae2_gvt:structure_frame", SLAB})
                    same(Multiblocks.game().at(world, cell(id, id.equals(SLAB))).id(), "minecraft:air", id + " is gone");
                return "hub after a restart passed: " + passed + " answers";
            default:
                throw new IllegalStateException();
        }
        return null;
    }

    private String describe() {
        StringBuilder out = new StringBuilder();
        for (Pos pos : new Pos[]{ENERGY, TERMINAL, DRIVE, PROVIDER, ASSEMBLER, FOR_MACHINE, CABLE, PORT, HUB})
            out.append(stage.block(pos)).append(stage.isOnline(pos) ? " online; " : " OFFLINE; ");
        TwinStarHub hub = hub();
        out.append("wrong ").append(Multiblocks.problems(world, HUB, 5)).append("; ");
        return out + (hub == null ? "no hub" : "hub active " + hub.isActive() + ", its node " + (hub.node() != null && hub.node().isActive())
                + ", jobs " + (hub.node() == null || engine() == null ? "?" : engine().jobs().size()));
    }
}
