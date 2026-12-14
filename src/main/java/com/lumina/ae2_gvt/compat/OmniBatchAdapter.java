package com.lumina.ae2_gvt.compat;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import com.lumina.twinstar.api.PushBatcher;
import com.lumina.twinstar.api.PushBatchers;
import com.mojang.logging.LogUtils;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * OmniSequence's matter fabrication pattern assembly (and any other {@code OmniBatchCraftingProvider}) takes several runs
 * as one delivery: it is asked how many it can hold ({@code prepareOmniBatch}), then handed the materials of all of them
 * ({@code commit}), which it accepts or rejects whole. Without this the engine hands it one run at a time. Called by
 * name, so OmniSequence is not needed to compile.
 */
final class OmniBatchAdapter implements PushBatcher {
    private static final String API = "com.atir.molecularmanipulator.api.crafting.";

    private final Class<?> type;
    private final Class<?> delivery;
    private final Constructor<?> probe;
    private final Constructor<?> probeInput;
    private final Constructor<?> request;
    private final Constructor<?> requestInput;
    private final Method prepare;
    private final Method maxCrafts;
    private final Method commit;

    private OmniBatchAdapter(ClassLoader loader) throws ReflectiveOperationException {
        type = load(loader, "OmniBatchCraftingProvider");
        delivery = load(loader, "OmniBatchDelivery");
        Class<?> admission = load(loader, "OmniBatchAdmission");
        Class<?> probeType = load(loader, "OmniBatchProbe");
        probe = probeType.getConstructor(IPatternDetails.class, List.class, long.class);
        probeInput = load(loader, "OmniBatchProbe$Input").getConstructor(int.class, AEKey.class, long.class);
        request = load(loader, "OmniBatchRequest")
                .getConstructor(UUID.class, UUID.class, IPatternDetails.class, long.class, List.class, List.class);
        requestInput = load(loader, "OmniBatchRequest$Input").getConstructor(int.class, AEKey.class, long.class);
        prepare = type.getMethod("prepareOmniBatch", probeType);
        maxCrafts = admission.getMethod("maxCrafts");
        commit = admission.getMethod("commit", delivery);
    }

    private static Class<?> load(ClassLoader loader, String name) throws ClassNotFoundException {
        return Class.forName(API + name, false, loader);
    }

    static void register() {
        try {
            PushBatchers.register(new OmniBatchAdapter(OmniBatchAdapter.class.getClassLoader()));
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().warn("OmniSequence is here but not as expected; its pattern assembly takes one run per push", e);
        }
    }

    @Override
    public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        if (wanted < 2 || !type.isInstance(provider))
            return 1;
        try {
            List<Object> inputs = new ArrayList<>();
            var slots = pattern.getInputs();
            for (int slot = 0; slot < slots.length; slot++) {
                GenericStack[] possible = slots[slot].getPossibleInputs();
                // With a choice of materials a batch could mix them, which the assembly refuses.
                if (possible.length != 1)
                    return 1;
                inputs.add(probeInput.newInstance(slot, possible[0].what(),
                        Math.multiplyExact(possible[0].amount(), slots[slot].getMultiplier())));
            }
            Object admission = prepare.invoke(provider, probe.newInstance(pattern, inputs, wanted));
            if (admission == null)
                return 1;
            try (var open = (AutoCloseable) admission) {
                return Math.max(1, Math.min(wanted, (Long) maxCrafts.invoke(open)));
            }
        } catch (Exception e) {
            return 1;
        }
    }

    @Override
    public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        if (runs <= 1)
            return provider.pushPattern(pattern, inputs);
        boolean[] accepted = new boolean[1];
        try {
            List<Object> perRun = new ArrayList<>();
            List<Object> totals = new ArrayList<>();
            for (int slot = 0; slot < inputs.length; slot++) {
                for (var entry : inputs[slot]) {
                    long amount = entry.getLongValue();
                    if (amount <= 0)
                        continue;
                    if (amount % runs != 0)
                        return false;
                    perRun.add(probeInput.newInstance(slot, entry.getKey(), amount / runs));
                    totals.add(requestInput.newInstance(slot, entry.getKey(), amount));
                }
            }
            List<GenericStack> outputs = new ArrayList<>();
            for (GenericStack output : pattern.getOutputs())
                outputs.add(new GenericStack(output.what(), Math.multiplyExact(output.amount(), runs)));

            Object admission = prepare.invoke(provider, probe.newInstance(pattern, perRun, runs));
            if (admission == null)
                return false;
            try (var open = (AutoCloseable) admission) {
                if ((Long) maxCrafts.invoke(open) < runs)
                    return false;
                Object order = request.newInstance(UUID.randomUUID(), null, pattern, runs, totals, outputs);
                commit.invoke(open, Proxy.newProxyInstance(delivery.getClassLoader(), new Class<?>[] {delivery},
                        (proxy, method, args) -> switch (method.getName()) {
                            case "request" -> order;
                            case "accept" -> {
                                accepted[0] = true;
                                yield null;
                            }
                            case "hashCode" -> System.identityHashCode(proxy);
                            case "equals" -> proxy == args[0];
                            case "toString" -> "OmniBatchDelivery " + order;
                            default -> null;
                        }));
            }
        } catch (InvocationTargetException e) {
            LogUtils.getLogger().warn("OmniSequence's pattern assembly failed to take a batch", e.getCause());
        } catch (Exception e) {
            LogUtils.getLogger().warn("Could not hand OmniSequence's pattern assembly a batch", e);
        }
        // once it has said accept, the materials are its own, whatever goes wrong afterwards
        return accepted[0];
    }
}
