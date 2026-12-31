package com.lumina.ae2_gvt.access;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.fusion.EnergyPort;
import com.lumina.ae2_gvt.storage.Fe;
import com.lumina.bridge.Face;
import com.lumina.bridge.Place;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.effect.Mark;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.Energy;
import com.lumina.bridge.port.FluidTanks;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.port.World;
import com.lumina.twinstar.api.IMachineAccess;
import com.lumina.twinstar.network.NetworkEngine;
import com.lumina.twinstar.network.Restock;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The machine access interface, as a block or on a cable: the hub works the machines that are linked to it from afar ({@link LinkTool}), each with
 * settings of its own; one on a cable with none linked, the block it sits on. A linked block may also be a hatch of the machine before it in the
 * list: an input, an output. Or it keeps a stock in its machines, as an ME interface does, and the hub leaves them alone. Either way what is
 * put into the interface goes to the jobs that wait for it, or into the network.
 */
public final class MachineAccess implements Machine, IMachineAccess {
    /** How far a linked machine may stand, in blocks, in the same dimension. */
    static final int MOST_SUB_RANGE = 8, MOST_SLOT = 9999, MOST_GROUP = 16;
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(true, true, false);
    /** Machines it keeps a stock in, at most. */
    static final int MOST_STOCKED = 9;
    /** Around the machine clicked with Ctrl. */
    private static final int PULSE_TICKS = 2, MOST_PULSES = 4, STOCK_TICKS = 10, IDLE_TICKS = 40, EVERY_FACE = 0x3F, MOST_PLANNING = 2, GLOW = 0x9ED1FF, SOUGHT = 0xFF9E1F, MOST_MARKED = 256;
    private static final String SAID = "message.ae2_gvt.link_tool.";

    private final Site site;
    private final List<Linked> linked = new ArrayList<>();
    /** The block it sits on, on a cable; null for a block. */
    private final @Nullable Linked own;
    private final Received received;
    /** ticks since a job last took what was put into it */
    private int idle;
    private boolean stocks;
    /** With it, what the machines and the network have too little of is made. */
    final CardSlot card;
    private final Map<Key, Restock> restocks = new LinkedHashMap<>();
    private @Nullable NetworkNode node;
    /** a setting changed for one machine goes to all of the same kind */
    private boolean together;
    /** the engine it has told of itself */
    private @Nullable NetworkEngine joined;

