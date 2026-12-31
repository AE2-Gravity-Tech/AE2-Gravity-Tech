package com.lumina.ae2_gvt.hole;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.graviton.Collector;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.material.Buds;
import com.lumina.ae2_gvt.material.Materials;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Life;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.IntUnaryOperator;

/**
 * A black or white hole. It swallows each item that touches it, one nutrient for each; crystals grow on its sides as on AE2's budding quartz, but only
 * while it has nutrients, a step for each, and it never decays. What it turns into something else ({@link HoleRecipes}) it does not eat: that lies on
 * it then, or goes back to the pipe or pattern provider that put it in. Only an explosion destroys it, and leaves chaos matter.
 */
public final class Hole implements Machine {
    /** In sixteenths: how far from its place's edge it begins. It is 0.35 blocks from its middle to there. */
    private static final int MARGIN = 2;
    /** What touches it; a little more than itself, for what lies on it. */
    public static final double RADIUS = 0.35;
    static final double TOUCH = RADIUS + 0.05;
    /** Gravitons it lets go, a white one antigravitons: for each step a crystal on it grows, and when it is blown up. */
    public static final int FOR_A_STEP = 16, WHEN_BLOWN = 128;
    /** One in so many random ticks. */

    private final Site site;
    private final boolean white;
    private long nutrients;
    private final HoleOutput output;
    /** the side the last came in by */
    private @Nullable Face fedFrom;
    /** by side, the last for none */
    private final ItemSlots[] doors = new ItemSlots[7];

    private Hole(Site site, boolean white) {
        this.site = site;
        this.white = white;
        output = new HoleOutput(site::changed);
    }

    public static void register(Registrar registrar) {
        registrar.block(spec("black_hole", false));
        registrar.block(spec("white_hole", true));
        registrar.explosions(Collapses::exploded);
        registrar.scene(HoleScene.SPEC);
        com.lumina.bridge.look.Stills.ALL.put("black_hole", to -> HoleStill.draw(to, (float) RADIUS, false));
        com.lumina.bridge.look.Stills.ALL.put("white_hole", to -> HoleStill.draw(to, (float) RADIUS, true));
        registrar.natural(Crater.SPEC);
    }

    private static BlockSpec spec(String id, boolean white) {
        return BlockSpec.of(id, GravityTech.ID, BlockSpec.Material.STONE, -1, 0).asCore(MARGIN).withMachine(site -> new Hole(site, white))
                .giving(new BlockSpec.Loot(Materials.full("chaos_matter"), false, false)).growing((world, pos, below) -> grow(world, pos, below, white))
                .whenBlown((world, pos) -> {
                    Ripples.burst(world, pos);
                    Collector.release(world, pos, white, Settings.HOLE_BLAST_GRAVITONS.number());
                });
    }

    private static void grow(World world, Pos pos, IntUnaryOperator below, boolean white) {
        if (below.applyAsInt(Settings.HOLE_GROWTH_ODDS.number()) != 0 || !(world.machine(pos) instanceof Hole hole) || hole.nutrients <= 0)
            return;
        if (Buds.grow(world, pos, Face.values()[below.applyAsInt(6)], white ? "antigravity" : "gravity")) {
            hole.nutrients--;
            hole.site.changed();
            Collector.release(world, pos, white, Settings.HOLE_STAGE_GRAVITONS.number());
        }
    }

    @Override
    public java.util.List<com.lumina.bridge.content.Text> about() {
        return java.util.List.of(com.lumina.bridge.content.Text.of("ae2_gvt.tooltip.hole.nutrients", nutrients));
    }

    public long nutrients() {
        return nutrients;
    }

    private HoleRecipes.@Nullable Conversion conversion(Key of) {
        for (HoleRecipes.Conversion each : HoleRecipes.conversions())
            if ((white ? each.white() : each.black()) && each.from().is(of))
                return each;
        return null;
    }

    private boolean isMadeHere(Key key) {
        for (HoleRecipes.Conversion each : HoleRecipes.conversions())
            if ((white ? each.white() : each.black()) && each.to().key().equals(key))
                return true;
        return false;
    }

    // ── what falls in ──

    @Override
    public int every() {
        return 1;
    }

    @Override
    public void tick() {
        World world = site.world();
        if (fedFrom != null && !output.isEmpty())
            output.pushInto(world.storage(), site.pos().relative(fedFrom, 1), Collections.singletonList(fedFrom.opposite()));
        double x = site.pos().x() + 0.5, y = site.pos().y() + 0.5, z = site.pos().z() + 0.5;
        List<Life.Lying> touching = world.life().lying(x, y, z, TOUCH);
        for (Life.Lying item : touching) {
            Key key = item.key();
            int count = item.count();
            if (isMadeHere(key))
                continue;       // it lies there until it is taken
            HoleRecipes.Conversion turned = conversion(key);
            if (turned != null) {
                item.take(count);
                world.life().drop(x, y + TOUCH + 0.05, z, turned.to().key(), (long) turned.to().count() * count, 0.1);
            } else if (!world.hasTag(key, Materials.full("hole_blacklist"))) {
                item.take(count);
                nutrients += count;
                site.changed();
            }
        }
    }

    /** What a pipe or a pattern provider sees: the first takes what is turned into something, the others hold that. No food: a storage bus would feed it all there is. */
    @Override
    public ItemSlots slots(@Nullable Face side) {
        int at = side == null ? 6 : side.ordinal();
        if (doors[at] == null)
            doors[at] = door(side);
        return doors[at];
    }

    private ItemSlots door(@Nullable Face side) {
        return new ItemSlots() {
            @Override
            public int size() {
                return 1 + HoleOutput.KINDS;
            }

            @Override
            public @Nullable Key key(int slot) {
                return output.key(slot - 1);
            }

            @Override
            public int count(int slot) {
                return output.count(slot - 1);
            }

            @Override
            public int limit(int slot) {
                return Integer.MAX_VALUE;
            }

            @Override
            public boolean accepts(int slot) {
                return slot > 0;
            }

            @Override
            public boolean takes(int slot, Key key) {
                return slot == 0 && conversion(key) != null;
            }

            @Override
            public int insert(int slot, Key key, int amount, boolean simulate) {
                HoleRecipes.Conversion turned = slot != 0 || amount <= 0 ? null : conversion(key);
                if (turned == null || !output.fits(turned.to().key()))
                    return 0;
                if (!simulate) {
                    output.add(turned.to().key(), (long) turned.to().count() * amount);
                    fedFrom = side;
                }
                return amount;
            }

            @Override
            public int insert(Key key, int amount, boolean simulate) {
                return insert(0, key, amount, simulate);
            }

            @Override
            public int extract(int slot, int amount, boolean simulate) {
                return output.extract(slot - 1, amount, simulate);
            }

            @Override
            public Object source() {
                return Hole.this;
            }
        };
    }

    // ── saving ──

    @Override
    public void load(Data saved) {
        nutrients = saved.getLong("nutrients");
        output.load(saved.getList("output"));
        fedFrom = saved.contains("fedFrom") ? Face.values()[Math.floorMod(saved.getInt("fedFrom"), 6)] : null;
    }

    @Override
    public void save(Data out) {
        out.putLong("nutrients", nutrients).put("output", output.save());
        if (fedFrom != null)
            out.putInt("fedFrom", fedFrom.ordinal());
    }

    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        output.takeAll(drops);
    }
}
