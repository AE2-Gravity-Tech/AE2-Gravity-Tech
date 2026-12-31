package com.lumina.ae2_gvt.building;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.port.World;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Instance;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.Placement;
import com.lumina.lmb.core.Transform;
import com.lumina.lmb.world.Multiblocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * What a builder started: a batch of blocks a tick, from the controller outwards, or towards it when a structure is taken down, until all is done. Each block
 * counts as put or taken by the player, so whoever protects land may refuse it. What is in the way is never broken, only told.
 */
final class Building {
    private static final int BATCH = 512, AT_LEAST = 16, TOLD = 3;
    /** A batch that takes longer goes on in the next tick. */
    private static final long TICK_NANOS = 25_000_000L;
    private static final String SAYS = "gui.ae2_gvt.builder.";
    private static final Map<UUID, Building> JOBS = new HashMap<>();

    /** @param block null: what is there is taken away */
    private record Step(Pos pos, @Nullable Block block) {
    }

    private final Player player;
    private final World world;
    private final boolean free;
    private final Supplier<@Nullable Network> network;
    private final boolean isLinked;
    private final List<Step> steps;
    private int next, placed, removed, refused, noRoom;
    private boolean told;
    private final List<Pos> inTheWay = new ArrayList<>();
    private final Map<Key, Integer> missing = new LinkedHashMap<>();
    /** Not looked for again in this tick. */
    private final Set<Key> gone = new HashSet<>();

    private Building(Player player, World world, Supplier<@Nullable Network> network, boolean isLinked, List<Step> steps) {
        this.player = player;
        this.world = world;
        this.free = player.isCreative();
        this.network = network;
        this.isLinked = isLinked;
        this.steps = steps;
    }

    /** What the structures are looked at with: one for each world. */
    static void start(Structures structures) {
        structures.watch("building", (world, dirty) -> new Ticks(world));
    }

    /** @param face of the controller that was clicked: what may lie either way reaches away from the player */
    static void begin(Player player, World world, Pos controller, Face face, int modes, Supplier<@Nullable Network> network, boolean isLinked) {
        Instance<Block> structure = Multiblocks.at(world, controller);
        if (structure == null) {
            player.hint(Text.of(SAYS + "not_controller"));
            return;
        }
        JOBS.remove(player.id());
        boolean down = (modes & Builder.DOWN) != 0, noPorts = (modes & Builder.NO_PORTS) != 0;
        Definition<Block> definition = structure.definition();
        Placement<Block> placement = down || structure.state() != Instance.State.PENDING ? structure.placement() : null;
        if (placement == null)
            placement = Multiblocks.likeliest(world, structure, face.opposite());
        if (!down && (modes & Builder.MIRROR) != 0 && structure.state() == Instance.State.PENDING) {
            Transform mirrored = Transform.MIRROR_X.then(placement.transform());
            if (!definition.transforms().contains(mirrored)) {
                player.tell(Text.of(SAYS + "cannot_mirror"));
                return;
            }
            placement = new Placement<>(definition, placement.field(), mirrored, structure.anchor(), placement.params());
        }
        Structures game = Multiblocks.game();
        List<Step> steps = new ArrayList<>();
        List<Pos> inTheWay = new ArrayList<>();
        // what it cannot do without goes into the first places that take it
        Map<String, Integer> wanted = new HashMap<>();
        if (!noPorts) {
            Map<String, String> countsAs = new HashMap<>();
            definition.limits().forEach(limit -> {
                wanted.put(limit.kind(), limit.min());
                limit.kinds().forEach(kind -> countsAs.putIfAbsent(kind, limit.kind()));
            });
            placement.forEachCell((at, role) -> {
                Block there = game.at(world, new Pos(at));
                Match match = there == null ? null : role.matcher().test(there);
                if (match != null)
                    wanted.computeIfPresent(countsAs.getOrDefault(match.kind(), match.kind()), (kind, n) -> n - 1);
            });
        }
        placement.forEachCell((at, role) -> {
            Pos pos = new Pos(at);
            Block there = game.at(world, pos);
            if (there == null)
                return;     // not loaded
            Match match = role.matcher().test(there);
            if (down) {
                // the controller stays: a build starts from it again
                if (at != structure.anchor() && match != null && !there.id().equals(Block.AIR.id()) && !(noPorts && definition.isHatch(match)))
                    steps.add(new Step(pos, null));
                return;
            }
            if (match != null)
                return;
            Block block = Choices.wanted(role, wanted);
            if (block == null)
                block = Choices.plain(definition, role, noPorts);
            if (block == null)
                return;
            if (game.isOpen(world, pos))
                steps.add(new Step(pos, block));
            else
                inTheWay.add(pos);
        });
        Comparator<Step> near = Comparator.comparingDouble(step -> step.pos.distSqr(controller));
        steps.sort(down ? near.reversed() : near);
        Building job = new Building(player, world, network, isLinked, steps);
        job.inTheWay.addAll(inTheWay);
        JOBS.put(player.id(), job);
        player.hint(Text.of(SAYS + (down ? "started_down" : "started"), steps.size()));
    }

