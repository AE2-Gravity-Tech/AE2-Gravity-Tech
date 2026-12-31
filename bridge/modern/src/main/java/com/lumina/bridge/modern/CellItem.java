package com.lumina.bridge.modern;

import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.config.IncludeExclude;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.CellState;
import appeng.api.storage.cells.ICellHandler;
import appeng.api.storage.cells.ICellWorkbenchItem;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.UpgradeInventories;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.core.localization.GuiText;
import appeng.core.localization.Tooltips;
import appeng.items.contents.CellConfig;
import appeng.items.storage.StorageCellTooltipComponent;
import appeng.util.ConfigInventory;
import appeng.util.prioritylist.IPartitionList;
import com.lumina.bridge.content.Cell;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.IBigStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
//? if <26.1
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** An item with a {@link Cell}. */
public final class CellItem extends Item implements ICellWorkbenchItem {
    private static final int CARDS = 4, SHOWN = 5;
    static final List<CellItem> ALL = new ArrayList<>();
    final Cell cell;

    CellItem(Cell cell, Properties properties) {
        super(properties);
        this.cell = cell;
        ALL.add(this);
    }

    public static List<CellItem> all() {
        return ALL;
    }

    /** Which of AE2's cells it looks like in a drive. */
    public String look() {
        return cell.look();
    }

    /** Lets AE2 open the cells and put cards in them; once all items are there. */
    static void start() {
        StorageCells.addCellHandler(new ICellHandler() {
            @Override
            public boolean isCell(ItemStack stack) {
                return stack.getItem() instanceof CellItem;
            }

            @Override
            public @Nullable StorageCell getCellInventory(ItemStack stack, @Nullable ISaveProvider host) {
                return stack.getItem() instanceof CellItem ? open(stack, host) : null;
            }
        });
        for (CellItem each : ALL)
            if (each.cell.cards() != null)
                for (var card : List.of(AEItems.FUZZY_CARD, AEItems.INVERTER_CARD, AEItems.EQUAL_DISTRIBUTION_CARD, AEItems.VOID_CARD))
                    Upgrades.add(card, each, 1, each.cell.cards());
    }

    static @Nullable Inside open(ItemStack stack, @Nullable ISaveProvider host) {
        Held held = new Held((CellItem) stack.getItem(), stack, host);
        Cell.Open open = held.item.cell.open(held);
        return open == null ? null : new Inside(held, open);
    }

    // ── what AE2 sees ──

    static final class Inside implements StorageCell {
        private final Held held;
        final Cell.Open open;

        private Inside(Held held, Cell.Open open) {
            this.held = held;
            this.open = open;
        }

        @Override
        public CellState getStatus() {
            return switch (open.state()) {
                case EMPTY -> CellState.EMPTY;
                case SOME -> CellState.NOT_EMPTY;
                case NO_NEW -> CellState.TYPES_FULL;
                case FULL -> CellState.FULL;
            };
        }

        @Override
        public double getIdleDrain() {
            return held.item.cell.drain();
        }

        @Override
        public boolean canFitInsideCell() {
            return open.state() == Cell.State.EMPTY || open.exact() != null;     // such a one is only a number: what it holds is in the world
        }

        @Override
        public void persist() {
            held.save();
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            return open.insert(Keys.of(what), amount, mode == Actionable.SIMULATE);
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            return open.extract(Keys.of(what), amount, mode == Actionable.SIMULATE);
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            list(open, out);
        }

        @Override
        public Component getDescription() {
            return held.stack.getHoverName();
        }

        /** As the engine counts it; it tells AE2, which keeps a list of what there is. */
        @Nullable IBigStorage exact() {
            return open.exact() == null ? null : new Exact(open.exact(), held.host);
        }
    }

    /** Several add to the same count: it stops at its end. */
    static void list(Contents from, KeyCounter out) {
        from.forEach((key, amount) -> {
            AEKey what = Keys.toAe(key);
            long there = out.get(what), sum = there + amount;
            out.set(what, sum < 0 ? Long.MAX_VALUE : sum);
        });
    }

    private record Exact(IBigStorage in, @Nullable ISaveProvider host) implements IBigStorage {
        private BigInteger tell(BigInteger moved, boolean simulate) {
            IGridNode node = !simulate && moved.signum() > 0 && host instanceof IActionHost drive ? drive.getActionableNode() : null;
            if (node != null && node.getGrid() != null)
                node.getGrid().getStorageService().invalidateCache();
            return moved;
        }

        @Override
        public BigInteger getAmount(Key key) {
            return in.getAmount(key);
        }

        @Override
        public BigInteger insertBig(Key key, BigInteger amount, boolean simulate) {
            return tell(in.insertBig(key, amount, simulate), simulate);
        }

        @Override
        public BigInteger extractBig(Key key, BigInteger amount, boolean simulate) {
            return tell(in.extractBig(key, amount, simulate), simulate);
        }

