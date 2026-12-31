package com.lumina.ae2_gvt.quantum;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Platform;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.ControllerSpec;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.port.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The quantum controllers: AE2's own, with a role and a frequency. On each frequency there may be one master; every slave on it joins its network, from any distance and
 * any world, as long as both are loaded. A slave is no controller any more, or its network would have two: it is the other end of thick cables from the master, one for each side.
 */
public final class Quantum implements Structures.Watcher {
    static final String ID = "quantum_controller", RELAY = "quantum_controller_slave";
    static final int MOST_LETTERS = 32;
    private static final int LOOK_TICKS = 20;

    enum Role {
        OFF, MASTER, SLAVE
    }

    /** What its link does. */
    enum Link {
        NONE, MASTER, SLAVE, NO_MASTER, TWO_MASTERS, FAILED
    }

    /** One controller. */
    static final class One {
        final World world;
        final Pos pos;
        Role role = Role.OFF;
        String frequency = "";
        Link link = Link.NONE;
        int slaves;

        One(World world, Pos pos) {
            this.world = world;
            this.pos = pos;
        }
    }

    private static Platform platform;
    /** For each loaded world. */
    private static final Map<String, Quantum> WORLDS = new LinkedHashMap<>();
    private static boolean changed;
    private static long looked;

    private final World world;
    private final Runnable dirty;
    private final Map<Pos, One> here = new HashMap<>();

    private Quantum(World world, Runnable dirty) {
        this.world = world;
        this.dirty = dirty;
        WORLDS.put(world.name(), this);
    }

    public static void register(Registrar registrar) {
        registrar.controller(new ControllerSpec(ID, GravityTech.ID, Quantum::used));
        registrar.block(Hub.metal(RELAY).inNoTab().withWorkingLook().withMachine(Relay::new));
        registrar.page(QuantumDesk.PAGE);
    }

    public static void start(Platform with) {
        platform = with;
        with.structures().watch("quantum", Quantum::new);
    }

    static void used(Player player, World world, Pos pos) {
        player.open(QuantumDesk.PAGE, new QuantumDesk(world, pos));
    }

    /** Null when the block there is none of them. */
    static One at(World world, Pos pos) {
        Quantum of = WORLDS.get(world.name());
        return of == null || !of.isThere(pos) ? null : of.here.computeIfAbsent(pos, p -> new One(world, p));
    }

    private boolean isThere(Pos pos) {
        Structures.Block block = world.isLoaded(pos) ? platform.structures().at(world, pos) : null;
        return block != null && isOne(block);
    }

    private static boolean isOne(Structures.Block block) {
        return block.id().equals(GravityTech.ID + ":" + ID) || block.id().equals(GravityTech.ID + ":" + RELAY);
    }

    // ── what the player sets ──

    static void role(One one, Role role) {
        one.role = role;
        boolean relay = one.world.machine(one.pos) instanceof Relay;
        if (relay != (role == Role.SLAVE)) {
            platform.structures().erase(one.world, one.pos);
            platform.structures().place(one.world, one.pos, new Structures.Block(GravityTech.ID + ":" + (relay ? ID : RELAY), null, Structures.Half.WHOLE));
            // taken away for a moment, it was forgotten
            WORLDS.get(one.world.name()).here.put(one.pos, one);
        }
        settled(one);
    }

    static void frequency(One one, String name) {
        String clean = name.strip();
        one.frequency = clean.length() > MOST_LETTERS ? clean.substring(0, MOST_LETTERS) : clean;
        settled(one);
    }

    /** As the page does it. */
    public static void set(World world, Pos pos, String role, String frequency) {
        One one = at(world, pos);
        role(one, Role.valueOf(role.toUpperCase(java.util.Locale.ROOT)));
        frequency(one, frequency);
    }

    /** For tests and logs. */
    public static String about(World world, Pos pos) {
        One one = at(world, pos);
        return one == null ? "none" : one.role + " \"" + one.frequency + "\" " + one.link + " " + one.slaves + " " + world.channels(pos);
    }

    private static void settled(One one) {
        WORLDS.get(one.world.name()).dirty.run();
        changed = true;
    }

    /** The frequencies in use, by their names: how many masters and how many slaves. */
    static Map<String, int[]> frequencies() {
        Map<String, int[]> out = new TreeMap<>();
        for (Quantum each : WORLDS.values())
            for (One one : each.here.values())
                if (!one.frequency.isEmpty() && each.isThere(one.pos) && one.role != Role.OFF)
                    out.computeIfAbsent(one.frequency, f -> new int[2])[one.role == Role.MASTER ? 0 : 1]++;
        return out;
    }

    // ── the links ──

    private static void look() {
        Map<String, List<One>> all = new HashMap<>();
        for (Quantum each : WORLDS.values())
            for (One one : each.here.values()) {
                one.slaves = 0;
                if (one.role == Role.OFF || one.frequency.isEmpty() || !each.isThere(one.pos)) {
                    one.link = Link.NONE;
                    if (each.isThere(one.pos) && one.world.machine(one.pos) instanceof Relay relay)
                        relay.leave();
                } else
                    all.computeIfAbsent(one.frequency, f -> new ArrayList<>()).add(one);
            }
        for (List<One> group : all.values()) {
            List<One> masters = new ArrayList<>(group);
            masters.removeIf(one -> one.role != Role.MASTER);
            One master = masters.size() == 1 ? masters.get(0) : null;
            for (One one : group) {
                if (one.role == Role.MASTER) {
                    one.link = master != null ? Link.MASTER : Link.TWO_MASTERS;
                    continue;
                }
                if (!(one.world.machine(one.pos) instanceof Relay relay))
                    continue;
                if (master == null) {
                    relay.leave();
                    one.link = masters.isEmpty() ? Link.NO_MASTER : Link.TWO_MASTERS;
                } else {
                    one.link = relay.join(master) ? Link.SLAVE : Link.FAILED;
                    if (one.link == Link.SLAVE)
                        master.slaves++;
                }
            }
        }
    }

    @Override
    public void tick() {
        long now = world.getGameTime();
        // once for all worlds, whose clocks are one
        if (WORLDS.values().iterator().next() != this || !changed && Math.abs(now - looked) < LOOK_TICKS)
            return;
        looked = now;
        changed = false;
        look();
    }

    @Override
    public void changed(Pos pos, Structures.Block now) {
        if (!isOne(now) && here.remove(pos) != null) {
            dirty.run();
            changed = true;
        }
    }

    @Override
    public void load(Data saved) {
        for (Data each : saved.getList("controllers")) {
            One one = new One(world, new Pos(each.getLong("pos")));
            one.role = Role.values()[Math.floorMod(each.getInt("role"), Role.values().length)];
            one.frequency = each.getString("frequency");
            here.put(one.pos, one);
        }
    }

    @Override
    public void save(Data out) {
        DataList list = new DataList();
        for (One one : here.values())
            if (one.role != Role.OFF || !one.frequency.isEmpty())
                list.add(new Data().putLong("pos", one.pos.packed()).putInt("role", one.role.ordinal()).putString("frequency", one.frequency));
        out.put("controllers", list);
    }

    @Override
    public void loaded(int chunkX, int chunkZ) {
    }

    @Override
    public void closed() {
        WORLDS.remove(world.name(), this);
    }
}