    static void stop(Player player) {
        Building job = JOBS.remove(player.id());
        if (job != null) {
            player.tell(Text.of(SAYS + "stopped"));
            job.report();
        }
    }

    private void run() {
        Network from = free ? null : network.get();
        if (!free && isLinked && from == null && !told) {
            told = true;
            player.tell(Text.of(SAYS + "link_unreachable"));
        }
        long until = System.nanoTime() + TICK_NANOS;
        gone.clear();
        int before = placed + removed;
        for (int done = 0; next < steps.size() && placed + removed - before < BATCH && (done < AT_LEAST || System.nanoTime() - until < 0); done++) {
            Step step = steps.get(next++);
            if (!world.isLoaded(step.pos))
                continue;
            if (step.block == null)
                take(step.pos, from);
            else
                put(step, from);
        }
    }

    private void put(Step step, @Nullable Network from) {
        Structures game = Multiblocks.game();
        if (!game.isOpen(world, step.pos)) {
            inTheWay.add(step.pos);
            return;
        }
        Key item = game.item(step.block.id());
        if (!free) {
            if (item == null || gone.contains(item) || player.fetch(item, 1) < 1 && (from == null || from.storage().extract(item, 1, false) < 1)) {
                if (item != null) {
                    gone.add(item);
                    missing.merge(item, 1, Integer::sum);
                }
                return;
            }
        }
        if (player.build(step.pos, step.block))
            placed++;
        else {
            refused++;
            if (!free)
                back(item, from);
        }
    }

    private void take(Pos pos, @Nullable Network from) {
        Structures game = Multiblocks.game();
        Block there = game.at(world, pos);
        if (there == null || there.id().equals(Block.AIR.id()))
            return;
        if (!player.mayTake(pos)) {
            refused++;
            return;
        }
        Key item = game.item(there.id());
        if (!free && item != null && !back(item, from)) {
            noRoom++;
            return;
        }
        // what is in it falls out, as when it is broken by hand
        game.place(world, pos, Block.AIR);
        removed++;
    }

    /** Into the network, else into the player's slots, so that a large one does not flood them. */
    private boolean back(Key item, @Nullable Network to) {
        return to != null && to.storage().insert(item, 1, false) > 0 || player.store(item, 1) > 0;
    }

    private void report() {
        player.tell(Text.of(SAYS + "done", placed, removed));
        if (!inTheWay.isEmpty()) {
            StringBuilder where = new StringBuilder();
            for (int i = 0; i < Math.min(TOLD, inTheWay.size()); i++)
                where.append(i == 0 ? "" : ", ").append(inTheWay.get(i).toShortString());
            player.tell(Text.of(SAYS + "in_the_way", inTheWay.size(), where.toString()));
        }
        if (refused > 0)
            player.tell(Text.of(SAYS + "refused", refused));
        if (noRoom > 0)
            player.tell(Text.of(SAYS + "no_room", noRoom));
        if (!missing.isEmpty()) {
            player.tell(Text.of(SAYS + "missing"));
            missing.forEach((item, count) -> player.tell(Text.of("  %s ×%s", item, count)));
        }
    }

    /** Runs the jobs of the players in one world. */
    private record Ticks(World world) implements Structures.Watcher {
        @Override
        public void tick() {
            if (JOBS.isEmpty())
                return;
            for (Building job : new ArrayList<>(JOBS.values())) {
                if (!job.world.equals(world))
                    continue;
                if (!job.player.isHere(world)) {
                    JOBS.remove(job.player.id());
                    continue;
                }
                job.run();
                if (job.next >= job.steps.size()) {
                    JOBS.remove(job.player.id());
                    job.report();
                }
            }
        }

        @Override
        public void closed() {
            JOBS.values().removeIf(job -> job.world.equals(world));
        }

        @Override
        public void load(Data saved) {
        }

        @Override
        public void save(Data out) {
        }

        @Override
        public void changed(Pos pos, Block now) {
        }

        @Override
        public void loaded(int chunkX, int chunkZ) {
        }
    }
}