        @Override
        public void forEachStored(BiConsumer<Key, BigInteger> action) {
            in.forEachStored(action);
        }
    }

    // ── what the cell sees ──

    private static final class Held implements Cell.Held, Cell.Rules {
        private final CellItem item;
        private final ItemStack stack;
        private final @Nullable ISaveProvider host;
        private final Map<Key, Long> amounts = new LinkedHashMap<>();
        private final IPartitionList list;
        private final int listed;
        private final boolean fuzzy, inverted, shares, voids;
        private boolean unsaved;

        Held(CellItem item, ItemStack stack, @Nullable ISaveProvider host) {
            this.item = item;
            this.stack = stack;
            this.host = host;
            IUpgradeInventory cards = item.getUpgrades(stack);
            fuzzy = cards.isInstalled(AEItems.FUZZY_CARD);
            inverted = cards.isInstalled(AEItems.INVERTER_CARD);
            shares = cards.isInstalled(AEItems.EQUAL_DISTRIBUTION_CARD);
            voids = cards.isInstalled(AEItems.VOID_CARD);
            var builder = IPartitionList.builder();
            var named = item.getConfigInventory(stack).keySet();
            if (fuzzy)
                builder.fuzzyMode(item.getFuzzyMode(stack));
            builder.addAll(named);
            list = builder.build();
            listed = named.size();
            //? if >=1.21 {
            for (GenericStack each : stack.getOrDefault(appeng.api.ids.AEComponents.STORAGE_CELL_INV, List.<GenericStack>of()))
                amounts.merge(Keys.of(each.what()), each.amount(), Long::sum);
            //?} else {
            /*for (Data each : ToolItem.read(stack).getList(STORED)) {
                Key key = new ModernItems().read(each.getData("key"));
                if (key != null)
                    amounts.merge(key, each.getLong("n"), Long::sum);
            }
            *///?}
        }

        //? if <1.21
        /*private static final String STORED = "stored";*/

        private void save() {
            if (!unsaved)
                return;
            unsaved = false;
            //? if >=1.21 {
            List<GenericStack> out = new ArrayList<>();
            amounts.forEach((key, amount) -> out.add(new GenericStack(Keys.toAe(key), amount)));
            if (out.isEmpty())
                stack.remove(appeng.api.ids.AEComponents.STORAGE_CELL_INV);
            else
                stack.set(appeng.api.ids.AEComponents.STORAGE_CELL_INV, out);
            //?} else {
            /*com.lumina.bridge.data.DataList out = new com.lumina.bridge.data.DataList();
            amounts.forEach((key, amount) -> out.add(new Data().put("key", new ModernItems().write(key)).putLong("n", amount)));
            if (out.size() == 0)
                stack.removeTagKey(STORED);
            else
                stack.getOrCreateTag().put(STORED, com.lumina.bridge.data.Nbt.toNbt(new Data().put(STORED, out)).get(STORED));
            *///?}
        }

        @Override
        public void changed() {
            if (host != null)
                host.saveChanges();     // it asks for persist when it is saved itself
            else
                save();
        }

        @Override
        public Map<Key, Long> amounts() {
            return Collections.unmodifiableMap(amounts);
        }

        @Override
        public void set(Key key, long amount) {
            if (amount > 0)
                amounts.put(key, amount);
            else
                amounts.remove(key);
            unsaved = true;
            changed();
        }

        @Override
        public Cell.Rules rules() {
            return this;
        }

        @Override
        public int perByte(Key key) {
            return Keys.toAe(key).getType().getAmountPerByte();
        }

        @Override
        public Object sort(Key key) {
            return Keys.toAe(key).getType();
        }

        @Override
        public boolean mayHold(Key key) {
            StorageCell inner = Keys.toAe(key) instanceof AEItemKey other && other.getItem() instanceof ICellWorkbenchItem ? StorageCells.getCellInventory(other.toStack(), null) : null;
            return inner == null || inner.canFitInsideCell();
        }

        @Override
        public Data data() {
            return ToolItem.read(stack);
        }

        @Override
        public void remember(Data data) {
            ToolItem.write(stack, data);
            if (host != null)
                host.saveChanges();
        }

        @Override
        public boolean lets(Key key) {
            return list.matchesFilter(Keys.toAe(key), inverted ? IncludeExclude.BLACKLIST : IncludeExclude.WHITELIST);
        }

        @Override
        public int listed() {
            return listed;
        }

        @Override
        public boolean isInverted() {
            return inverted;
        }

        @Override
        public boolean isFuzzy() {
            return fuzzy;
        }

        @Override
        public boolean shares() {
            return shares;
        }

        @Override
        public boolean voids() {
            return voids;
        }
    }

    // ── the cell workbench ──

    @Override
    public boolean isEditable(ItemStack stack) {
        return cell.isListed();
    }

