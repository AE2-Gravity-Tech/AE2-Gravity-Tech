package com.lumina.bridge.legacy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.PatternHolder;
import com.lumina.bridge.network.ProviderNode;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.port.PatternSite;
import com.lumina.bridge.port.PushBatcher;
import com.lumina.bridge.port.PushBatchers;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingProviderHelper;
import appeng.api.networking.events.MENetworkCraftingPatternChange;
import appeng.api.storage.data.IAEStack;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

/** The node of a block that offers patterns. */
//? if >=1.8 {
final class Ae2Provider extends Ae2Node implements ProviderNode, ICraftingProvider {
//?} else {
/*final class Ae2Provider extends Ae2Node implements ProviderNode, ICraftingProvider, appeng.api.util.IInterfaceViewable {
*///?}
    private static final int COLUMNS = 9;
    private final PatternHolder holder;
    private final TileEntity tile;
    /** by the pattern's item: AE2 and the engine ask often */
    private Map<Key, ICraftingPatternDetails> read = new LinkedHashMap<>();

    static {
        PushBatchers.register(new Batcher());
    }

    Ae2Provider(WorldServer world, Pos pos, Spec spec, PatternHolder holder, TileEntity tile) {
        super(world, pos, spec);
        this.holder = holder;
        this.tile = tile;
    }

    @Override
    public void patternsChanged() {
        if (!gone && node.getGrid() != null)
            node.getGrid().postEvent(new MENetworkCraftingPatternChange(this, node));
    }

    /** What one run takes; a pattern for a machine leaves no choice. */
    static Map<Key, Long> sum(ICraftingPatternDetails details) {
        Map<Key, Long> out = new LinkedHashMap<>();
        for (IAEStack<?> slot : Ae2Stacks.inputs(details))
            if (slot != null)
                out.merge(Ae2Stacks.key(slot), slot.getStackSize(), Long::sum);
        return out;
    }

    @Override
    public void provideCrafting(ICraftingProviderHelper to) {
        Map<Key, ICraftingPatternDetails> now = new LinkedHashMap<>();
        for (Key item : holder.patterns()) {
            ICraftingPatternDetails details = read.get(item);
            if (details == null && item.handle(Keys.ItemHandle.class) != null)
                details = Ae2Grid.pattern(Stacks.of(item, 1), world);
            if (details != null && !details.isCraftable()) {
                now.put(item, details);
                to.addCraftingOption(this, details);
            }
        }
        read = now;
    }

    @Override
    public boolean pushPattern(ICraftingPatternDetails details, InventoryCrafting materials) {
        return holder.push(Ae2Grid.read(details, world), sum(details), 1);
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
            return site.host() instanceof Ae2Provider ? Math.min(wanted, MOST) : 1;
        }

        @Override
        public boolean push(PatternSite site, Object pattern, List<Map<Key, Long>> inputs, long runs) {
            Ae2Provider to = (Ae2Provider) site.host();
            ICraftingPatternDetails details = (ICraftingPatternDetails) pattern;
            return to.holder.push(Ae2Grid.read(details, to.world), sum(details), runs);
        }
    }

    //? if <1.8 {
    /*// ── AE2's terminal that shows all patterns of a network ──

    @Override
    public int rows() {
        return (holder.shelf().size() + COLUMNS - 1) / COLUMNS;
    }

    @Override
    public int rowSize() {
        return COLUMNS;
    }

    @Override
    public net.minecraft.inventory.IInventory getPatterns() {
        ItemSlots shelf = holder.shelf();
        return new net.minecraft.inventory.InventoryBasic("patterns", false, shelf.size()) {
            @Override
            public ItemStack getStackInSlot(int slot) {
                Key key = shelf.key(slot);
                return key == null ? null : Stacks.of(key, shelf.count(slot));
            }

            @Override
            public ItemStack decrStackSize(int slot, int amount) {
                Key key = shelf.key(slot);
                int out = key == null ? 0 : shelf.extract(slot, amount, false);
                return out == 0 ? null : Stacks.of(key, out);
            }

            @Override
            public void setInventorySlotContents(int slot, ItemStack stack) {
                shelf.extract(slot, shelf.count(slot), false);
                if (!Stacks.isEmpty(stack))
                    shelf.insert(slot, Keys.of(stack), 1, false);
            }

            @Override
            public boolean isItemValidForSlot(int slot, ItemStack stack) {
                return !Stacks.isEmpty(stack) && shelf.takes(slot, Keys.of(stack));
            }

            @Override
            public int getInventoryStackLimit() {
                return 1;
            }
        };
    }

    @Override
    public String getName() {
        return tile.getBlockType().getUnlocalizedName() + ".name";
    }

    @Override
    public TileEntity getTileEntity() {
        return tile;
    }

    @Override
    public boolean shouldDisplay() {
        return true;
    }
    *///?}
}
