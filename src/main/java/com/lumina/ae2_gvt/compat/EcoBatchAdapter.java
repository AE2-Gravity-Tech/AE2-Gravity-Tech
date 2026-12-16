package com.lumina.ae2_gvt.compat;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import com.lumina.twinstar.api.PushBatcher;
import com.lumina.twinstar.api.PushBatchers;
import com.mojang.logging.LogUtils;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Neo ECO's crafting system (F4/F6/F9) takes several runs in one push through its pattern buses: a bus works out how many
 * runs a push carries from the inputs it is given.
 * Without this the engine feels its way up one run at a time and a big system is never filled.
 * <p>
 * Neo ECO's large integrated working station takes several runs in one push ({@code eco$pushPatternBatch}) and says how
 * many it can hold at once ({@code eco$getAvailableParallelSlots}, 0 while it cannot take a pattern). Without this the
 * engine hands it one run at a time. Called by name, so Neo ECO is not needed to compile.
 */
final class EcoBatchAdapter implements PushBatcher {
    private static final String PROVIDER = "cn.dancingsnow.neoecoae.api.me.provider.ECOParallelCraftingProvider";
    private static final String PATTERN_BUS = "cn.dancingsnow.neoecoae.blocks.entity.crafting.ECOCraftingPatternBusBlockEntity";

    private final Class<?> type;
    private final Method slots;
    private final Method push;

    /**
     * The crafting system's pattern bus. It is handed a batch the way Neo ECO's own CPU hands it one, through
     * {@code ECOFastPathFacade.prepareAllocated}: the bus then starts as many runs as the system can hold, where an ordinary
     * push of many runs only gets a thread's worth (8 at a time). Neo ECO takes a recipe onto its fast path only after it has
     * run it once itself (its cache verifies it then); a first run of its own is therefore sent single, and until a recipe is
     * verified the pushes are ordinary ones.
     */
    private static final class Bus implements PushBatcher {
        private static final String FACADE = "cn.dancingsnow.neoecoae.api.me.ECOFastPathFacade";

        private final Class<?> type;
        private final Method threadSlots;
        private final Method prepare;
        private final Method craftCount;
        private final Method submit;
        private final Class<?> account;
        private final Class<?> reservation;
        private final Map<ICraftingProvider, Set<IPatternDetails>> primed = new WeakHashMap<>();

        private Bus(Class<?> type) throws ReflectiveOperationException {
            ClassLoader loader = type.getClassLoader();
            Class<?> facade = Class.forName(FACADE, false, loader);
            Class<?> prepared = Class.forName(FACADE + "$PreparedBatch", false, loader);
            this.type = type;
            this.threadSlots = type.getMethod("getAvailableThreadSlots");
            this.prepare = facade.getMethod("prepareAllocated", ICraftingProvider.class, IPatternDetails.class,
                    KeyCounter[].class, long.class, Class.forName("net.minecraft.world.level.Level", false, loader), UUID.class);
            this.account = Class.forName(FACADE + "$EnergyAccount", false, loader);
            this.reservation = Class.forName(FACADE + "$Reservation", false, loader);
            this.craftCount = prepared.getMethod("craftCount");
            this.submit = prepared.getMethod("submit", account);
        }

        /** What the bus would take of {@code runs} runs (nothing is started); null: not through the fast path. */
        private Object prepared(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] oneRun, long runs)
                throws ReflectiveOperationException {
            return prepare.invoke(null, provider, pattern, oneRun, runs, ((BlockEntity) provider).getLevel(), null);
        }

        /** One run's inputs as the engine would hand them over, from the pattern's first choice for each slot. */
        private static KeyCounter[] oneRunOf(IPatternDetails pattern) {
            var slots = pattern.getInputs();
            KeyCounter[] oneRun = new KeyCounter[slots.length];
            for (int i = 0; i < slots.length; i++) {
                oneRun[i] = new KeyCounter();
                var first = slots[i].getPossibleInputs()[0];
                oneRun[i].add(first.what(), first.amount() * slots[i].getMultiplier());
            }
            return oneRun;
        }

