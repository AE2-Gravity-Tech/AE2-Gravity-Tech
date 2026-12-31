package com.lumina.check;

import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

import java.util.ArrayList;
import java.util.List;

/** Whether the mod's things lie in land as the game makes it: where newer games spread one black hole to each square of 32 chunks. Only with -Pland. */
final class LandCheck {
    private static final int SQUARE = 32, SPREAD = 24, SQUARES = 2;

    private LandCheck() {
    }

    /** All that was asked for is done. */
    static final class Done extends RuntimeException {
        Done(String said) {
            super(said);
        }
    }

    static String run(World world) {
        Structures blocks = Multiblocks.game();
        List<String> holes = new ArrayList<>();
        for (int square = 0; square < SQUARES; square++)
            for (int cx = 0; cx <= SPREAD + 1; cx++)
                for (int cz = 0; cz <= SPREAD + 1; cz++)
                    blocks.load(world, square * SQUARE + cx, cz);
        for (int square = 0; square < SQUARES; square++)
            for (int cx = 0; cx <= SPREAD; cx++)
                for (int cz = 0; cz <= SPREAD; cz++)
                    for (int in = 8; in <= 16; in += 8)     // the middle of a chunk, or of four
                        for (int y = blocks.lowest(world); y < blocks.highest(world); y++) {
                            Pos at = Pos.of((square * SQUARE + cx) * 16 + in, y, cz * 16 + in);
                            if (blocks.at(world, at).id().equals("ae2_gvt:black_hole"))
                                holes.add(at.toShortString() + " " + (world.machine(at) != null));
                        }
        if (holes.isEmpty() || holes.size() > SQUARES || holes.toString().contains("false"))
            throw new AssertionError("natural black holes: " + holes);
        return "land passed: " + holes;
    }
}
