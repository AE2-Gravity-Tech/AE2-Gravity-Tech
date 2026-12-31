package com.lumina.check;

import com.lumina.ae2_gvt.building.Builder;
import com.lumina.ae2_gvt.building.Projection;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Tool;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

/** For pictures: controllers without their structures, and what there is to see of those. */
final class ShownBuilding {
    private ShownBuilding() {
    }

    static void put(World world) {
        Multiblocks.game().place(world, Pos.of(60, 102, 180), new Structures.Block("ae2_gvt:large_gravity_factory", Face.SOUTH, Structures.Half.WHOLE));
        Multiblocks.game().place(world, Pos.of(300, 150, 300), new Structures.Block("ae2_gvt:twin_star_hub", Face.SOUTH, Structures.Half.WHOLE));
    }

    private static Player sneaking(Player real) {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (self, method, with) -> {
            if (method.getName().equals("isSneaking"))
                return true;
            if (method.getName().equals("inHand"))
                return null;
            if (method.getName().equals("looks"))
                return Face.NORTH;
            try {
                return method.invoke(real, with);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        });
    }

    static void show(World world, Player player, Pos controller) {
        System.out.println("look: shown " + Projection.asked(sneaking(player), world, controller));
    }

    static void page(Player player) {
        new Builder().usedInAir(sneaking(player), new Tool.Held() {
            private Data data = new Data().putInt("modes", 4);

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
        });
    }
}
