package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.PatternSite;
import com.lumina.bridge.port.PatternSites;
import com.lumina.bridge.port.Power;
import com.lumina.bridge.port.PushBatchers;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.crafting.ICraftingMedium;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.storage.data.IAEStack;
import appeng.container.ContainerNull;

//? if >=1.8 {
import net.minecraft.inventory.InventoryCrafting;
//?} else {
/*import appeng.util.inv.MEInventoryCrafting;
*///?}

/** AE2's network parts as the engine uses them: who takes a pattern's runs, and the energy. */
public final class Ae2Network {
    private Ae2Network() {
    }

    public static Power power(IEnergyGrid source) {
        return new Power() {
            @Override
            public double extract(double amount, boolean simulate) {
                return source.extractAEPower(amount, simulate ? Actionable.SIMULATE : Actionable.MODULATE, PowerMultiplier.CONFIG);
            }

            @Override
            public double insert(double amount) {
                return amount - source.injectPower(amount, Actionable.MODULATE);
            }

            @Override
            public double room() {
                return Math.max(0, source.getMaxStoredPower() - source.getStoredPower());
            }
        };
    }

    /** The mediums AE2 offers a pattern to, as sites. {@code isHub}: which of them are the engine's own. */
    public static PatternSites sites(Function<ICraftingPatternDetails, Iterable<ICraftingMedium>> mediums, Predicate<Object> isHub) {
        return pattern -> {
            List<PatternSite> out = new ArrayList<>();
            if (pattern instanceof ICraftingPatternDetails details)
                for (ICraftingMedium m : mediums.apply(details))
                    out.add(new Site(m, details.getPriority(), isHub.test(m)));
            return out;
        };
    }

    /** An ME interface or molecular assembler. Equal when it is the same one, so the engine's per-site records find it again. */
    private record Site(ICraftingMedium medium, int priority, boolean isHub) implements PatternSite {
        @Override
        public boolean isBusy() {
            return medium.isBusy();
        }

        @Override
        public Object host() {
            return medium;
        }

        @Override
        public ReusableBatch prepareReusable(Object pattern, long wanted) {
            return PushBatchers.prepareReusable(this, pattern, wanted);
        }

        @Override
        public long maxRuns(Object pattern, long wanted) {
            return PushBatchers.maxRuns(this, pattern, wanted);
        }

        @Override
        public boolean push(Object pattern, List<Map<Key, Long>> inputs) {
            return pushOnce(pattern, inputs);
        }

        @Override
        public boolean push(Object pattern, List<Map<Key, Long>> inputs, long runs) {
            return PushBatchers.push(this, pattern, inputs, runs);
        }

        @Override
        public long pushRuns(Object pattern, List<Map<Key, Long>> inputs, long runs) {
            return PushBatchers.pushRuns(this, pattern, inputs, runs);
        }

        /** {@code inputs} are for the pattern's slots that are not empty, in their order; each goes to its own place in the grid. */
        @Override
        public boolean pushOnce(Object pattern, List<Map<Key, Long>> inputs) {
            return send((ICraftingPatternDetails) pattern, inputs, null, null);
        }

        @Override
        public long pushFixedRuns(Object pattern, Key[] keys, long[] amounts, long runs) {
            if (runs == 1)
                return send((ICraftingPatternDetails) pattern, null, keys, amounts) ? 1 : 0;
            return PatternSite.super.pushFixedRuns(pattern, keys, amounts, runs);
        }

        private boolean send(ICraftingPatternDetails details, List<Map<Key, Long>> inputs, Key[] keys, long[] amounts) {
            int count = keys == null ? inputs.size() : keys.length;
            IAEStack<?>[] slots = Ae2Stacks.inputs(details);
            int width = details.isCraftable() ? 3 : Math.max(3, (int) Math.ceil(Math.sqrt(slots.length)));
            int height = Math.max(3, (slots.length + width - 1) / width);
            //? if >=1.8 {
            InventoryCrafting grid = new InventoryCrafting(new ContainerNull(), width, height);
            //?} else {
            /*// AE2's own kind, which it looks for: it holds fluids and more than a stack
            MEInventoryCrafting grid = new MEInventoryCrafting(new ContainerNull(), width, height);
            *///?}
            int next = 0;
            for (int s = 0; s < slots.length; s++) {
                if (slots[s] == null)
                    continue;
                if (next >= count)
                    return false;
                Key key;
                long amount;
                if (keys != null) {
                    key = keys[next];
                    amount = amounts[next];
                } else {
                    Map<Key, Long> slot = inputs.get(next);
                    if (slot == null || slot.size() != 1)
                        return false;
                    Map.Entry<Key, Long> only = slot.entrySet().iterator().next();
                    key = only.getKey();
                    amount = only.getValue();
                }
                next++;
                if (amount <= 0)
                    return false;
                //? if >=1.8 {
                if (key.handle(Keys.ItemHandle.class) == null || amount > Integer.MAX_VALUE)
                    return false;
                grid.setInventorySlotContents(s, Stacks.of(key, (int) amount));
                //?} else {
                /*IAEStack<?> what = Ae2Stacks.item(key, amount);
                grid.setInventorySlotContents(s, what != null ? what : Ae2Stacks.fluid(key, amount));
                *///?}
            }
            return next == count && medium.pushPattern(details, grid);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Site site && site.medium == medium;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(medium);
        }
    }
}