    MachineAccess(Site site) {
        this.site = site;
        received = new Received(site::changed);
        card = new CardSlot(site::changed);
        own = site.side() == null ? null : new Linked(site.pos().offset(site.side().dx, site.side().dy, site.side().dz), Face.values()[site.side().ordinal() ^ 1]);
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
        final Stock stock = new Stock();
        private boolean recover = true, recoverEnergy = true;
        /** the faces it takes from, by their number */
        private int from = EVERY_FACE;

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

        public void stock(int slot, @Nullable Key key, long amount) {
            stock.set(slot, key, amount);
            site.changed();
        }

        /** Takes back what the machine gives out, but for its stock. */
        void recover(boolean on) {
            recover = on;
            site.changed();
        }

        boolean recovers() {
            return recover;
        }

        void from(Face face, boolean on) {
            from = on ? from | 1 << face.ordinal() : from & ~(1 << face.ordinal());
            site.changed();
        }

        int from() {
            return from;
        }

        /** It gets as much FE as it takes, from what the network stores. */
        private void charge(Contents network) {
            World world = role == PortRole.OUTPUT || insertMode == InsertMode.OUTPUT ? null : getMachineWorld();
            Energy to = world == null ? null : world.storage().energy(pos, face);
            long wanted = to == null || !to.takes() ? 0 : to.insert(Integer.MAX_VALUE, true);
            long there = wanted <= 0 ? 0 : network.extract(Fe.key(), wanted, true);
            long taken = there <= 0 ? 0 : to.insert(there, false);
            if (taken > 0)
                network.extract(Fe.key(), taken, false);
        }

        /** The FE it gives out; not of one that takes some, too, as a battery does: it would be charged and drained again. */
        private void drain(World world, Contents network) {
            boolean both = insertMode == InsertMode.OUTPUT || world.machine(pos) instanceof EnergyPort;
            for (Face f : Face.values()) {
                Energy of = (from & 1 << f.ordinal()) == 0 ? null : world.storage().energy(pos, f);
                if (of == null || !of.gives() || of.takes() && !both)
                    continue;
                long offered = of.extract(Integer.MAX_VALUE, true), room = offered <= 0 ? 0 : network.insert(Fe.key(), offered, true);
                long taken = room <= 0 ? 0 : of.extract(room, false);
                if (taken > 0)
                    network.insert(Fe.key(), taken, false);
            }
        }

        /** Takes the machine's FE back, too. */
        void recoverEnergy(boolean on) {
            recoverEnergy = on;
            site.changed();
        }

        boolean recoversEnergy() {
            return recoverEnergy;
        }

        private void work(Contents network) {
            World world = getMachineWorld();
            if (world == null)
                return;
            if (recover) {
                List<Face> faces = new ArrayList<>();
                for (Face f : Face.values())
                    if ((from & 1 << f.ordinal()) != 0)
                        faces.add(f);
                java.util.Set<Key> keep = stock.keys();
                world.storage().empty(pos, faces, key -> !keep.contains(key), network);
                if (recoverEnergy)
                    drain(world, network);
            }
            if (role != PortRole.OUTPUT)
                stock.topUp(world.storage(), pos, face, network, (key, amount) -> com.lumina.twinstar.usage.Usage.used(this, key, amount, com.lumina.twinstar.usage.Usage.STOCK));
        }

        // ── as the engine sees it ──

        /** The interface has them once, whatever it is linked to: the first machine brings them. */
        @Override
        public void takeReceived(java.util.function.BiConsumer<Key, Long> taken) {
            for (Linked l : machines())
                if (l.role == PortRole.MACHINE) {
                    if (l == this) {
                        idle = 0;
                        received.take(taken);
                    }
                    return;
                }
        }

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
                    .putInt("group", group).putInt("slot", slot).putInt("subRange", subRange).putBoolean("redstonePulse", pulse)
                    .put("stock", stock.save()).putBoolean("recover", recover).putBoolean("recoverEnergy", recoverEnergy).putInt("recoverFaces", from);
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
        return read(new Linked(Pos.of(in.getInt("x"), in.getInt("y"), in.getInt("z")), Face.values()[Math.floorMod(in.getInt("face"), 6)]), in);
    }

    private static Linked read(Linked l, Data in) {
        l.blockMode = named(BlockMode.values(), in.getString("blockMode"));
        l.insertMode = named(InsertMode.values(), in.getString("insertMode"));
        l.role = named(PortRole.values(), in.getString("role"));
        l.group = in.getInt("group");
        l.slot = in.getInt("slot");
        l.subRange = Math.max(1, Math.min(MOST_SUB_RANGE, in.getInt("subRange")));
        l.pulse = in.getBoolean("redstonePulse");
        l.also = in.contains("machine") ? Access.items.read(in.getData("machine")) : null;
        l.stock.load(in.getList("stock"));
        l.recoverEnergy = !in.contains("recoverEnergy") || in.getBoolean("recoverEnergy");
        l.recover = !in.contains("recover") || in.getBoolean("recover");
        l.from = in.contains("recoverFaces") ? in.getInt("recoverFaces") & EVERY_FACE : EVERY_FACE;
        return l;
    }

    // ── its machines ──

    /** In the order they were linked; without any, the block it sits on. */
    public List<Linked> machines() {
        return linked.isEmpty() && own != null ? List.of(own) : List.copyOf(linked);
    }

    /** False while it only has the block it sits on. */
    boolean isLinked() {
        return !linked.isEmpty();
    }

    /** Whether it keeps a stock in its machines instead of the hub working them. */
    public boolean stocks() {
        return stocks;
    }

    /** False when it has too many machines for that. */
    public boolean stocks(boolean on) {
        if (on && linked.size() > MOST_STOCKED)
            return false;
        stocks = on;
        site.changed();
        return true;
    }

    @Nullable Contents network() {
        return joined == null ? null : joined.stored();
    }