        @Override
        public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
            if (!type.isInstance(provider))
                return 1;
            try {
                Object batch = prepared(provider, pattern, oneRunOf(pattern), wanted);
                if (batch != null)
                    return Math.min(wanted, ((Number) craftCount.invoke(batch)).longValue());
                // Not on the fast path yet: Neo ECO's workers verify a recipe on the push of a single run, so one run goes
                // first (once per pattern and bus) and the next look finds the recipe verified. A recipe still not verified
                // after that is pushed in bulk as an ordinary push.
                if (primed.computeIfAbsent(provider, k -> new HashSet<>()).add(pattern))
                    return 1;
                return Math.min(wanted, ((Number) threadSlots.invoke(provider)).longValue());
            } catch (ReflectiveOperationException | RuntimeException e) {
                return 1;
            }
        }

        @Override
        public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
            try {
                KeyCounter[] oneRun = dividedBy(inputs, runs);
                Object batch = oneRun == null ? null : prepared(provider, pattern, oneRun, runs);
                if (batch == null)
                    return provider.pushPattern(pattern, inputs);
                // fewer than asked would leave the rest of the materials taken and not used
                if (((Number) craftCount.invoke(batch)).longValue() != runs)
                    return false;
                return (Boolean) submit.invoke(batch, noEnergyAccount());
            } catch (ReflectiveOperationException | RuntimeException e) {
                return false;
            }
        }

        /** The inputs of one run out of those of {@code runs}; null when they do not divide evenly. */
        private static KeyCounter[] dividedBy(KeyCounter[] inputs, long runs) {
            KeyCounter[] oneRun = new KeyCounter[inputs.length];
            for (int i = 0; i < inputs.length; i++) {
                oneRun[i] = new KeyCounter();
                if (inputs[i] == null)
                    continue;
                for (var entry : inputs[i]) {
                    if (entry.getLongValue() % runs != 0)
                        return null;
                    oneRun[i].add(entry.getKey(), entry.getLongValue() / runs);
                }
            }
            return oneRun;
        }

        /** The facade wants an energy account to take the power from; the power of these runs is not charged here. */
        private Object noEnergyAccount() {
            Object free = Proxy.newProxyInstance(reservation.getClassLoader(), new Class<?>[] {reservation}, (p, m, a) -> null);
            return Proxy.newProxyInstance(account.getClassLoader(), new Class<?>[] {account}, (p, m, a) ->
                    m.getName().equals("reserve") ? free : null);
        }
    }

    private EcoBatchAdapter(Class<?> type) throws NoSuchMethodException {
        this.type = type;
        this.slots = type.getMethod("eco$getAvailableParallelSlots");
        this.push = type.getMethod("eco$pushPatternBatch", IPatternDetails.class, KeyCounter[].class, long.class, UUID.class);
    }

    static void register() {
        try {
            PushBatchers.register(new EcoBatchAdapter(Class.forName(PROVIDER, false, EcoBatchAdapter.class.getClassLoader())));
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().warn("Neo ECO is here but not as expected; its working station takes one run per push", e);
        }
        try {
            PushBatchers.register(new Bus(Class.forName(PATTERN_BUS, false, EcoBatchAdapter.class.getClassLoader())));
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().warn("Neo ECO is here but not as expected; its pattern bus takes one run per push", e);
        }
    }

    @Override
    public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        if (!type.isInstance(provider))
            return 1;
        try {
            return Math.min(wanted, ((Number) slots.invoke(provider)).longValue());
        } catch (IllegalAccessException | InvocationTargetException e) {
            return 1;
        }
    }

    /**
     * No job id: the station sends a finished batch back to the job of that id in Neo ECO's or another known CPU, and
     * holds it for ever when none has it (ours are not asked). Without one it goes into the network, as a single push does.
     */
    @Override
    public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        try {
            return (Boolean) push.invoke(provider, pattern, inputs, runs, null);
        } catch (IllegalAccessException | InvocationTargetException e) {
            return false;
        }
    }
}
