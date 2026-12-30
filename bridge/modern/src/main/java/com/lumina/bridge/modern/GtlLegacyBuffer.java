package com.lumina.bridge.modern;

import appeng.api.crafting.IPatternDetails;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.PatternSite;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.lumina.bridge.port.PushBatcher;
import com.lumina.bridge.port.PushBatchers;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/** GTLCore 1.2.3.0-fix8 consumes each counter synchronously and adds its full amount to a long map. */
final class GtlLegacyBuffer implements PushBatcher {
    private static final String PACKAGE = "org.gtlcore.gtlcore.common.machine.multiblock.part.ae.";

    private final Class<?> type;
    private final Method slotIndex;
    private final Method slots;
    private final Method items;
    private final Method fluids;
    private final ThreadLocal<Object2LongOpenHashMap<AEKey>> pending =
            ThreadLocal.withInitial(() -> new Object2LongOpenHashMap<>(8));

    GtlLegacyBuffer(Class<?> type, Class<?> buffer, Class<?> slot) throws ReflectiveOperationException {
        this.type = type;
        slotIndex = buffer.getDeclaredMethod("getSlotIndexForPattern", IPatternDetails.class);
        slotIndex.setAccessible(true);
        slots = buffer.getMethod("getInternalInventory");
        items = slot.getMethod("getItemInventory");
        fluids = slot.getMethod("getFluidInventory");
    }

    static void register() {
        try {
            register(GtlLegacyBuffer.class.getClassLoader());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LogUtils.getLogger().warn("Unknown GTLCore buffer layout, keeping single pushes", e);
        }
    }

    private static void register(ClassLoader loader) throws ReflectiveOperationException {
        Class<?> buffer = Class.forName(PACKAGE + "MEPatternBufferPartMachine", false, loader);
        Class<?> slot = Class.forName(PACKAGE + "MEPatternBufferPartMachineBase$InternalSlot", false, loader);
        PushBatchers.register(new GtlLegacyBuffer(buffer, buffer, slot));
        LogUtils.getLogger().info("GTLCore fix8 ME pattern buffer batching enabled");
        // GTLAdditions changes the number of slots and the UI. Admit only the known
        // subclass while it still inherits the same intake and slot lookup.
        try {
            Class<?> extra = Class.forName("com.gtladd.gtladditions.common.machine.multiblock.part.MESuperPatternBufferPartMachine",
                    false, loader);
            if (extra.getSuperclass() != buffer)
                return;
            for (Method method : extra.getDeclaredMethods()) {
                switch (method.getName()) {
                    case "pushPattern", "getInternalInventory", "getSlotIndexForPattern", "getInternalSlot",
                            "getInternalSlotCount", "createInternalSlot" -> {
                        LogUtils.getLogger().warn("GTLAdditions changes {}, keeping single pushes", method.getName());
                        return;
                    }
                }
            }
            PushBatchers.register(new GtlLegacyBuffer(extra, buffer, slot));
            LogUtils.getLogger().info("GTLAdditions super pattern buffer batching enabled");
        } catch (ClassNotFoundException ignored) {
            // Optional addon.
        } catch (LinkageError | RuntimeException e) {
            LogUtils.getLogger().warn("Cannot inspect GTLAdditions super pattern buffer", e);
        }
    }

    @Override
    public boolean prefersFullBatch(PatternSite site, Object pattern) {
        return site.host().getClass() == type && pattern instanceof IPatternDetails;
    }

    @Override
    public long maxRuns(PatternSite site, Object pattern, long wanted) {
        // GTL stores quantities per key. Check the actual totals against stock in push().
        return prefersFullBatch(site, pattern) ? wanted : 1;
    }

    @Override
    public boolean push(PatternSite site, Object pattern, List<Map<Key, Long>> inputs, long runs) {
        Object provider = site.host();
        if (runs < 2 || runs > maxRuns(site, pattern, runs))
            return false;
        try {
            Integer index = (Integer) slotIndex.invoke(provider, pattern);
            Object[] inventory = (Object[]) slots.invoke(provider);
            if (index == null || index < 0 || index >= inventory.length || inventory[index] == null)
                return false;
            Object slot = inventory[index];
            if (!fits(inputs, (Object2LongMap<?>) items.invoke(slot), (Object2LongMap<?>) fluids.invoke(slot)))
                return false;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
        // Never turn an exception after the first write into a refusal: the hub would refund the inputs.
        return site.pushOnce(pattern, inputs);
    }

    private boolean fits(List<Map<Key, Long>> inputs, Object2LongMap<?> itemStock, Object2LongMap<?> fluidStock) {
        var totals = pending.get();
        try {
            for (var counter : inputs) {
                if (counter == null)
                    return false;
                for (var entry : counter.entrySet()) {
                    AEKey key = Keys.toAe(entry.getKey());
                    long amount = entry.getValue();
                    long stored;
                    if (key instanceof AEItemKey)
                        stored = itemStock.getLong(key);
                    else if (key instanceof AEFluidKey)
                        stored = fluidStock.getLong(key);
                    else
                        return false;
                    // Several slots can deliver the same material. Check before either addition.
                    long prior = totals.getLong(key);
                    if (amount <= 0 || stored < 0 || amount > Long.MAX_VALUE - stored - prior)
                        return false;
                    totals.put(key, prior + amount);
                }
            }
            return true;
        } finally {
            totals.clear();
        }
    }
}
