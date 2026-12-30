package com.lumina.ae2_gvt.annihilation;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hole.Ripples;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Life;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * What annihilation TNT does: all within {@link #RADIUS} blocks is gone, bedrock too, from the middle outward over some seconds, since that is more
 * than a million blocks. Nothing falls out. The crater's wall turns to sky stone in patches. What lives in there is struck once as the blast reaches it,
 * and a shockwave hurts up to twice as far.
 */
public final class Blast {
    public static final int RADIUS = 64;
    /** How deep the patches of sky stone go. */
    private static final int WALL = 4;
    /** Blocks between two looks at the clock; ticks between two looks for what lives there. */
    private static final int CLOCK_EVERY = 256, LIFE_EVERY = 4;
    private static final float DEADLY = 1_000_000, SHOCKWAVE = 40;
    private static final String ROCK = "ae2:sky_stone_block";
    /** Offsets by their distance, rounded up: x, y, z in 8 bits each. */
    private static int[][] shells;

    private final World world;
    private final Pos centre;
    private final Simplex patches;
    private final Set<UUID> hit = new HashSet<>();
    private int radius, index, ticks;

    Blast(World world, Pos centre) {
        this.world = world;
        this.centre = centre;
        patches = new Simplex(centre.packed());
    }

    public static void register(Registrar registrar) {
        registrar.block(BlockSpec.of("annihilation_tnt", GravityTech.ID, BlockSpec.Material.STONE, 0, 0).withFuse(Blast::start));
        // two and a half million steps: beside the game while it starts, not in the first blast's tick
        Thread made = new Thread(Blast::shells, "annihilation-shells");
        made.setDaemon(true);
        made.start();
    }

    private static void start(World world, Pos centre) {
        Aftermath.of(world).blast(centre);
        world.life().sound(centre, Life.Sound.EXPLOSION, 32, 0.5f);
        Ripples.burst(world, centre, RADIUS * 5 / 2);
    }

    private static synchronized int[][] shells() {
        if (shells != null)
            return shells;
        int reach = RADIUS + WALL;
        int[] sizes = new int[reach + 1];
        int[][] built = new int[reach + 1][];
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i <= reach && pass == 1; i++) {
                built[i] = new int[sizes[i]];
                sizes[i] = 0;
            }
            for (int x = -reach; x <= reach; x++)
                for (int y = -reach; y <= reach; y++)
                    for (int z = -reach; z <= reach; z++) {
                        int r = (int) Math.ceil(Math.sqrt(x * x + y * y + z * z));
                        if (r > reach)
                            continue;
                        if (pass == 1)
                            built[r][sizes[r]] = x + 128 << 16 | y + 128 << 8 | z + 128;
                        sizes[r]++;
                    }
        }
        return shells = built;
    }

    Pos centre() {
        return centre;
    }

    /** Goes on until then; true when it is over. */
    boolean step(long deadline) {
        int[][] all = shells();
        Structures blocks = Multiblocks.game();
        int lowest = blocks.lowest(world), highest = blocks.highest(world), looked = 0;
        boolean late = false;
        while (!late && radius < all.length) {
            int[] shell = all[radius];
            for (; index < shell.length; index++) {
                if (++looked % CLOCK_EVERY == 0 && System.nanoTime() >= deadline) {
                    late = true;
                    break;
                }
                int o = shell[index];
                Pos at = centre.offset((o >> 16 & 255) - 128, (o >> 8 & 255) - 128, (o & 255) - 128);
                int y = centre.y() + (o >> 8 & 255) - 128;
                if (y >= lowest && y < highest)
                    block(blocks, at, radius - RADIUS);
            }
            if (!late) {
                radius++;
                index = 0;
            }
        }
        if (ticks++ % LIFE_EVERY == 0 || radius >= all.length)
            life(Math.min(radius, RADIUS));
        return radius >= all.length;
    }

    /** @param wall how deep in the wall; 0 or less inside */
    private void block(Structures blocks, Pos at, int wall) {
        if (wall > 0) {
            if (patches.at(at.x() / 6.0, at.y() / 6.0, at.z() / 6.0) > wall * 0.25 - 0.2 && blocks.isSolid(world, at))
                blocks.place(world, at, new Structures.Block(ROCK, null, Structures.Half.WHOLE));
            return;
        }
        String was = blocks.erase(world, at);
        if (was != null && was.startsWith(GravityTech.ID) && was.endsWith("_hole"))
            Ripples.burst(world, at, Ripples.HOLE_REACH);
    }

    private void life(int reached) {
        double x = centre.x() + 0.5, y = centre.y() + 0.5, z = centre.z() + 0.5, far = RADIUS * 2;
        for (Life.Being being : world.life().beings(x, y, z, far, far)) {
            double dx = being.x() - x, dy = being.y() - y, dz = being.z() - z, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (!being.isCreature()) {
                if (d <= reached && !being.isPlayer())
                    being.discard();
            } else if (d <= reached && hit.add(being.id())) {
                being.hurt(Life.Harm.ANNIHILATION, DEADLY);
                // one that shrugs it off is gone all the same; a player is left to the totem and to creative mode
                if (being.isAlive() && !being.isPlayer())
                    being.kill();
            } else if (d > RADIUS && d <= far && radius > RADIUS && hit.add(being.id())) {
                being.hurt(Life.Harm.EXPLOSION, SHOCKWAVE * (float) (1 - (d - RADIUS) / RADIUS));
            }
        }
    }

    Data save() {
        return new Data().putInt("x", centre.x()).putInt("y", centre.y()).putInt("z", centre.z()).putInt("radius", radius).putInt("index", index);
    }

    static Blast read(World world, Data in) {
        Blast blast = new Blast(world, Pos.of(in.getInt("x"), in.getInt("y"), in.getInt("z")));
        blast.radius = in.getInt("radius");
        blast.index = in.getInt("index");
        return blast;
    }
}