    @Override
    public IUpgradeInventory getUpgrades(ItemStack stack) {
        return cell.cards() != null ? UpgradeInventories.forItem(stack, CARDS) : UpgradeInventories.empty();
    }

    @Override
    public ConfigInventory getConfigInventory(ItemStack stack) {
        return CellConfig.create(stack);
    }

    @Override
    public FuzzyMode getFuzzyMode(ItemStack stack) {
        //? if >=1.21 {
        return stack.getOrDefault(appeng.api.ids.AEComponents.STORAGE_CELL_FUZZY_MODE, FuzzyMode.IGNORE_ALL);
        //?} else {
        /*String mode = stack.getTag() == null ? "" : stack.getTag().getString(FUZZY);
        for (FuzzyMode each : FuzzyMode.values())
            if (each.name().equals(mode))
                return each;
        return FuzzyMode.IGNORE_ALL;
        *///?}
    }

    //? if <1.21
    /*private static final String FUZZY = "FuzzyMode";*/

    @Override
    public void setFuzzyMode(ItemStack stack, FuzzyMode mode) {
        //? if >=1.21 {
        stack.set(appeng.api.ids.AEComponents.STORAGE_CELL_FUZZY_MODE, mode);
        //?} else {
        /*stack.getOrCreateTag().putString(FUZZY, mode.name());
        *///?}
    }

    // ── what the player sees ──

    private void describe(ItemStack stack, Consumer<Component> lines) {
        for (Text line : cell.hint())
            lines.accept(ModernPlayer.component(line).copy().withStyle(ChatFormatting.GRAY));
        if (!cell.isListed())
            return;
        Held held = new Held(this, stack, null);
        Cell.Space space = cell.open(held).space();
        lines.accept(Tooltips.bytesUsed(space.used(), space.bytes()));
        lines.accept(Tooltips.typesUsed(space.types(), space.mostTypes()));
        if (held.listed > 0)
            lines.accept(GuiText.Partitioned.withSuffix(" - ").append((held.inverted ? GuiText.Excluded : GuiText.Included).text()).append(" ")
                    .append((held.fuzzy ? GuiText.Fuzzy : GuiText.Precise).text()));
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        List<GenericStack> content = new ArrayList<>();
        cell.gives().forEach(key -> content.add(new GenericStack(Keys.toAe(key), 1)));
        List<ItemStack> cards = new ArrayList<>();
        boolean more = false;
        if (cell.isListed()) {
            getUpgrades(stack).forEach(cards::add);
            new Held(this, stack, null).amounts.forEach((key, amount) -> content.add(new GenericStack(Keys.toAe(key), amount)));
            content.sort(Comparator.comparingLong(GenericStack::amount).reversed());
            more = content.size() > SHOWN;
            if (more)
                content.subList(SHOWN, content.size()).clear();
        }
        return content.isEmpty() && cards.isEmpty() ? Optional.empty() : Optional.of(new StorageCellTooltipComponent(cards, content, more, cell.gives().isEmpty()));
    }

    /** An empty one comes apart, with its cards. */
    private void takeApart(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof net.minecraft.server.level.ServerPlayer) || cell.parts().isEmpty() || !player.isShiftKeyDown())
            return;
        Inside inside = open(stack, null);
        if (inside == null || inside.open.state() != Cell.State.EMPTY) {
            //? if >=26.1 {
            /*player.sendOverlayMessage(Component.translatable("message.ae2_gvt.cell_not_empty"));
            *///?} else {
            player.displayClientMessage(Component.translatable("message.ae2_gvt.cell_not_empty"), true);
            //?}
            return;
        }
        List<ItemStack> out = new ArrayList<>();
        for (String part : cell.parts())
            out.add(new ModernItems().named(part).handle(AEItemKey.class).toStack());
        getUpgrades(stack).forEach(card -> out.add(card.copy()));
        stack.shrink(1);
        for (ItemStack each : out)
            if (!player.getInventory().add(each))
                net.minecraft.world.level.block.Block.popResource(player.level(), player.blockPosition(), each);
    }

    //? if >=26.1 {
    /*@Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        takeApart(player, hand);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        describe(stack, lines);
    }
    *///?} else {
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        takeApart(player, hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    //? if >=1.21 {
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
    //?} else {
    /*@Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
    *///?}
        describe(stack, lines::add);
    }
    //?}

    /** What a block of ours adds to its network ({@link com.lumina.bridge.network.NetworkNode.Source}). */
    record Added(Contents contents, Component name) implements MEStorage {
        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            return contents.insert(Keys.of(what), amount, mode == Actionable.SIMULATE);
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            return contents.extract(Keys.of(what), amount, mode == Actionable.SIMULATE);
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            list(contents, out);
        }

        @Override
        public Component getDescription() {
            return name;
        }
    }
}
