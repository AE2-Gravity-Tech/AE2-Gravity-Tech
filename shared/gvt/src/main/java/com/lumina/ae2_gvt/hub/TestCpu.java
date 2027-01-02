package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.Face;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;

/** For tests: a hub in one block, whose capacity and parallel runs are typed in, so that the engine can be tried without building one. Cables reach it. */
public final class TestCpu extends HubHost {
    static final String CAPACITY = "capacity", PARALLEL = "parallel", AMOUNTS = "amounts";
    /** More digits than anybody types. */
    private static final int MOST_DIGITS = 30_000;
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(true, false, false);
    static final ScreenSpec SCREEN = new ScreenSpec("dummy_twinstar_cpu", "ae2_gvt:textures/gui/dummy_twinstar_cpu.png", 195, 233,
            List.of(new ScreenSpec.Slots(HubPanel.PATTERNS, 8, 62, HubPanel.COLUMNS, HubPanel.ROWS)), 8, 149, machine -> new Screen((TestCpu) machine), TestCpuView::new);

    /** 0: without limit. */
    private BigInteger capacity = BigInteger.ZERO, parallel = BigInteger.ZERO;

    TestCpu(Site site) {
        super(site, NODE);
    }

    @Override
    public @Nullable BigInteger capacity() {
        return capacity.signum() == 0 ? null : capacity;
    }

    @Override
    public @Nullable BigInteger parallelism() {
        return parallel.signum() == 0 ? null : parallel;
    }

    @Override
    public boolean isActive() {
        return true;
    }

    /** Null for what is no amount; nothing typed is 0. */
    static @Nullable BigInteger read(String text) {
        if (text.trim().isEmpty())
            return BigInteger.ZERO;
        BigDecimal d = com.lumina.corelib.util.AmountParser.parse(text.trim());
        if (d == null || d.signum() < 0 || (long) d.precision() - d.scale() > MOST_DIGITS || d.stripTrailingZeros().scale() > 0)
            return null;
        return d.toBigInteger();
    }

    void set(String capacity, String parallel) {
        BigInteger c = read(capacity), p = read(parallel);
        if (c != null)
            this.capacity = c;
        if (p != null)
            this.parallel = p;
        site.changed();
    }

    @Override
    public void load(Data saved) {
        super.load(saved);
        set(saved.getString(CAPACITY), saved.getString(PARALLEL));
    }

    @Override
    public void save(Data out) {
        super.save(out);
        out.putString(CAPACITY, capacity.toString()).putString(PARALLEL, parallel.toString());
    }

    @Override
    void open(Player player) {
        player.open(SCREEN, site);
    }

    @Override
    public boolean used(Player player, Face face) {
        open(player);
        return true;
    }

    private static final class Screen implements Panel {
        private final TestCpu cpu;
        private int row;

        Screen(TestCpu cpu) {
            this.cpu = cpu;
        }

        @Override
        public ItemSlots slots(String name) {
            return cpu.patternSlots().window(row * HubPanel.COLUMNS, HubPanel.COLUMNS * HubPanel.ROWS);
        }

        @Override
        public void show(Data out) {
            out.putString(CAPACITY, cpu.capacity.toString()).putString(PARALLEL, cpu.parallel.toString()).putInt(HubPanel.STORED, cpu.patterns().size());
        }

        @Override
        public void act(Player player, String what, int value) {
            switch (what) {
                case HubPanel.SCROLL -> row = Math.max(0, Math.min(value, HubPatterns.MOST / HubPanel.COLUMNS));
                case HubPanel.GRAPH -> player.open(HubPanel.PATTERN_GRAPH, cpu.site());
                case HubPanel.REQUESTS -> player.open(HubPanel.NETWORK, cpu.site());
                case AMOUNTS -> player.open(TestCpuPage.PAGE, cpu.site());
                default -> {
                }
            }
        }

        @Override
        public int quickMove(Key key, int count) {
            int in = 0;
            while (in < count && Hub.items.isPattern(key) && cpu.patternSlots().hopper.insert(key, 1, false) == 1)
                in++;
            return in;
        }
    }
}