    /** Where it is and what it works, to be seen in the world. */
    List<Mark> marks(List<Linked> some) {
        List<Mark> out = new ArrayList<>();
        out.add(site.side() == null ? Mark.block(site.pos(), GLOW) : Mark.side(site.pos(), site.side(), 2 / 16.0, 4 / 16.0, GLOW));
        for (Linked l : some.subList(0, Math.min(some.size(), MOST_MARKED))) {
            out.add(Mark.side(l.pos, l.face, 0, 1 / 16.0, GLOW));
            out.add(Mark.line(site.pos(), site.side(), l.pos, l.face, GLOW));
        }
        return out;
    }

    /** The same with the whole block, for one that is looked for. */
    List<Mark> pointer(Linked l) {
        List<Mark> out = new ArrayList<>(marks(List.of(l)));
        out.add(Mark.block(l.pos, SOUGHT));
        return out;
    }

    private List<Linked> after(Linked machine) {
        List<Linked> all = machines();
        return all.subList(all.indexOf(machine) + 1, all.size());
    }

    /** The blocks after a machine up to the next one, an input numbered by what is set or by its place among those of its kind. */
    private List<Port> hatches(Linked machine) {
        List<Port> out = new ArrayList<>();
        int items = 0, fluids = 0;
        for (Linked l : after(machine)) {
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
        for (Linked l : machines()) {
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
        for (Linked l : machines())
            if (l == as || kind != null && l.role == PortRole.MACHINE && as.role == PortRole.MACHINE && l.getMachineWorld() != null
                    && kind.equals(site.world().blockVariety(l.pos)))
                out.add(l);
        return out;
    }

    /** With each machine the hatches after it. */
    List<Linked> withHatches(List<Linked> some) {
        List<Linked> out = new ArrayList<>();
        boolean goes = false;
        for (Linked l : machines()) {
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
        return pos.distSqr(site.pos()) <= Math.pow(Settings.WIRELESS_RANGE.number(), 2);
    }

    /** Links the block, or lets go of it when it is linked already; returns what to tell the player. */
    public Text toggle(World world, Pos pos, Face face) {
        if (!world.equals(site.world()))
            return Text.of(SAID + "other_dimension");
        if (!isNear(pos))
            return Text.of(SAID + "too_far", Settings.WIRELESS_RANGE.number());
        boolean had = linked.removeIf(l -> l.pos.equals(pos));
        if (!had && stocks && linked.size() >= MOST_STOCKED)
            return Text.of(SAID + "limit", MOST_STOCKED);
        if (!had)
            linked.add(new Linked(pos, face));
        site.changed();
        return Text.of(SAID + (had ? "removed" : "added"), pos.x(), pos.y(), pos.z(), linked.size());
    }

    /** Links it and all of its kind round it, the nearest first; lets go of none. */
    public Text linkSame(World world, Pos pos, Face face) {
        if (!world.equals(site.world()))
            return Text.of(SAID + "other_dimension");
        if (!isNear(pos))
            return Text.of(SAID + "too_far", Settings.WIRELESS_RANGE.number());
        Key kind = world.blockItem(pos);
        String variety = world.blockVariety(pos);
        if (variety == null)
            return Text.of(SAID + "nothing_there");
        int room = stocks ? MOST_STOCKED - linked.size() : Settings.LINK_ALL_MAX.number();
        if (room <= 0)
            return Text.of(SAID + "limit", MOST_STOCKED);
        java.util.Set<Pos> had = new java.util.HashSet<>();
        linked.forEach(l -> had.add(l.pos));
        List<Pos> found = new ArrayList<>();
        int radius = Settings.LINK_ALL_RADIUS.number();
        for (int y = -radius; y <= radius; y++)
            for (int x = -radius; x <= radius; x++)
                for (int z = -radius; z <= radius; z++) {
                    Pos at = pos.offset(x, y, z);
                    if (x * x + y * y + z * z <= radius * radius && isNear(at) && world.isLoaded(at) && !had.contains(at)
                            && variety.equals(world.blockVariety(at)))
                        found.add(at);
                }
        Object name = kind == null ? variety : kind;
        if (found.isEmpty())
            return Text.of(SAID + "all_already", name, radius);
        found.sort(java.util.Comparator.<Pos>comparingDouble(pos::distSqr).thenComparingInt(Pos::y).thenComparingInt(Pos::x).thenComparingInt(Pos::z));
        List<Pos> now = found.subList(0, Math.min(found.size(), Math.min(room, Settings.LINK_ALL_MAX.number())));
        for (Pos at : now)
            linked.add(new Linked(at, face));
        site.changed();
        if (now.size() < found.size())
            return Text.of(SAID + "added_some", now.size(), name, found.size() - now.size(), linked.size());
        return Text.of(SAID + "added_all", now.size(), name, radius, linked.size());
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
        for (Linked l : machines())
            l.sendPulse();
        if (joined == null || !isAccessActive())
            return;
        Contents network = joined.stored();
        if (received.isEmpty()) {
            idle = 0;
        } else if (++idle >= IDLE_TICKS) {       // no job wants it
            idle = 0;
            received.moveTo(network);
        }
        for (Linked l : machines())
            l.charge(network);
        if (stocks && now() % STOCK_TICKS == 0)
            for (Linked l : machines())
                l.work(network);
        if (now() % STOCK_TICKS == 0)
            restock(network);
    }

    /** Orders what is missing: what all machines are to have, less what they have, less what the network has. */
    private void restock(Contents network) {
        Map<Key, Long> missing = new LinkedHashMap<>();
        if (stocks && card.isThere())
            for (Linked l : machines()) {
                World world = l.getMachineWorld();
                if (world != null && l.role != PortRole.OUTPUT)
                    l.stock.wanted().forEach((key, amount) -> missing.merge(key, Math.max(0, amount - world.storage().count(l.pos, key::equals)), Long::sum));
            }
        restocks.entrySet().removeIf(e -> {
            if (missing.containsKey(e.getKey()))
                return false;
            e.getValue().drop();
            return true;
        });
        int planning = (int) restocks.values().stream().filter(Restock::isPlanning).count();
        for (Map.Entry<Key, Long> each : missing.entrySet()) {
            Restock restock = restocks.computeIfAbsent(each.getKey(), key -> new Restock());
            long need = each.getValue() == 0 ? 0 : Math.max(0, each.getValue() - network.extract(each.getKey(), Long.MAX_VALUE, true));
            boolean was = restock.isPlanning();
            restock.tick(joined, each.getKey(), need, now(), planning < MOST_PLANNING);
            if (restock.isPlanning() != was)
                planning += was ? -1 : 1;
        }
    }

    /** What the card does about it. */
    public Restock.State crafting(Key what) {
        Restock restock = restocks.get(what);
        return restock == null ? Restock.State.IDLE : restock.state();
    }

    public ItemSlots card() {
        return card;
    }

    @Override
    public ItemSlots slots(@Nullable Face side) {
        return received;
    }

    @Override
    public FluidTanks tanks(@Nullable Face side) {
        return received.tanks;
    }

    @Override
    public void broken(java.util.function.BiConsumer<Key, Long> drops) {
        if (card.isThere())
            drops.accept(card.key(0), 1L);
        received.take((key, n) -> {
            if (key.kind() == Key.Kind.ITEM)
                drops.accept(key, n);
        });
    }

    private void join(@Nullable NetworkEngine engine) {
        if (engine == joined)
            return;
        if (joined != null)
            joined.leave(this);
        if (engine != null)
            engine.join(this);
        joined = engine;
        restocks.values().forEach(Restock::drop);
        restocks.clear();
    }

    @Override
    public void load(Data saved) {
        linked.clear();
        together = saved.getBoolean("editSame");
        stocks = saved.getBoolean("stocks");
        card.load(saved.getBoolean("craftingCard"));
        received.load(saved.getList("received"));
        if (own != null)
            read(own, saved.getData("own"));
        for (Data each : saved.getList("machines"))
            linked.add(read(each));
    }

    @Override
    public void save(Data out) {
        DataList all = new DataList();
        for (Linked l : linked)
            all.add(l.save());
        out.put("machines", all).putBoolean("editSame", together).putBoolean("stocks", stocks).put("received", received.save()).putBoolean("craftingCard", card.isThere());
        if (own != null)
            out.put("own", own.save());
    }

    // ── as the engine sees it: only its machines ──

    @Override
    public List<IMachineAccess> accessPoints() {
        List<IMachineAccess> out = new ArrayList<>();
        if (stocks)
            return out;
        for (Linked l : machines())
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
