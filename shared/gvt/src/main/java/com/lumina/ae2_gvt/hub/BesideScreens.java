package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.Place;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.effect.Mark;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.bridge.screen.Beside;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.SideButtons;
import com.lumina.twinstar.client.beside.DoneNotices;
import com.lumina.twinstar.client.beside.PerfContent;
import com.lumina.twinstar.client.beside.PerfPanel;
import com.lumina.twinstar.metrics.HubReport;
import com.lumina.twinstar.network.NetworkEngine;
import com.lumina.twinstar.network.Twinstar;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * What we add to AE2's own screens and to every other:
 * <ul>
 *   <li>a button at the left of each ME terminal opens the network's pages, and back leads to the terminal;</li>
 *   <li>beside AE2's crafting status, the memory and speed of the hub, while it shows one of the hub's CPUs;</li>
 *   <li>a double click there on a thing marks the blocks that hold its patterns;</li>
 *   <li>the numbers of a machine's slots, on and off with a key;</li>
 *   <li>a notice when an order is done.</li>
 * </ul>
 */
public final class BesideScreens implements Beside {
    private static final String ASKED = "asked", NETWORK = "network", REPORT = "report", SITES = "sites", WHAT = "what", ID = "id";
    private static final int MOST_LIT = 16, LIT_TICKS = 200, SOUGHT = 0xFF9A3C;
    private static final String SAYS = "gui.twinstar.pattern_sites.";

    // ── on the server ──

    private static @Nullable NetworkEngine engine(Open open) {
        return open.network() instanceof NetworkEngine engine ? engine : null;
    }

    @Override
    public void asked(Player player, Open open, Data said, Consumer<Data> tell) {
        NetworkEngine engine = engine(open);
        if (engine == null)
            return;
        switch (said.getString(ASKED)) {
            case NETWORK -> player.open(HubPanel.NETWORK, HubPanel.network(() -> engine(open), null, open::back));
            case REPORT -> {
                HubReport r = open.isHub() && engine.hasHub() ? engine.report(open.job()) : null;
                if (r != null)
                    tell.accept(new Data().put(REPORT, new Data().putInt(ID, said.getInt(ID)).putIntArray("counts", new int[]{r.jobs(), r.trackedItems(), r.jobItems(), r.jobTasks(), r.oldSnapshots()})
                            .putLong("total", r.totalBytes()).putLong("job", r.jobBytes()).putLong("pool", r.poolBytes()).putLong("residual", r.idleResidualBytes()).putLong("old", r.oldSnapshotBytes())
                            .putLong("average", r.tickAvgNanos()).putLong("slowest", r.tickMaxNanos()).putLong("alloc", r.allocPerSecond())));
            }
            case SITES -> {
                Key what = engine.read(said.getData(WHAT));
                if (what != null)
                    light(player, engine, what);
            }
            default -> {
            }
        }
    }

    /** The blocks that hold patterns for it, and over the hotbar where the nearest is. */
    private static void light(Player player, NetworkEngine engine, Key what) {
        List<Place> all = engine.patternPlaces(what);
        if (all.isEmpty()) {
            player.hint(Text.of(SAYS + "none"));
            return;
        }
        World world = Twinstar.platform().world(player.world());
        Pos me = player.at();
        List<Place> here = new ArrayList<>(all);
        here.removeIf(at -> world == null || !at.dimension().equals(player.world()) || !world.isLoaded(at.pos()));
        here.sort(Comparator.comparingDouble(at -> at.pos().distSqr(me)));
        if (here.isEmpty()) {
            player.hint(Text.of(SAYS + "elsewhere", all.size()));
            return;
        }
        List<Mark> marks = new ArrayList<>();
        for (Place at : here.subList(0, Math.min(MOST_LIT, here.size())))
            marks.add(Mark.block(at.pos(), SOUGHT));
        player.mark("sought", marks, LIT_TICKS);
        Pos nearest = here.get(0).pos();
        Key block = world.blockItem(nearest);
        player.hint(Text.of(SAYS + "found", here.size(), block == null ? "?" : block, nearest.toShortString()));
    }

    // ── on the player's computer ──

    private static final int SIZE = 16, PANEL_TOP = 44;
    private static final long ASK_MILLIS = 1000, OLD_MILLIS = 5000, DOUBLE_CLICK_MILLIS = 400;
    private static final List<String> ICON = List.of("........", ".##..##.", ".##..##.", "........", "........", ".##..##.", ".##..##.", "........");
    private final DoneNotices notices = new DoneNotices();
    private @Nullable PerfPanel panel;
    private boolean numbers;
    private @Nullable HubReport report;
    /** Of the screen that the last report was asked for: a new one begins without. */
    private int asking;
    private long reported, asked;
    private @Nullable Key clicked;
    private long clickedAt;

