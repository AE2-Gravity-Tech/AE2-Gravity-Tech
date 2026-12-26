package com.lumina.ae2_gvt.factory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.lumina.lmb.assembly.AssemblyOrder;
import com.lumina.lmb.assembly.PatternAssemblyBlockEntity;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/**
 * Gives back the materials of a cancelled crafting job. A CPU tells no provider that its job was cancelled, so what it
 * had sent would stay in the pattern assemblies and be made for nobody. Called round the cancel (the mixins of this
 * mod): how much less the network waits for afterwards is what the job had asked for.
 */
public final class CancelledOrders {
    private CancelledOrders() {
    }

    /** What the network waits for of all that the assemblies on it still have to make. */
    public static Map<AEKey, Long> waitedFor(@Nullable IGrid grid) {
        Map<AEKey, Long> amounts = new HashMap<>();
        if (grid != null)
            for (PatternAssemblyBlockEntity assembly : grid.getMachines(PatternAssemblyBlockEntity.class))
                for (AssemblyOrder order : assembly.orders())
                    for (GenericStack out : outputs(assembly, order))
                        amounts.computeIfAbsent(out.what(), grid.getCraftingService()::getRequestedAmount);
        return amounts;
    }

    /** {@code before} is {@link #waitedFor} from just before the cancel. */
    public static void returnMaterials(@Nullable IGrid grid, Map<AEKey, Long> before) {
        if (grid == null || before.isEmpty())
            return;
        var assemblies = grid.getMachines(PatternAssemblyBlockEntity.class);
        // more than others still wait for, but no more than was cancelled now
        Map<AEKey, Long> surplus = new HashMap<>();
        before.forEach((key, amount) -> {
            long still = grid.getCraftingService().getRequestedAmount(key);
            double coming = 0;
            for (PatternAssemblyBlockEntity assembly : assemblies) {
                for (AssemblyOrder order : assembly.orders()) {
                    coming += order.undelivered(key);
                    for (GenericStack out : outputs(assembly, order))
                        if (out.what().equals(key))
                            coming += (double) out.amount() * order.left();
                }
            }
            surplus.put(key, amount <= still ? 0 : (long) Math.min(amount - still, coming - still));
        });
        for (PatternAssemblyBlockEntity assembly : assemblies) {
            List<AssemblyOrder> orders = assembly.orders();
            for (int i = orders.size() - 1; i >= 0; i--) {
                AssemblyOrder order = orders.get(i);
                List<GenericStack> outputs = outputs(assembly, order);
                long runs = 0;
                boolean first = true;
                for (GenericStack out : outputs) {
                    // a by-product the pattern does not name was never waited for, and says nothing
                    if (before.getOrDefault(out.what(), 0L) <= 0)
                        continue;
                    long unwanted = Math.max(0, surplus.getOrDefault(out.what(), 0L)) / out.amount();
                    runs = first ? unwanted : Math.min(runs, unwanted);
                    first = false;
                }
                runs = Math.min(runs, order.left());
                if (runs <= 0)
                    continue;
                order.giveUp(runs);
                assembly.saveChanges();
                for (GenericStack out : outputs)
                    surplus.merge(out.what(), -out.amount() * runs, Long::sum);
            }
        }
    }

    private static List<GenericStack> outputs(PatternAssemblyBlockEntity assembly, AssemblyOrder order) {
        return assembly.getLevel() == null ? List.of() : order.outputs(assembly.getLevel());
    }
}
