package com.lumina.check;

import com.lumina.ae2_gvt.factory.Factory;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

import java.util.Collections;
import java.util.List;

/** The gravity factory of one block, in a running world: by itself, on a network, and with what pattern providers ask it for. */
final class FactoryCheck {
    private static final Pos ALONE = Pos.of(20, 101, 40), ENERGY = Pos.of(24, 101, 40), DRIVE = Pos.of(25, 101, 40), ON_NETWORK = Pos.of(26, 101, 40);
    static final Pos KEPT = Pos.of(20, 101, 43);
    private static final String ID = "ae2_gvt:";
    private static final List<Face> UP = Collections.singletonList(Face.UP);

    private final World world;
    private final OrderCheck.Stage stage;
    private final Structures blocks = Multiblocks.game();
    private int step, passed;
    private long since, slowly;

    FactoryCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
        since = world.getGameTime();
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted + saved(ALONE) + saved(ON_NETWORK));
        passed++;
    }

    /** What a factory has in it, when something went wrong. */
    private String saved(Pos pos) {
        com.lumina.bridge.data.Data data = new com.lumina.bridge.data.Data();
        if (world.machine(pos) != null)
            world.machine(pos).save(data);
        return "; " + data;
    }

    private static Key ours(String id) {
        return Hub.items.named(ID + id);
    }

    private void put(Pos pos, Key block) {
        same(world.actions().place(pos, block), 1L, "places " + block);
    }

    private long in(Pos pos, Key key, long amount) {
        return world.storage().insert(pos, UP, key, amount);
    }

    private long out(Pos pos, Key key, long amount) {
        return world.storage().retrieve(pos, key, amount, (k, n) -> { });
    }

    private void next() {
        step++;
        since = world.getGameTime();
    }

    static int after(World world, OrderCheck.Stage stage) {
        if (!(world.machine(KEPT) instanceof Factory))
            throw new AssertionError("the factory is there after the restart");
        if (stage.hand(KEPT, stage.forMachine(ID + "gravity_dust", 1, "stick", 1)))
            throw new AssertionError("no such recipe");
        long made = world.storage().retrieve(KEPT, ours("gravity_crystal"), 64, (k, n) -> { });
        if (made != 5)
            throw new AssertionError("it had made 5 of the 10 crystals asked for and goes on: " + made);
        return 1;
    }

    /** Once a tick; how many answers when it is done, 0 until then. */
    int tick() {
        long waited = world.getGameTime() - since;
        if (waited > 600)
            throw new AssertionError("step " + step + " of the factory does not end");
        Key dust = ours("gravity_dust"), crystal = ours("gravity_crystal"), factory = ours("gravity_processing_factory"), alloy = ours("gravity_alloy_dust"), ingot = ours("gravity_alloy_ingot");
        switch (step) {
            case 0:
                stage.load(ALONE, 16);
                put(ALONE, factory);
                same(in(ALONE, dust, 3), 3L, "dust by a pipe");
                next();
                break;
            case 1:
                if (waited < 30)
                    break;
                same(out(ALONE, crystal, 64), 0L, "nothing without energy");
                same(stage.charge(ALONE, 5000), 5000L, "energy by a cable");
                next();
                break;
            case 2:
                if (waited < 70)
                    break;
                same(out(ALONE, crystal, 64), 3L, "a crystal for each dust, one a second");
                same(out(ALONE, dust, 64), 0L, "nothing left, and inputs do not come out");
                same(stage.charge(ALONE, 1), 1L, "it takes more");
                // a gravitonless recipe with chaos matter: all at once
                same(in(ALONE, dust, 60), 60L, "sixty dust");
                same(((Factory) world.machine(ALONE)).settings().getInt("cards"), 0, "no cards yet");
                same(in(ALONE, dust, 60), 60L, "and as many again");
                com.lumina.bridge.data.Data held = new com.lumina.bridge.data.Data();
                world.machine(ALONE).save(held);
                long sum = 0;
                for (com.lumina.bridge.data.Data each : held.getList("inputs"))
                    sum += each.getLong("amount");
                same(sum, 120L, "and no more than that");
                put(ALONE.relative(Face.UP, 1), stage.item("hopper"));
                same(in(ALONE.relative(Face.UP, 1), dust, 5), 5L, "five more through a hopper");
                stage.charge(ALONE, 300_000);
                next();
                break;
            case 3:
                if (waited < 110)
                    break;
                same(world.storage().count(ALONE.relative(Face.UP, 1), dust::equals), 0L, "the hopper is empty");
                blocks.erase(world, ALONE.relative(Face.UP, 1));
                long slow = out(ALONE, crystal, 64);
                same(slow >= 4 && slow <= 6, true, "one after the other: " + slow);
                slowly = slow;
                Panels.chaos(world, ALONE, 6);
                next();
                break;
            case 4:
                if (waited < 45)
                    break;
                same(out(ALONE, crystal, 64), 64L, "64 at once with six chaos matter");
                com.lumina.bridge.data.Data inside = new com.lumina.bridge.data.Data();
                world.machine(ALONE).save(inside);
                same(inside.getList("inputs").size() <= 1, true, "the same things are in one slot");
                put(ENERGY, stage.item("energy"));
                put(DRIVE, stage.item("drive"));
                stage.cell(DRIVE);
                put(ON_NETWORK, factory);
                next();
                break;
            case 5:
                if (waited < 60 || !stage.isOnline(ON_NETWORK))
                    break;
                stage.holdsMatter(DRIVE);
                next();
                break;
            case 6:
                if (waited < 5)
                    break;
                same(in(ON_NETWORK, alloy, 64), 64L, "alloy dust");
                next();
                break;
            case 7:
                if (waited < 40)
                    break;
                same(out(ON_NETWORK, ingot, 64), 0L, "it waits for gravitons");
                same(stage.store(DRIVE, Gravitons.graviton(), 20), 20L, "twenty gravitons into the network");
                next();
                break;
            case 8:
                if (waited < 40)
                    break;
                same(out(ON_NETWORK, ingot, 64), 64L, "ingots, with the network's energy");
                same(stage.stored(DRIVE, Gravitons.graviton()), 12L, "for eight of them");
                // whole patterns
                same(stage.hand(ON_NETWORK, stage.forMachine(ID + "gravity_alloy_dust", 63, ID + "gravity_alloy_ingot", 64)), false, "not what the recipe takes");
                same(stage.hand(ON_NETWORK, stage.forMachine(ID + "gravity_alloy_dust", 64, ID + "gravity_alloy_ingot", 64)), true, "a provider's pattern");
                same(in(ON_NETWORK, dust, 1), 1L, "something else beside it");
                Panels.stores(world, ON_NETWORK);
                next();
                break;
            case 9:
                if (waited < 60)
                    break;
                same(stage.stored(DRIVE, ingot), 64L, "made, and stored by itself");
                same(stage.stored(DRIVE, Gravitons.graviton()), 4L, "eight gravitons more");
                // a card copies the setting and the speed cards
                stage.pocket(Hub.items.speedCard(), 3);
                Panels.cards(world, ON_NETWORK, 2);
                stage.copy(ON_NETWORK, ALONE);
                same(((Factory) world.machine(ALONE)).settings(), ((Factory) world.machine(ON_NETWORK)).settings(), "both are set the same");
                same(stage.pocket(Hub.items.speedCard(), 0), 1, "the two cards came out of the player's slots");
                stage.charge(ALONE, 100_000);
                same(out(ALONE, crystal, 64), 125L - slowly - 64, "all of it became crystals, none was lost or doubled");
                same(stage.hand(ALONE, stage.forMachine(ID + "gravity_dust", 10, ID + "gravity_crystal", 10)), true, "ten at once");
                next();
                break;
            case 10:
                if (waited < 15)
                    break;
                same(out(ALONE, crystal, 64), 10L, "three steps a tick");
                // half done when the server ends
                put(KEPT, factory);
                stage.charge(KEPT, 5000);
                same(stage.hand(KEPT, stage.forMachine(ID + "gravity_dust", 10, ID + "gravity_crystal", 10)), true, "ten for one that has energy for five");
                next();
                break;
            case 11:
                if (waited < 130)
                    break;
                stage.breakBlock(ALONE);
                same(blocks.at(world, ALONE), Block.AIR, "broken");
                same(dropped(ALONE, ours("chaos_matter")), 6, "its chaos matter falls out");
                same(dropped(ALONE, Hub.items.speedCard()), 2, "and the cards");
                same(dropped(ALONE, factory), 1, "and itself");
                return passed;
            default:
                throw new IllegalStateException();
        }
        return 0;
    }

    private int dropped(Pos pos, Key key) {
        int n = 0;
        for (com.lumina.bridge.content.Life.Lying item : world.life().lying(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, 3))
            if (item.key().equals(key)) {
                n += item.count();
                item.take(item.count());
            }
        return n;
    }

    /** What its screen's server side does. */
    private static final class Panels {
        private static com.lumina.bridge.screen.Panel of(World world, Pos pos) {
            return Factory.SCREEN.panel().apply(world.machine(pos));
        }

        static void chaos(World world, Pos pos, int count) {
            if (of(world, pos).quickMove(ours("chaos_matter"), count) != count)
                throw new AssertionError("chaos matter goes to its slot");
        }

        static void cards(World world, Pos pos, int count) {
            if (of(world, pos).quickMove(Hub.items.speedCard(), count) != count)
                throw new AssertionError("speed cards go to their slots");
        }

        static void stores(World world, Pos pos) {
            of(world, pos).act(null, "stores", 1);
        }
    }
}
