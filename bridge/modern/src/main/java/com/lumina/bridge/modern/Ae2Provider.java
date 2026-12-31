package com.lumina.bridge.modern;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.BaseInternalInventory;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.helpers.patternprovider.PatternContainer;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.PatternHolder;
import com.lumina.bridge.network.ProviderNode;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.port.PatternSite;
import com.lumina.bridge.port.PushBatcher;
import com.lumina.bridge.port.PushBatchers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The node of a block that offers patterns. */
final class Ae2Provider extends Ae2Node implements ProviderNode, ICraftingProvider, PatternContainer {
    private final PatternHolder holder;
    private final Block block;

    static {
        PushBatchers.register(new Batcher());
    }

    Ae2Provider(ServerLevel level, Pos pos, Spec spec, PatternHolder holder, Block block) {
        super(level, pos, spec);
        this.holder = holder;
        this.block = block;
        node.addService(ICraftingProvider.class, this);
    }

    @Override
    public void patternsChanged() {
        ICraftingProvider.requestUpdate(node);
    }

    /** What was sent, the same thing from several slots added up. */
    static Map<Key, Long> sum(KeyCounter[] counters) {
        Map<Key, Long> out = new LinkedHashMap<>();
        for (KeyCounter counter : counters)
            if (counter != null)
                for (var e : counter)
                    if (e.getLongValue() > 0)
                        out.merge(Keys.of(e.getKey()), e.getLongValue(), Long::sum);
        return out;
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        List<IPatternDetails> out = new ArrayList<>();
        for (Key item : holder.patterns()) {
            IPatternDetails details = item.handle(AEItemKey.class) == null ? null : PatternDetailsHelper.decodePattern(item.handle(AEItemKey.class), level);
            if (details != null)
                out.add(details);
        }
        return out;
    }

    @Override
    public boolean pushPattern(IPatternDetails details, KeyCounter[] inputs) {
        return holder.push(Ae2Grid.read(details), sum(inputs), 1);
    }

    @Override
    public boolean isBusy() {
        return holder.isBusy();
    }

    /** Lets the engine send all runs of an order at once. */
    private static final class Batcher implements PushBatcher {
        /** Far more than a machine does in an hour, and amounts times this can still be counted. */
        private static final long MOST = 1L << 30;

        @Override
        public long maxRuns(PatternSite site, Object pattern, long wanted) {
            if (!(site.host() instanceof Ae2Provider))
                return 1;
            for (IPatternDetails.IInput input : ((IPatternDetails) pattern).getInputs())
                if (input.getPossibleInputs().length != 1)
                    return 1;       // the runs could each get another choice of materials
            return Math.min(wanted, MOST);
        }

        @Override
        public boolean push(PatternSite site, Object pattern, List<Map<Key, Long>> inputs, long runs) {
            Map<Key, Long> one = new LinkedHashMap<>();
            for (Map<Key, Long> slot : inputs)
                if (slot != null)
                    slot.forEach((key, amount) -> one.merge(key, amount, Long::sum));
            for (long amount : one.values())
                if (amount % runs != 0)
                    return false;
            one.replaceAll((key, amount) -> amount / runs);
            return ((Ae2Provider) site.host()).holder.push(Ae2Grid.read((IPatternDetails) pattern), one, runs);
        }
    }

    // ── AE2's terminal that shows all patterns of a network ──

    @Override
    public @Nullable IGrid getGrid() {
        return node.getGrid();
    }

    @Override
    public InternalInventory getTerminalPatternInventory() {
        ItemSlots shelf = holder.shelf();
        return new BaseInternalInventory() {
            @Override
            public int size() {
                return shelf.size();
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                Key key = shelf.key(slot);
                return key == null ? ItemStack.EMPTY : key.handle(AEItemKey.class).toStack(shelf.count(slot));
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return shelf.takes(slot, Keys.of(AEItemKey.of(stack)));
            }

            @Override
            public void setItemDirect(int slot, ItemStack stack) {
                shelf.extract(slot, shelf.count(slot), false);
                if (!stack.isEmpty())
                    shelf.insert(slot, Keys.of(AEItemKey.of(stack)), 1, false);
            }
        };
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        return new PatternContainerGroup(AEItemKey.of(new ItemStack(block)), block.getName(), List.of());
    }
}
