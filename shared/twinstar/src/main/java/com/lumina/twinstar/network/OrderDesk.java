package com.lumina.twinstar.network;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Desk;
import com.lumina.corelib.util.AmountParser;
import com.lumina.corelib.util.BigAmountFormat;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.order.ItemMark;
import com.lumina.twinstar.order.PlanTree;
import com.lumina.twinstar.order.PlanView;

import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * An order from the amount to its start, on the server: judges the amount typed, has it planned, and starts what was planned. The page only draws what it
 * is told; amounts come as they were typed.
 */
public final class OrderDesk implements Desk {
    public static final String ASKED = "asked", INFO = "info", CHECK = "check", STEP = "step", PLAN = "plan", AGAIN = "again", MARK = "mark", POLL = "poll", EDIT = "edit", START = "start",
            FORCE = "force", BACK = "back", ORIGINAL = "original", THEORY = "theory", ERROR = "error", VIEW = "view", WHAT = "what", TEXT = "text", BY = "by", VERDICT = "verdict", MISSING = "missing",
            MOST = "most", AUTO = "auto", ROW = "row", KEEP = "keep", STOCK = "stock", FULL = "full", ENDLESS = "endless", ROUTES = "routes", CURRENT = "current", AMOUNT = "amount", HAS_ORIGINAL = "has_original";
    /** What {@link #VERDICT} says of a text. */
    public static final int NO_AMOUNT = 0, FINE = 1, HUGE = 2;
    private static final int MOST_TYPED = 200;

    /** Where the order came from. */
    public interface Ways {
        void back(Player player);

        /** AE2's own screen for it, where there is one. */
        void original(Player player);

        void theory(Player player);
    }

    private final Supplier<@Nullable NetworkEngine> network;
    private final Key what;
    private final Ways ways;
    private final boolean hasOriginal;
    private Player player;
    private Consumer<Data> tell;

    private BigInteger amount;
    private boolean most, auto;
    private final Map<Key, ItemMark> marks = new HashMap<>();
    private final Map<Key, BigInteger> keep = new HashMap<>();
    private @Nullable Future<Planned> planning;
    private @Nullable Planned planned;
    /** as it was told: the page names its rows by their number */
    private @Nullable PlanView view;
    private long asked;

    /** @param network asked each time: networks change while a page is open */
    public OrderDesk(Supplier<@Nullable NetworkEngine> network, Key what, long amount, boolean hasOriginal, Ways ways) {
        this.network = network;
        this.what = what;
        this.amount = BigInteger.valueOf(Math.max(1, amount));
        this.hasOriginal = hasOriginal;
        this.ways = ways;
    }

    private static Data say(String what) {
        return new Data().putString(ASKED, what);
    }

    private @Nullable NetworkEngine engine() {
        NetworkEngine engine = network.get();
        return engine != null && engine.hasHub() ? engine : null;
    }

    @Override
    public void opened(Player player, Consumer<Data> tell) {
        this.player = player;
        this.tell = tell;
        info(true);
    }

    private void info(boolean first) {
        NetworkEngine engine = network.get();
        if (engine == null)
            return;
        NetworkEngine.OrderInfo info = engine.orderInfo(what);
        int unit = Math.max(1, what.amountPerUnit());
        String sign = what.unit() == null ? "" : what.unit();
        Data out = say(INFO).put(WHAT, engine.write(what)).putString(STOCK, BigAmountFormat.shortForm(info.stock(), unit, sign)).putString(FULL, BigAmountFormat.fullForm(info.stock(), unit, sign))
                .putBoolean(ENDLESS, info.endless()).putInt(ROUTES, info.routes()).putBoolean(CURRENT, info.current()).putBoolean(HAS_ORIGINAL, hasOriginal);
        tell.accept(first ? out.putString(TEXT, field(new BigDecimal(amount))) : out);
    }

    private String field(BigDecimal base) {
        try {
            return AmountParser.displayText(base.divide(BigDecimal.valueOf(Math.max(1, what.amountPerUnit()))));
        } catch (ArithmeticException endless) {
            return "1";
        }
    }

    @Override
    public void told(Data said) {
        String text = said.getString(TEXT);
        if (text.length() > MOST_TYPED)
            return;
        switch (said.getString(ASKED)) {
            case INFO -> info(false);
            case CHECK -> tell.accept(say(CHECK).putString(TEXT, text).putInt(VERDICT, verdict(text)));
            case STEP -> tell.accept(say(STEP).putString(TEXT, step(text, said.getLong(BY))));
            case PLAN -> order(text, said);
            case AGAIN -> plan();
            case MARK -> mark(said);
            case POLL -> poll();
            case EDIT -> {
                stop();
                view = null;
                info(true);
            }
            case START -> start(false);
            case FORCE -> start(true);
            case BACK -> leave(() -> ways.back(player));
            case ORIGINAL -> leave(() -> ways.original(player));
            case THEORY -> leave(() -> ways.theory(player));
            default -> {
            }
        }
    }

