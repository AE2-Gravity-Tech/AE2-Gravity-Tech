package com.lumina.check;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.hub.TwinStarHub;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.twinstar.network.NetworkEngine;

/**
 * The same for every version: the mod's own hub on a real ME network, by its port and a cable, and orders from AE2's own terminal. The first
 * run leaves a job that waits for a machine; the second is after the server ended and started again. In Java 8, as with the old versions.
 */
public final class HubCheck {
    private static final Pos ENERGY = Pos.of(6, 116, 8), TERMINAL = Pos.of(5, 116, 8), DRIVE = Pos.of(7, 116, 8), PROVIDER = Pos.of(8, 116, 8),
            ASSEMBLER = Pos.of(9, 116, 8), FOR_MACHINE = Pos.of(7, 117, 8), CHEST = Pos.of(7, 118, 8), CABLE = Pos.of(6, 117, 8),
            PORT = Pos.of(6, 118, 8), HUB = Pos.of(6, 119, 8);

    private final World world;
    private final OrderCheck.Stage stage;
    private final Key log, planks, stick, ore, ingot, coal;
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
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    private TwinStarHub hub() {
        return (TwinStarHub) world.machine(HUB);
    }

    private NetworkEngine engine() {
        return (NetworkEngine) hub().node().service();
    }

    private Key sticks() {
        return stage.recipe("stick", 4, "oak_planks", null, null, "oak_planks");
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

    /** As a player who sneaks and has nothing in the hand. */
    private void turnTestSwitch() {
        world.actions().click(HUB, Face.UP, null, false, true, (k, n) -> { });
    }

    /** Null while it goes on; what it found when it is done. */
    public String tick() {
        if (waited() > 400)
            throw new AssertionError("step " + step + " does not end: " + describe());
        switch (step) {
            case 0:
                for (Object[] at : new Object[][]{{ENERGY, "energy"}, {TERMINAL, "terminal"}, {DRIVE, "drive"}, {PROVIDER, "provider"}, {ASSEMBLER, "assembler"},
                        {FOR_MACHINE, "provider"}, {CHEST, "chest"}})
                    same(world.actions().place((Pos) at[0], stage.item((String) at[1])), 1L, "places " + at[1]);
                stage.cable(ENERGY, CABLE);
                same(world.actions().place(PORT, Hub.items.named("ae2_gvt:hub_port")), 1L, "places the port");
                same(world.actions().place(HUB, Hub.items.named("ae2_gvt:twin_star_hub")), 1L, "places the hub");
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
                same(engine().hasHub(), false, "it does nothing while it is not formed");
                turnTestSwitch();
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
                turnTestSwitch();
                next();
                break;
            case 5:         // not formed any more: cut off, and AE2 is on its own
                same(engine().hasHub(), false, "it stops at once");
                same(stage.stored(DRIVE, stick), 8L, "the network goes on");
                turnTestSwitch();
                next();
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
                return "hub on a network passed: " + passed + " answers";

            case 20:        // everything is loaded again
                if (!isUp() || engine().jobs().isEmpty())
                    break;
                same(engine().jobs().size(), 1, "the job is back after the restart");
                same(hub().patterns(), Collections.singletonList(sticks()), "and the pattern");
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
                stage.breakBlock(HUB);
                same(world.machine(HUB) == null, true, "the hub is gone");
                same(stage.stored(DRIVE, ore), 8L, "and the ore is back in the network");
                Map<Key, Long> fell = new HashMap<>(), wanted = new HashMap<>();
                world.actions().pickUp(HUB, k -> true, (k, n) -> fell.merge(k, n, Long::sum));
                for (Key key : new Key[]{Hub.items.named("ae2_gvt:twin_star_hub"), Hub.craftingUnit(0), Hub.computingUnit(0), sticks()})
                    wanted.put(key, 1L);
                same(fell, wanted, "what was in it fell");
                stage.orderAtTerminal(TERMINAL, planks, 4);
                next();
                break;
            case 24:
                if (stage.planAtTerminal() == null)
                    break;
                same(stage.planAtTerminal(), "complete", "AE2 plans by itself again");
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
        return out + (hub == null ? "no hub" : "hub active " + hub.isActive() + ", its node " + (hub.node() != null && hub.node().isActive())
                + ", jobs " + (hub.node() == null || engine() == null ? "?" : engine().jobs().size()));
    }
}
