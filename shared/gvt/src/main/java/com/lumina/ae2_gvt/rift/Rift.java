package com.lumina.ae2_gvt.rift;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.bridge.Platform;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Life;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;
import org.jetbrains.annotations.Nullable;

/**
 * The tear in space that an annihilation TNT leaves in its middle, for good and for both ways. Who walks into it comes to the shattered starfield, above the
 * same place, where a second tear is made the first time; that one leads back. There is a small landing of sky stone under each. Who came through has to
 * step out before going back.
 */
public final class Rift implements Machine {
    private static final String BLOCK = GravityTech.ID + ":space_rift", LANDING = "ae2:sky_stone_block";
    /** How high it hangs in the starfield; how far below it the landing is, and that to each side. */
    private static final int HANGS = 128, BELOW = 4, LANDS = 2;
    /** How far from its middle it catches. */
    private static final double WIDE = 1.2, TALL = 3.5;
    private static final int LIGHT = 12;
    private static Platform platform;

    private final Site site;
    private @Nullable String to;
    private @Nullable Pos at;

    private Rift(Site site) {
        this.site = site;
    }

    public static void register(Registrar registrar) {
        registrar.block(BlockSpec.of("space_rift", null, BlockSpec.Material.STONE, -1, 3_600_000).asGhost().withLight(LIGHT).withMachine(Rift::new));
        registrar.scene(RiftScene.SPEC);
        registrar.world(Starfield.SPEC);
    }

    public static void start(Platform platform) {
        Rift.platform = platform;
    }

    /** Tears space there; the starfield itself is torn already. */
    public static void open(World world, Pos pos) {
        if (!world.name().equals(Starfield.NAME))
            place(world, pos, Starfield.NAME, null);
    }

    private static void place(World world, Pos pos, String to, @Nullable Pos at) {
        Structures blocks = Multiblocks.game();
        blocks.place(world, pos, new Structures.Block(BLOCK, null, Structures.Half.WHOLE));
        if (world.machine(pos) instanceof Rift rift)
            rift.link(to, at);
        for (int x = -LANDS; x <= LANDS; x++)
            for (int z = -LANDS; z <= LANDS; z++) {
                Pos under = pos.offset(x, -BELOW, z);
                blocks.load(world, under.x() >> 4, under.z() >> 4);
                if (blocks.isOpen(world, under))
                    blocks.place(world, under, new Structures.Block(LANDING, null, Structures.Half.WHOLE));
            }
    }

    private void link(String to, @Nullable Pos at) {
        this.to = to;
        this.at = at;
        site.changed();
    }

    @Override
    public int every() {
        return 1;
    }

    @Override
    public void tick() {
        if (to == null)
            return;
        for (Life.Being being : site.world().life().beings(site.pos().x() + 0.5, site.pos().y() + 0.5, site.pos().z() + 0.5, WIDE, TALL))
            if (being.isResting())
                being.rest();       // until it has stepped out
            else
                send(being);
    }

    private void send(Life.Being being) {
        World there = platform.world(to);
        if (there == null)
            return;
        Pos arrives = at != null ? at : Pos.of(site.pos().x(), HANGS, site.pos().z());
        Multiblocks.game().load(there, arrives.x() >> 4, arrives.z() >> 4);
        if (!(there.machine(arrives) instanceof Rift))
            place(there, arrives, site.world().name(), site.pos());
        if (at == null)
            link(to, arrives);
        being.go(there, arrives.x() + 0.5, arrives.y() - BELOW + 1, arrives.z() + 0.5);
    }

    @Override
    public void load(Data saved) {
        to = saved.contains("to") ? saved.getString("to") : null;
        at = saved.contains("x") ? Pos.of(saved.getInt("x"), saved.getInt("y"), saved.getInt("z")) : null;
    }

    @Override
    public void save(Data out) {
        if (to != null)
            out.putString("to", to);
        if (at != null)
            out.putInt("x", at.x()).putInt("y", at.y()).putInt("z", at.z());
    }
}
