package com.lumina.ae2_gvt.access;

import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;
import com.lumina.twinstar.api.IMachine.BlockMode;
import com.lumina.twinstar.api.IMachine.InsertMode;
import com.lumina.twinstar.api.IMachine.PortRole;
import com.lumina.twinstar.network.NetworkEngine.MachineView;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** The machine access interface's screen, on the server: a page of its machines, and what is set for the one selected. */
final class AccessPanel implements Panel {
    static final int PER_PAGE = 9;
    /** What it tells. */
    static final String MACHINES = "machines", FIRST = "first", ALL = "all", SELECTED = "selected", TOGETHER = "together", ARMED = "armed", STATE = "state",
            OUTPUT = "output", FED = "fed", TOTAL = "total", RUNS = "runs";
    /** What it is asked, with a number. */
    static final String PAGE = "page", SELECT = "select", MARK = "mark", REMOVE = "remove", ALSO = "also", BLOCK = "block", INSERT = "insert", ROLE = "role",
            SLOT = "slot", GROUP = "group", RANGE = "range", PULSE = "pulse", SAME = "same";
    /** Of {@link #REMOVE}: the marked ones, or the selected one when none is; those of its kind; all. */
    static final int MARKED_ONES = 0, SAME_ONES = 1, ALL_ONES = 2;
    private static final int ARMED_TICKS = 100;

    static final ScreenSpec SCREEN = new ScreenSpec("machine_access", "ae2_gvt:textures/gui/machine_access_interface.png", 176, 222, List.of(), 8, 138,
            machine -> new AccessPanel((MachineAccess) machine), AccessView::new);

    private final MachineAccess access;
    private int page, selected;
    private final Set<Pos> marked = new HashSet<>();
    /** What a second press removes, and until when. */
    private int armed = -1;
    private long armedUntil;

    private AccessPanel(MachineAccess access) {
        this.access = access;
    }

    @Override
    public ItemSlots slots(String name) {
        throw new IllegalArgumentException(name);
    }

    private @Nullable MachineAccess.Linked selected() {
        List<MachineAccess.Linked> all = access.linked();
        selected = Math.max(0, Math.min(selected, all.size() - 1));
        return all.isEmpty() ? null : all.get(selected);
    }

    @Override
    public void show(Data out) {
        List<MachineAccess.Linked> all = access.linked();
        page = Math.max(0, Math.min(page, (all.size() - 1) / PER_PAGE));
        MachineAccess.Linked now = selected();
        DataList machines = new DataList();
        for (int i = page * PER_PAGE; i < Math.min(all.size(), (page + 1) * PER_PAGE); i++) {
            MachineAccess.Linked l = all.get(i);
            Pos pos = l.getMachinePos();
            Data each = new Data().putString("at", pos.toShortString()).putString("face", l.getMachineFace().getName()).putInt(ROLE, l.role().ordinal())
                    .putInt(SLOT, access.number(l)).putBoolean(MARK, marked.contains(pos));
            put(each, "is", access.kind(l));
            put(each, ALSO, l.getMachine());
            machines.add(each);
        }
        out.put(MACHINES, machines).putInt(FIRST, page * PER_PAGE).putInt(ALL, all.size()).putInt(SELECTED, selected).putBoolean(TOGETHER, access.isTogether())
                .putInt(ARMED, access.now() < armedUntil ? armed : -1);
        if (now == null)
            return;
        out.putInt(BLOCK, now.getBlockMode().ordinal()).putInt(INSERT, now.getInsertMode().ordinal()).putInt(GROUP, now.getGroup()).putInt(RANGE, now.getSubRange())
                .putBoolean(PULSE, now.isPulse()).putInt(SLOT, now.slot());
        MachineView view = access.look(now);
        out.putString(STATE, view.state().name().toLowerCase(java.util.Locale.ROOT)).putLong(FED, view.fed()).putLong(TOTAL, view.total()).putLong(RUNS, view.runs());
        put(out, OUTPUT, view.output());
    }

    private static void put(Data out, String name, @Nullable Key key) {
        if (key != null)
            out.put(name, Access.items.write(key));
    }

    private static <E extends Enum<E>> E next(E now, E[] all, int by) {
        return all[Math.floorMod(now.ordinal() + by, all.length)];
    }

    /** @param value for a setting: how far on, or back below 0 */
    @Override
    public void act(Player player, String what, int value) {
        MachineAccess.Linked now = selected();
        int by = Math.max(-10, Math.min(10, value));
        switch (what) {
            case PAGE -> page = Math.max(0, page + Integer.signum(value));
            case SELECT -> selected = value;
            case MARK -> {
                List<MachineAccess.Linked> all = access.linked();
                if (value >= 0 && value < all.size() && !marked.remove(all.get(value).getMachinePos()))
                    marked.add(all.get(value).getMachinePos());
            }
            case REMOVE -> remove(player, value);
            case SAME -> access.together(!access.isTogether());
            case ALSO -> {
                Key held = player.holding();
                set(now, l -> l.also(held));
            }
            case BLOCK -> set(now, l -> l.blockMode(next(now.getBlockMode(), BlockMode.values(), by)));
            case INSERT -> set(now, l -> l.insertMode(next(now.getInsertMode(), InsertMode.values(), by)));
            case GROUP -> set(now, l -> l.group(Math.floorMod(now.getGroup() + by, MachineAccess.MOST_GROUP + 1)));
            case RANGE -> set(now, l -> l.subRange(now.getSubRange() + by));
            case PULSE -> set(now, l -> l.pulse(!now.isPulse()));
            // of one block alone
            case ROLE -> {
                if (now != null)
                    now.role(next(now.role(), PortRole.values(), by));
            }
            case SLOT -> {
                if (now != null)
                    now.slot(now.slot() + by);
            }
            default -> {
            }
        }
    }

    /** All that a change works out is from the selected one, before any of them is changed. */
    private void set(@Nullable MachineAccess.Linked now, Consumer<MachineAccess.Linked> change) {
        if (now == null)
            return;
        List<MachineAccess.Linked> also = access.isTogether() ? access.same(now) : List.of();
        for (MachineAccess.Linked other : also)
            if (other != now)
                change.accept(other);
        change.accept(now);
    }

    private void remove(Player player, int which) {
        MachineAccess.Linked now = selected();
        if (now == null) {
            player.hint(Text.of("message.ae2_gvt.machine_access.remove_none"));
            return;
        }
        List<MachineAccess.Linked> gone = new ArrayList<>();
        for (MachineAccess.Linked l : access.linked())
            if (which == ALL_ONES || which == SAME_ONES && access.same(now).contains(l)
                    || which == MARKED_ONES && (marked.isEmpty() ? l == now : marked.contains(l.getMachinePos())))
                gone.add(l);
        if (armed != which || access.now() >= armedUntil) {
            armed = which;
            armedUntil = access.now() + ARMED_TICKS;
            player.hint(Text.of("message.ae2_gvt.machine_access.remove_confirm", access.withHatches(gone).size()));
            return;
        }
        armed = -1;
        marked.clear();
        player.hint(Text.of("message.ae2_gvt.machine_access.removed", access.remove(gone)));
    }
}
