package com.lumina.ae2_gvt.access;

import com.lumina.bridge.Face;
import com.lumina.bridge.Place;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.World;
import com.lumina.twinstar.api.IMachineAccess;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The machine access interface as a block: the hub works the machines that are linked to it from afar ({@link LinkTool}), each with settings of
 * its own. A linked block may also be a hatch of the machine before it in the list: an input, an output.
 */
public final class MachineAccess implements Machine, IMachineAccess {
    /** How far a linked machine may stand, in blocks, in the same dimension. */
    static final int RANGE = 64;
    static final int MOST_SUB_RANGE = 8, MOST_SLOT = 9999, MOST_GROUP = 16;
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(true, true, false);
    private static final int PULSE_TICKS = 2, MOST_PULSES = 4;
    private static final String SAID = "message.ae2_gvt.link_tool.";

    private final Site site;
    private final List<Linked> linked = new ArrayList<>();
    private @Nullable NetworkNode node;
    /** a setting changed for one machine goes to all of the same kind */
    private boolean together;
    /** the engine it has told of itself */
    private @Nullable NetworkEngine joined;

    MachineAccess(Site site) {
        this.site = site;
    }

    /** One block it is linked to, with its settings. */
    public final class Linked implements IMachineAccess {
        private final Pos pos;
        private final Face face;
        private @Nullable Key also;
        private BlockMode blockMode = BlockMode.NONE;
        private InsertMode insertMode = InsertMode.DEFAULT;
        private PortRole role = PortRole.MACHINE;
        private int group, slot, subRange = 3;
        private boolean pulse;
        private int pulses;
        private long pulseAt;

        private Linked(Pos pos, Face face) {
            this.pos = pos;
            this.face = face;
        }

        /** What it is: a machine, or a hatch of the machine before it. */
        public PortRole role() {
            return role;
        }

        public void role(PortRole role) {
            this.role = role;
            site.changed();
        }

        /** An input hatch's number, which a pattern's slot names; 0: by its place among the machine's hatches of the kind. */
        public void slot(int slot) {
            this.slot = Math.max(0, Math.min(MOST_SLOT, slot));
            site.changed();
        }

        int slot() {
            return slot;
        }

        boolean isPulse() {
            return pulse;
        }

        /** A machine it also stands for: another tier, a structure's port. */
        public void also(@Nullable Key machine) {
            also = machine;
            site.changed();
        }

        public void blockMode(BlockMode mode) {
            blockMode = mode;
            site.changed();
        }

        public void insertMode(InsertMode mode) {
            insertMode = mode;
            site.changed();
        }

        public void group(int group) {
            this.group = Math.max(0, Math.min(MOST_GROUP, group));
            site.changed();
        }

        public void subRange(int blocks) {
            subRange = Math.max(1, Math.min(MOST_SUB_RANGE, blocks));
            site.changed();
        }

        /** A redstone pulse into the machine once a run's materials are all in. */
        public void pulse(boolean on) {
            pulse = on;
            site.changed();
        }

        // ── as the engine sees it ──

        @Override
        public @Nullable Key getMachine() {
            return also;
        }

        @Override
        public boolean isBlocking() {
            return blockMode != BlockMode.NONE;
        }

        @Override
        public BlockMode getBlockMode() {
            return blockMode;
        }

        @Override
        public InsertMode getInsertMode() {
            return insertMode;
        }

        @Override
        public int getGroup() {
            return group;
        }

        @Override
        public int getSubRange() {
            return subRange;
        }

        @Override
        public @Nullable World getMachineWorld() {
            return isNear(pos) && site.world().isLoaded(pos) ? site.world() : null;
        }

        @Override
        public Pos getMachinePos() {
            return pos;
        }

        @Override
        public Face getMachineFace() {
            return face;
        }

        @Override
        public boolean isAccessActive() {
            return MachineAccess.this.isAccessActive();
        }

        @Override
        public Place interfacePlace() {
            return MachineAccess.this.interfacePlace();
        }