    private void leave(Runnable to) {
        stop();
        to.run();
    }

    // ── the amount ──

    /** In base units; null for what is no amount. */
    private @Nullable BigDecimal base(String text) {
        BigDecimal v = AmountParser.parse(text);
        if (v == null)
            return null;
        BigDecimal base = v.multiply(BigDecimal.valueOf(Math.max(1, what.amountPerUnit()))).stripTrailingZeros();
        return base.scale() > 0 ? null : base;
    }

    private int verdict(String text) {
        BigDecimal base = base(text);
        return base == null || base.signum() <= 0 || AmountParser.beyondLimit(base) ? NO_AMOUNT : AmountParser.isHuge(base) ? HUGE : FINE;
    }

    /** As AE2's buttons: kept between one and the most there is; and from exactly one a larger step takes its place. */
    private static String step(String text, long by) {
        BigDecimal now = AmountParser.parse(text);
        if (now == null)
            now = BigDecimal.ZERO;
        BigDecimal next = now.add(BigDecimal.valueOf(by));
        if (next.compareTo(BigDecimal.ONE) < 0)
            next = BigDecimal.ONE;
        else if (next.compareTo(AmountParser.maxValue()) > 0)
            next = AmountParser.maxValue();
        else if (now.compareTo(BigDecimal.ONE) == 0 && by > 1)
            next = next.subtract(BigDecimal.ONE);
        return AmountParser.displayText(next);
    }

    // ── the plan ──

    private void order(String text, Data said) {
        NetworkEngine engine = engine();
        BigInteger wanted = verdict(text) == NO_AMOUNT ? null : AmountParser.parseBaseUnits(text, Math.max(1, what.amountPerUnit()), RoundingMode.UNNECESSARY);
        if (wanted == null)
            return;
        if (said.getBoolean(MISSING) && engine != null) {
            wanted = wanted.subtract(engine.orderInfo(what).stock());
            if (wanted.signum() <= 0) {
                leave(() -> ways.back(player));      // there is enough
                return;
            }
        }
        amount = wanted;
        most = said.getBoolean(MOST);
        auto = said.getBoolean(AUTO);
        marks.clear();
        keep.clear();
        plan();
    }

    private void stop() {
        if (planning != null)
            planning.cancel(false);
        planning = null;
        planned = null;
    }

    private void fail(String code) {
        tell.accept(say(ERROR).putString(ERROR, code));
    }

    private void plan() {
        stop();
        NetworkEngine engine = engine();
        if (engine == null) {
            fail("no_hub");
            return;
        }
        asked = System.nanoTime();
        planning = engine.plan(what, Amount.of(amount), most, new HashMap<>(marks), new HashMap<>(keep));
        tell.accept(say(PLAN));
    }

    /** The page asks while it waits. */
    private void poll() {
        if (planning == null || !planning.isDone())
            return;
        Future<Planned> done = planning;
        planning = null;
        NetworkEngine engine = engine();
        try {
            planned = done.get();
        } catch (InterruptedException | ExecutionException | CancellationException e) {
            fail("timeout");
            return;
        }
        if (engine == null) {
            fail("no_hub");
            return;
        }
        view = PlanTree.build(planned, System.nanoTime() - asked, engine.freeExactly(), engine.parallelExactly());
        tell.accept(say(VIEW).put(VIEW, view.write(engine::write)));
        if (auto && planned.isComplete()) {
            auto = false;
            start(false);
        }
    }

    /** On a row of the plan that is shown; it is planned again with it. */
    private void mark(Data said) {
        int row = said.getInt(ROW), mark = said.getInt(MARK);
        if (view == null || row < 0 || row >= view.rows().size() || mark < 0 || mark >= ItemMark.values().length || said.getString(KEEP).length() > MOST_TYPED)
            return;
        Key key = view.rows().get(row).key();
        keep.remove(key);
        if (mark == ItemMark.AUTO.ordinal())
            marks.remove(key);
        else
            marks.put(key, ItemMark.values()[mark]);
        if (mark == ItemMark.KEEP.ordinal() && !said.getString(KEEP).isEmpty()) {
            BigInteger n = AmountParser.parseBaseUnits(said.getString(KEEP), Math.max(1, key.amountPerUnit()), RoundingMode.CEILING);
            if (n != null)
                keep.put(key, n);
        }
        plan();
    }

    private void start(boolean anyway) {
        NetworkEngine engine = engine();
        if (planned == null)
            return;
        if (engine == null) {
            fail("no_hub");
            return;
        }
        Started started = anyway && !planned.isComplete() ? engine.startForced(planned, player.id()) : engine.start(planned, player.id());
        if (started.refusal() == null) {
            leave(() -> ways.back(player));
            return;
        }
        fail(switch (started.refusal()) {
            case NO_HUB -> "no_hub";
            case TOO_BIG -> "cpu_too_small";
            case BUSY -> "cpu_busy";
            default -> "incomplete_plan";
        });
    }
}
