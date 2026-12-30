package com.lumina.ae2_gvt.material;

import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Life;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Tool;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

/** Makes a budding paradox of a fluix block that has a black hole on one side and a white hole on the opposite one. */
final class Seed implements Tool {
    private static final String BLACK = Materials.full("black_hole"), WHITE = Materials.full("white_hole");

    @Override
    public boolean usedOn(Player player, Held held, World world, Click click) {
        Structures blocks = Multiblocks.game();
        if (!Budding.FLUIX.equals(id(blocks, world, click.pos())))
            return false;
        if (!isBetweenHoles(blocks, world, click.pos())) {
            player.hint(Text.of("message.ae2_gvt.paradox_seed.needs_holes"));
            return true;
        }
        if (blocks.place(world, click.pos(), new Structures.Block(Materials.full(Budding.ALMOST_FLAWLESS.id()), null, Structures.Half.WHOLE))) {
            world.life().sound(click.pos(), Life.Sound.RESONATE, 1, 1);
            held.useUp();
        }
        return true;
    }

    private static String id(Structures blocks, World world, Pos pos) {
        Structures.Block there = blocks.at(world, pos);
        return there == null ? "" : there.id();
    }

    private static boolean isBetweenHoles(Structures blocks, World world, Pos pos) {
        int[][] ways = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
        for (int[] d : ways) {
            String a = id(blocks, world, pos.offset(d[0], d[1], d[2])), b = id(blocks, world, pos.offset(-d[0], -d[1], -d[2]));
            if (a.equals(BLACK) && b.equals(WHITE) || a.equals(WHITE) && b.equals(BLACK))
                return true;
        }
        return false;
    }
}