        @Override
        public List<Port> ports() {
            return hatches(this);
        }

        /** The hub asks again while materials are left, so a few at most wait. */
        @Override
        public void onRunFed() {
            if (pulse)
                pulses = Math.min(pulses + 1, MOST_PULSES);
        }

        /** On and off as long, so that the machine sees each. */
        private void sendPulse() {
            long now = site.world().getGameTime();
            if (pulses == 0 || now < pulseAt || getMachineWorld() == null)
                return;
            pulses--;
            pulseAt = now + 2 * PULSE_TICKS;
            site.world().actions().signal(pos, 15, PULSE_TICKS);
        }

        private Data save() {
            Data out = new Data().putInt("x", pos.x()).putInt("y", pos.y()).putInt("z", pos.z()).putInt("face", face.ordinal())
                    .putString("blockMode", blockMode.name()).putString("insertMode", insertMode.name()).putString("role", role.name())
                    .putInt("group", group).putInt("slot", slot).putInt("subRange", subRange).putBoolean("redstonePulse", pulse);
            if (also != null)
                out.put("machine", Access.items.write(also));
            return out;
        }
    }

    private static <E extends Enum<E>> E named(E[] all, String name) {
        for (E each : all)
            if (each.name().equals(name))
                return each;
        return all[0];
    }

    private Linked read(Data in) {
        Linked l = new Linked(Pos.of(in.getInt("x"), in.getInt("y"), in.getInt("z")), Face.values()[Math.floorMod(in.getInt("face"), 6)]);
        l.blockMode = named(BlockMode.values(), in.getString("blockMode"));
        l.insertMode = named(InsertMode.values(), in.getString("insertMode"));
        l.role = named(PortRole.values(), in.getString("role"));
        l.group = in.getInt("group");
        l.slot = in.getInt("slot");
        l.subRange = Math.max(1, Math.min(MOST_SUB_RANGE, in.getInt("subRange")));
        l.pulse = in.getBoolean("redstonePulse");
        l.also = in.contains("machine") ? Access.items.read(in.getData("machine")) : null;
        return l;
    }

    // ── its machines ──

    /** In the order they were linked. */
    public List<Linked> linked() {
        return List.copyOf(linked);
    }

    /** The blocks after a machine up to the next one, an input numbered by what is set or by its place among those of its kind. */
    private List<Port> hatches(Linked machine) {
        List<Port> out = new ArrayList<>();
        int items = 0, fluids = 0;
        for (Linked l : linked.subList(linked.indexOf(machine) + 1, linked.size())) {
            if (l.role == PortRole.MACHINE)
                break;
            int number = l.role == PortRole.ITEM_IN ? l.slot > 0 ? l.slot : ++items : l.role == PortRole.FLUID_IN ? l.slot > 0 ? l.slot : ++fluids : 0;
            out.add(new Port(l.pos, l.role, number));
        }
        return out;
    }

    /** The number an input hatch goes by; 0 for anything else, and for one no machine stands before. */
    int number(Linked hatch) {
        Linked machine = null;
        for (Linked l : linked) {
            if (l.role == PortRole.MACHINE)
                machine = l;
            if (l == hatch)
                break;
        }
        if (machine == null)
            return 0;
        for (Port port : hatches(machine))
            if (port.pos().equals(hatch.pos))
                return port.slot();
        return 0;
    }

    /** The block that stands there, as its item; null for none, and while its chunk is not loaded. */
    @Nullable Key kind(Linked l) {
        return l.getMachineWorld() == null ? null : site.world().blockItem(l.pos);
    }

    /** All machines of the same kind, the one asked for with them. */
    List<Linked> same(Linked as) {
        String kind = as.getMachineWorld() == null ? null : site.world().blockVariety(as.pos);
        List<Linked> out = new ArrayList<>();
        for (Linked l : linked)
            if (l == as || kind != null && l.role == PortRole.MACHINE && as.role == PortRole.MACHINE && l.getMachineWorld() != null
                    && kind.equals(site.world().blockVariety(l.pos)))
                out.add(l);
        return out;
    }

