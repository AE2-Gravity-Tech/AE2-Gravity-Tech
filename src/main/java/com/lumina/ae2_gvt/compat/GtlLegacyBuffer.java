package com.lumina.ae2_gvt.compat;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import com.lumina.twinstar.api.PushBatcher;
import com.lumina.twinstar.api.PushBatchers;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

import java.lang.reflect.Method;

/** GTLCore 1.2.3.0-fix8 consumes each counter synchronously and adds its full amount to a long map. */
final class GtlLegacyBuffer implements PushBatcher {
    private static final String PACKAGE = "org.gtlcore.gtlcore.common.machine.multiblock.part.ae.";
    private static final long MAX_BATCH = 1024;

    private final Method slotIndex;
    private final Method slots;
    private final Method items;
    private final Method fluids;
    private final ThreadLocal<Object2LongOpenHashMap<AEKey>> pending =
            ThreadLocal.withInitial(() -> new Object2LongOpenHashMap<>(8));

    private GtlLegacyBuffer(Class<?> buffer, Class<?> slot) throws ReflectiveOperationException {
        slotIndex = buffer.getDeclaredMethod("getSlotIndexForPattern", IPatternDetails.class);
        slotIndex.setAccessible(true);
        slots = buffer.getMethod("getInternalInventory");
        items = slot.getMethod("getItemInventory");
        fluids = slot.getMethod("getFluidInventory");
    }

    static void register(ClassLoader loader) throws ReflectiveOperationException {
        Class<?> buffer = Class.forName(PACKAGE + "MEPatternBufferPartMachine", false, loader);
        Class<?> slot = Class.forName(PACKAGE + "MEPatternBufferPartMachineBase$InternalSlot", false, loader);
        var adapter = new GtlLegacyBuffer(buffer, slot);
        PushBatchers.registerSynchronous(buffer, adapter);
        LogUtils.getLogger().info("GTLCore fix8 ME pattern buffer batching enabled (up to {} runs)", MAX_BATCH);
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
            PushBatchers.registerSynchronous(extra, adapter);
            LogUtils.getLogger().info("GTLAdditions super pattern buffer batching enabled (up to {} runs)", MAX_BATCH);
        } catch (ClassNotFoundException ignored) {
            // Optional addon.
        } catch (LinkageError | RuntimeException e) {
            LogUtils.getLogger().warn("Cannot inspect GTLAdditions super pattern buffer", e);
        }
    }

    @Override
    public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        return Math.min(MAX_BATCH, wanted);
    }

    @Override
    public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        if (runs < 1 || runs > MAX_BATCH)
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
        return provider.pushPattern(pattern, inputs);
    }

    private boolean fits(KeyCounter[] inputs, Object2LongMap<?> itemStock, Object2LongMap<?> fluidStock) {
        var totals = pending.get();
        try {
            for (KeyCounter counter : inputs) {
                if (counter == null)
                    return false;
                for (var entry : counter) {
                    AEKey key = entry.getKey();
                    long amount = entry.getLongValue();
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