    private static Data say(String what) {
        return new Data().putString(ASKED, what);
    }

    @Override
    public void told(Data data) {
        notices.told(data, Hub.items::read);
        if (!data.contains(REPORT) || data.getData(REPORT).getInt(ID) != asking)
            return;
        Data r = data.getData(REPORT);
        int[] n = r.getIntArray("counts");
        report = new HubReport(n[0], n[1], r.getLong("total"), r.getLong("job"), n[2], n[3], r.getLong("pool"), r.getLong("residual"), n[4], r.getLong("old"), r.getLong("average"), r.getLong("slowest"),
                r.getLong("alloc"));
        reported = System.currentTimeMillis();
    }

    /** Null while there is nothing to show. */
    private @Nullable PerfPanel panel(Over over) {
        if (over.kind() != Kind.STATUS) {
            if (report != null || asked != 0) {
                report = null;
                asked = 0;
                asking++;
            }
            return null;
        }
        long now = System.currentTimeMillis();
        if (now - asked >= ASK_MILLIS) {
            asked = now;
            over.ask(say(REPORT).putInt(ID, asking));
        }
        if (report == null || now - reported > OLD_MILLIS)
            return null;
        if (panel == null)
            panel = new PerfPanel(true, "cpu");
        return panel;
    }

    private static boolean onButton(Over over, double x, double y) {
        if (over.kind() != Kind.TERMINAL)
            return false;
        SideButtons.Spot at = over.free();
        return x >= at.left() && x < at.left() + SIZE && y >= at.top() && y < at.top() + SIZE;
    }

    @Override
    public void draw(Over over, Canvas to, int mouseX, int mouseY) {
        if (numbers && over.kind() != Kind.NONE) {
            int n = 0;
            for (SideButtons.Spot slot : over.slots())
                to.small(Text.plain(String.valueOf(++n)), slot.left() + 1, slot.top() + 1, 0xFFFFFF55);
        }
        if (over.kind() == Kind.TERMINAL) {
            SideButtons.Spot at = over.free();
            SideButtons.face(to, ICON, at.left(), at.top(), onButton(over, mouseX, mouseY));
        }
        PerfPanel shown = panel(over);
        if (shown != null) {
            int right = over.left() + over.wide() + 4;
            shown.draw(to, right + PerfPanel.WIDTH <= over.width() ? right : Math.max(2, over.left() - PerfPanel.WIDTH - 4), over.top() + PANEL_TOP, over.width(), over.height(),
                    PerfContent.hub(report, report.jobBytes() < 0), mouseX, mouseY);
        }
        notices.draw(to, over.width());
    }

    @Override
    public List<Text> hint(Over over, int mouseX, int mouseY) {
        if (onButton(over, mouseX, mouseY))
            return List.of(Text.of("gui.twinstar.network.open"), Text.of("gui.twinstar.network.open.tooltip"));
        PerfPanel shown = panel(over);
        List<Text> tip = shown == null || shown.isPressed() ? null : shown.tooltipAt(mouseX, mouseY);
        return tip == null ? List.of() : tip;
    }

    @Override
    public boolean pressed(Over over, double x, double y, int mouse) {
        if (mouse == 0 && onButton(over, x, y)) {
            over.ask(say(NETWORK));
            return true;
        }
        PerfPanel shown = panel(over);
        if (shown != null && shown.mousePressed(x, y, mouse))
            return true;
        Key under = mouse == 0 && over.kind() == Kind.STATUS ? over.under(x, y) : null;
        if (under != null) {
            long now = System.currentTimeMillis();
            boolean second = under.equals(clicked) && now - clickedAt <= DOUBLE_CLICK_MILLIS;
            clicked = second ? null : under;
            clickedAt = now;
            if (second)
                over.ask(say(SITES).put(WHAT, Hub.items.write(under)));
        }
        return false;
    }

    @Override
    public boolean dragged(Over over, double x, double y) {
        PerfPanel shown = panel(over);
        return shown != null && shown.mouseDragged(x, y);
    }

    @Override
    public boolean released(Over over, double x, double y, int mouse) {
        PerfPanel shown = panel(over);
        return shown != null && shown.mouseReleased(x, y, mouse);
    }

    @Override
    public void numbers() {
        numbers = !numbers;
    }
}
