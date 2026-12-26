package com.lumina.ae2_gvt.storage;

import com.lumina.ae2_gvt.config.ServerConfig;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import appeng.api.config.FuzzyMode;
import appeng.api.config.IncludeExclude;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.ICellHandler;
import appeng.api.storage.cells.ICellWorkbenchItem;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.UpgradeInventories;
import appeng.api.upgrades.Upgrades;
import appeng.core.AEConfig;
import appeng.core.definitions.AEItems;
import appeng.core.localization.GuiText;
import appeng.core.localization.PlayerMessages;
import appeng.core.localization.Tooltips;
import appeng.items.AEBaseItem;
import appeng.items.contents.CellConfig;
import appeng.items.storage.StorageCellTooltipComponent;
import appeng.util.ConfigInventory;
import appeng.util.InteractionUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A storage cell for keys of every type: items, fluids, FE, gravitons and what other mods add. Not AE2's BasicStorageCell, which
 * is of one type and whose inventory AE2 would open; for the player it works the same.
 */
public final class UniversalCell extends AEBaseItem implements ICellWorkbenchItem {
    static int maxTypes() {
        return ServerConfig.of(ServerConfig.CELL_TYPES);
    }
    private static final String FUZZY_MODE = "FuzzyMode";

    private final ItemLike component;
    private final double idleDrain;
    private final int kilobytes;

    UniversalCell(Properties properties, ItemLike component, double idleDrain, int kilobytes) {
        super(properties.stacksTo(1));
        this.component = component;
        this.idleDrain = idleDrain;
        this.kilobytes = kilobytes;
    }

    double idleDrain() {
        return idleDrain;
    }

    long totalBytes() {
        return kilobytes * 1024L;
    }

    /** A 512th of the cell: as in AE2's cells, all the types there can be take about half of it. */
    int bytesPerType() {
        return kilobytes * 2;
    }

    /** Item colour of the light, as AE2's cells have it. */
    public static int getColor(ItemStack stack, int tintIndex) {
        return tintIndex == 1 && stack.getItem() instanceof UniversalCell cell
                ? UniversalCellInventory.status(cell, stack).getStateColor() : 0xFFFFFF;
    }

    // ── cell workbench ──

    @Override
    public IUpgradeInventory getUpgrades(ItemStack stack) {
        return UpgradeInventories.forItem(stack, 4);
    }

    @Override
    public ConfigInventory getConfigInventory(ItemStack stack) {
        return CellConfig.create(stack);
    }

    @Override
    public FuzzyMode getFuzzyMode(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(FUZZY_MODE)) {
            try {
                return FuzzyMode.valueOf(tag.getString(FUZZY_MODE));
            } catch (IllegalArgumentException ignored) {
                // not a mode: the default
            }
        }
        return FuzzyMode.IGNORE_ALL;
    }

    @Override
    public void setFuzzyMode(ItemStack stack, FuzzyMode mode) {
        stack.getOrCreateTag().putString(FUZZY_MODE, mode.name());
    }

    // ── tooltip, as AE2's cells ──

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.ae2_gvt.universal_cell.tooltip").withStyle(ChatFormatting.GRAY));
        var cell = new UniversalCellInventory(this, stack, null);
        lines.add(Tooltips.bytesUsed(cell.usedBytes(), totalBytes()));
        lines.add(Tooltips.typesUsed(cell.storedTypes(), maxTypes()));
        if (cell.isPartitioned()) {
            Component list = (cell.partitionMode() == IncludeExclude.WHITELIST ? GuiText.Included : GuiText.Excluded).text();
            Component match = (cell.isFuzzy() ? GuiText.Fuzzy : GuiText.Precise).text();
            lines.add(GuiText.Partitioned.withSuffix(" - ").append(list).append(" ").append(match));
        }
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        List<ItemStack> upgrades = new ArrayList<>();
        if (AEConfig.instance().isTooltipShowCellUpgrades())
            getUpgrades(stack).forEach(upgrades::add);
        List<GenericStack> content = new ArrayList<>();
        boolean more = false;
        if (AEConfig.instance().isTooltipShowCellContent()) {
            for (var entry : new UniversalCellInventory(this, stack, null).getAvailableStacks())
                content.add(new GenericStack(entry.getKey(), entry.getLongValue()));
            content.sort(Comparator.comparingLong(GenericStack::amount).reversed());
            int shown = AEConfig.instance().getTooltipMaxCellContentShown();
            more = content.size() > shown;
            if (more)
                content.subList(shown, content.size()).clear();
        }
        return Optional.of(new StorageCellTooltipComponent(upgrades, content, more, true));
    }

    // ── sneak-use an empty one to take it apart ──

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        disassemble(player.getItemInHand(hand), level, player);
        return new InteractionResultHolder<>(InteractionResult.sidedSuccess(level.isClientSide()), player.getItemInHand(hand));
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return disassemble(stack, context.getLevel(), context.getPlayer())
                ? InteractionResult.sidedSuccess(context.getLevel().isClientSide())
                : InteractionResult.PASS;
    }

    private boolean disassemble(ItemStack stack, Level level, Player player) {
        if (player == null || !InteractionUtil.isInAlternateUseMode(player))
            return false;
        List<ItemStack> parts = List.of(new ItemStack(UniversalCells.HOUSING.get()), new ItemStack(component));
        var inventory = player.getInventory();
        if (inventory.getSelected() != stack)
            return false;
        if (!new UniversalCellInventory(this, stack, null).canFitInsideCell()) {
            player.displayClientMessage(PlayerMessages.OnlyEmptyCellsCanBeDisassembled.text(), true);
            return false;
        }
        List<ItemStack> cards = new ArrayList<>();
        getUpgrades(stack).forEach(cards::add);
        inventory.setItem(inventory.selected, ItemStack.EMPTY);
        for (ItemStack part : parts)
            inventory.placeItemBackInInventory(part.copy());
        cards.forEach(inventory::placeItemBackInInventory);
        return true;
    }

    /** Lets AE2 open the cells and put cards in them (during common setup). */
    public static void register() {
        StorageCells.addCellHandler(new Handler());
        for (UniversalCells.Tier t : UniversalCells.Tier.values()) {
            for (var card : List.of(AEItems.FUZZY_CARD, AEItems.INVERTER_CARD, AEItems.EQUAL_DISTRIBUTION_CARD, AEItems.VOID_CARD))
                Upgrades.add(card, t.cell().get(), 1, "item.ae2_gvt.universal_cell");
        }
    }

    private static final class Handler implements ICellHandler {
        @Override
        public boolean isCell(ItemStack stack) {
            return stack.getItem() instanceof UniversalCell;
        }

        @Override
        public StorageCell getCellInventory(ItemStack stack, ISaveProvider host) {
            return stack.getItem() instanceof UniversalCell cell ? new UniversalCellInventory(cell, stack, host) : null;
        }
    }
}
