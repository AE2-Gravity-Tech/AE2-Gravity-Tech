package com.lumina.check;

import com.lumina.ae2_gvt.building.Builder;
import com.lumina.ae2_gvt.building.Projection;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.content.Tool;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.lmb.core.Instance;
import com.lumina.lmb.world.Multiblocks;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

/** The builder puts up a large factory out of a player's slots and takes it down again. */
final class BuildCheck {
    private static final Pos AT = Pos.of(60, 101, 180);
    private static final String FACTORY = "ae2_gvt:large_gravity_factory";
    private final World world;
    private final OrderCheck.Stage stage;
    private final Builder builder = new Builder();
    private final Held held = new Held();
    private int step, passed;
    private long since;

    private static final class Held implements Tool.Held {
        Data data = new Data();

        @Override
        public Data data() {
            return data;
        }

        @Override
        public void remember(Data now) {
            data = now;
        }

        @Override
        public void useUp() {
        }
    }

    BuildCheck(World world, OrderCheck.Stage stage) {
        this.world = world;
        this.stage = stage;
        since = world.getGameTime();
    }

    private void same(Object got, Object wanted, String what) {
        if (!wanted.equals(got))
            throw new AssertionError(what + ": got " + got + ", wanted " + wanted);
        passed++;
    }

    /** One who sneaks, and has to pay for what they build. */
    private Player player() {
        Player real = stage.wearer(AT.offset(0, 0, 3)).player();
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (self, method, with) -> {
            if (method.getName().equals("isSneaking") || method.getName().equals("isHere"))
                return true;
            if (method.getName().equals("isCreative"))
                return false;
            if (method.getName().equals("open") || method.getName().equals("show"))
                return null;
            try {
                return method.invoke(real, with);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        });
    }

    private static Key item(String id) {
        return Multiblocks.game().item("ae2_gvt:" + id);
    }

    private boolean isFormed() {
        Instance<Structures.Block> factory = Multiblocks.at(world, AT);
        return factory != null && factory.isFormed();
    }

    private void click(Player player) {
        same(builder.usedOn(player, held, world, new Tool.Click(AT, Face.SOUTH, false, null, false)), true, "the click is the builder's");
    }

    private void next() {
        step++;
        since = world.getGameTime();
    }

    /** Once a tick; how many answers when it is done, 0 until then. */
    int tick() {
        long waited = world.getGameTime() - since;
        if (waited > 600)
            throw new AssertionError("step " + step + " of the building check does not end");
        switch (step) {
            case 0:
                stage.load(AT, 16);
                same(Multiblocks.game().place(world, AT, new Structures.Block(FACTORY, Face.SOUTH, Half.WHOLE)), true, "a controller alone");
                next();
                break;
            case 1:
                if (waited < 5)
                    break;
                Player player = player();
                same(player.inHand() == null, true, "an empty hand");
                same(Projection.asked(player, world, AT), true, "shows what is to be built");
                same(player.store(item("paradox_machine_casing"), 17) + player.store(item("paradox_window"), 16) + player.store(item("black_hole_core"), 1), 34, "all but one core in the player's slots");
                click(player);
                next();
                break;
            case 2:
                if (waited < 40)
                    break;
                same(isFormed(), false, "one core is missing");
                same(player().fetch(item("paradox_window"), 64), 0, "all windows are used");
                same(player().store(item("black_hole_core"), 1), 1, "here it is");
                click(player());
                next();
                break;
            case 3:
                if (!isFormed())
                    break;
                same(Projection.asked(player(), world, AT), false, "complete, there is nothing to show");
                held.data = new Data().putInt("modes", 1);
                click(player());
                next();
                break;
            case 4:
                if (waited < 40)
                    break;
                same(isFormed(), false, "it is taken down");
                same(Multiblocks.game().at(world, AT).id(), FACTORY, "but for its controller");
                same(player().fetch(item("paradox_window"), 64), 16, "and all is given back");
                same(player().fetch(item("paradox_machine_casing"), 64), 17, "casings too");
                same(player().fetch(item("black_hole_core"), 64), 2, "and cores");
                Multiblocks.game().place(world, AT, Structures.Block.AIR);
                return passed;
            default:
                break;
        }
        return 0;
    }
}
