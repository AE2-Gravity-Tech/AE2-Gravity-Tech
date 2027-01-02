package com.lumina.lmb.world;

import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.port.World;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Engine;
import com.lumina.lmb.core.Instance;
import com.lumina.lmb.core.Placement;
import com.lumina.lmb.core.Problem;
import com.lumina.lmb.core.Record;
import com.lumina.lmb.core.StructureListener;
import com.lumina.lmb.core.WorldView;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The structures of every world: the core's engine for each, fed by the bridge. Only placements are saved, never cells. */
public final class Multiblocks {
    private static final Map<String, Definition<Block>> DEFINITIONS = new LinkedHashMap<>();
    private static final Map<World, Level> LEVELS = new HashMap<>();
    private static final Map<String, Map<String, String>> STANDS_FOR = new LinkedHashMap<>();
    private static Structures game;

    private Multiblocks() {
    }

    /** Once, while the game starts. */
    public static void start(Structures structures) {
        game = structures;
        structures.looks(new Seen(DEFINITIONS, STANDS_FOR));
        structures.watch("lumina_multiblock", Level::new);
    }

    public static Structures game() {
        return game;
    }

    /**
     * While the game starts, before a world is there.
     *
     * @param standsFor by role: the block whose look all have there while it is formed, for roles that take more than one; "" for those not to be seen then
     */
    public static void register(Definition<Block> definition, Map<String, String> standsFor) {
        DEFINITIONS.put(definition.id(), definition);
        STANDS_FOR.put(definition.id(), standsFor);
    }

    /** All kinds there are. */
    public static Collection<Definition<Block>> definitions() {
        return DEFINITIONS.values();
    }

    /** The structure whose controller is at {@code pos}; null when there is none. */
    public static @Nullable Instance<Block> at(World world, Pos pos) {
        Level level = LEVELS.get(world);
        return level == null ? null : level.engine.at(pos.packed());
    }

    /**
     * How a structure that is not there yet would most likely stand: what is closest to being complete; of those the one that reaches furthest that way, and then
     * the one whose controller is nearest its middle, since that may be anywhere in a wall.
     */
    public static Placement<Block> likeliest(World world, Instance<Block> structure, com.lumina.bridge.Face away) {
        List<Engine.Candidate<Block>> all = LEVELS.get(world).engine.candidates(structure);
        Pos anchor = new Pos(structure.anchor());
        Placement<Block> best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (Engine.Candidate<Block> each : all) {
            if (each.wrong() != all.get(0).wrong())
                break;
            int[] b = each.placement().bounds();
            double x = (b[0] + b[3]) / 2.0 - anchor.x(), y = (b[1] + b[4]) / 2.0 - anchor.y(), z = (b[2] + b[5]) / 2.0 - anchor.z();
            double score = x * away.dx + y * away.dy + z * away.dz - 0.001 * (x * x + y * y + z * z);
            if (score > most) {
                best = each.placement();
                most = score;
            }
        }
        return best;
    }

    /** All that have the block there as a part, formed or not. */
    public static List<Instance<Block>> owners(World world, Pos pos) {
        Level level = LEVELS.get(world);
        return level == null ? List.of() : level.engine.owners(pos.packed());
    }

    /** What is wrong with it, at most so many, for messages; empty when it is formed or there is none. */
    public static List<String> problems(World world, Pos pos, int most) {
        Instance<Block> structure = at(world, pos);
        List<String> out = new ArrayList<>();
        if (structure != null && !structure.isFormed())
            for (Problem p : LEVELS.get(world).engine.problems(structure, most))
                out.add(p.type() + " " + p.role() + " at " + com.lumina.lmb.core.Pos.str(p.pos()) + ": " + game.at(world, new Pos(p.pos())));
        return out;
    }

    /** The library's own view of a world, for those who work on it. */
    public static Engine<Block> engine(World world) {
        return LEVELS.get(world).engine;
    }

    /** All in a world, formed or not. */
    public static Collection<Instance<Block>> all(World world) {
        Level level = LEVELS.get(world);
        return level == null ? List.of() : level.engine.all();
    }

    /** The core packs positions as {@link Pos} does. */
    private static final class Level implements Structures.Watcher, WorldView<Block>, StructureListener<Block> {
        private final World world;
        private final Engine<Block> engine;

        Level(World world, Runnable dirty) {
            this.world = world;
            engine = new Engine<>(this, DEFINITIONS, dirty);
            engine.addObserver(this);
            LEVELS.put(world, this);
        }

        // ── what the core sees ──

        @Override
        public Block get(long pos) {
            return game.at(world, new Pos(pos));
        }

        @Override
        public boolean isLoaded(int chunkX, int chunkZ) {
            return game.isLoaded(world, chunkX, chunkZ);
        }

        /** No block of ours works for one structure alone yet. */
        @Override
        public boolean exclusive(long pos, Block block) {
            return false;
        }

        // ── what happens ──

        @Override
        public void changed(Pos pos, Block now) {
            engine.blockChanged(pos.packed(), now);
        }

        @Override
        public void loaded(int chunkX, int chunkZ) {
            engine.chunkLoaded(chunkX, chunkZ);
        }

        @Override
        public void tick() {
            engine.tick();
        }

        @Override
        public void closed() {
            LEVELS.remove(world);
        }

        // ── what players see of it ──

        @Override
        public Map<Pos, Data> shown() {
            Map<Pos, Data> out = new LinkedHashMap<>();
            for (Instance<Block> structure : engine.all())
                if (structure.isFormed())
                    out.put(new Pos(structure.anchor()), Seen.told(structure.placement()));
            return out;
        }

        @Override
        public void formed(Instance<Block> structure) {
            game.show(world, new Pos(structure.anchor()), Seen.told(structure.placement()));
        }

        @Override
        public void recovered(Instance<Block> structure) {
            formed(structure);
        }

        @Override
        public void damaged(Instance<Block> structure) {
            game.show(world, new Pos(structure.anchor()), null);
        }

        @Override
        public void removed(Instance<Block> structure) {
            damaged(structure);
        }

        // ── saving ──

        @Override
        public void save(Data out) {
            DataList list = new DataList();
            for (Record r : engine.save()) {
                Data vars = new Data();
                r.vars().forEach(vars::putString);
                list.add(new Data().putString("definition", r.definition()).putLong("anchor", r.anchor()).putString("state", r.state().name())
                        .putInt("transform", r.transform()).putIntArray("params", r.params()).putLong("fingerprint", r.fingerprint()).put("vars", vars));
            }
            out.put("structures", list);
        }

        @Override
        public void load(Data saved) {
            List<Record> records = new ArrayList<>();
            for (Data r : saved.getList("structures")) {
                Instance.State state = Instance.State.PENDING;
                for (Instance.State s : Instance.State.values())
                    if (s.name().equals(r.getString("state")))
                        state = s;
                Map<String, String> vars = new LinkedHashMap<>();
                Data in = r.getData("vars");
                for (String name : in.raw().keySet())
                    vars.put(name, in.getString(name));
                records.add(new Record(r.getString("definition"), r.getLong("anchor"), state, r.getInt("transform"), r.getIntArray("params"),
                        r.getLong("fingerprint"), vars));
            }
            engine.restore(records);
        }
    }
}