    /** With each machine the hatches after it. */
    List<Linked> withHatches(List<Linked> some) {
        List<Linked> out = new ArrayList<>();
        boolean goes = false;
        for (Linked l : linked) {
            if (l.role == PortRole.MACHINE)
                goes = some.contains(l);
            if (goes || some.contains(l))
                out.add(l);
        }
        return out;
    }

    /** Lets go of them and of their hatches; returns how many that were. */
    int remove(List<Linked> some) {
        List<Linked> gone = withHatches(some);
        linked.removeAll(gone);
        site.changed();
        return gone.size();
    }

    boolean isTogether() {
        return together;
    }

    void together(boolean on) {
        together = on;
        site.changed();
    }

    long now() {
        return site.world().getGameTime();
    }

    NetworkEngine.MachineView look(Linked l) {
        return joined == null ? new NetworkEngine.MachineView(NetworkEngine.MachineView.State.INACTIVE, null, 0, 0, 0) : joined.look(l);
    }

    @Override
    public boolean used(Player player, Face face) {
        player.open(AccessPanel.SCREEN, site);
        return true;
    }

    private boolean isNear(Pos pos) {
        return pos.distSqr(site.pos()) <= (double) RANGE * RANGE;
    }

    /** Links the block, or lets go of it when it is linked already; returns what to tell the player. */
    public Text toggle(World world, Pos pos, Face face) {
        if (!world.equals(site.world()))
            return Text.of(SAID + "other_dimension");
        if (!isNear(pos))
            return Text.of(SAID + "too_far", RANGE);
        boolean had = linked.removeIf(l -> l.pos.equals(pos));
        if (!had)
            linked.add(new Linked(pos, face));
        site.changed();
        return Text.of(SAID + (had ? "removed" : "added"), pos.x(), pos.y(), pos.z(), linked.size());
    }

    // ── in the network ──

    @Override
    public void started() {
        node = site.node(NODE);
    }

    @Override
    public void stopped() {
        join(null);
        node = null;
    }

    @Override
    public int every() {
        return 1;
    }

    /** Networks come and go as cables do: the engine of the one it is in now is told. */
    @Override
    public void tick() {
        join(node != null && node.service() instanceof NetworkEngine engine ? engine : null);
        for (Linked l : linked)
            l.sendPulse();
    }

    private void join(@Nullable NetworkEngine engine) {
        if (engine == joined)
            return;
        if (joined != null)
            joined.leave(this);
        if (engine != null)
            engine.join(this);
        joined = engine;
    }

    @Override
    public void load(Data saved) {
        linked.clear();
        together = saved.getBoolean("editSame");
        for (Data each : saved.getList("machines"))
            linked.add(read(each));
    }

    @Override
    public void save(Data out) {
        DataList all = new DataList();
        for (Linked l : linked)
            all.add(l.save());
        out.put("machines", all).putBoolean("editSame", together);
    }

    // ── as the engine sees it: only its machines ──

    @Override
    public List<IMachineAccess> accessPoints() {
        List<IMachineAccess> out = new ArrayList<>();
        for (Linked l : linked)
            if (l.role == PortRole.MACHINE)
                out.add(l);
        return out;
    }

    @Override
    public boolean isAccessActive() {
        return node != null && node.isActive();
    }

    @Override
    public Place interfacePlace() {
        return site.world().place(site.pos());
    }

    @Override
    public @Nullable Key getMachine() {
        return null;
    }

    @Override
    public boolean isBlocking() {
        return false;
    }

    @Override
    public InsertMode getInsertMode() {
        return InsertMode.DEFAULT;
    }

    @Override
    public @Nullable World getMachineWorld() {
        return null;
    }

    @Override
    public Pos getMachinePos() {
        return site.pos();
    }

    @Override
    public Face getMachineFace() {
        return Face.UP;
    }
}
