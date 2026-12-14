package com.lumina.ae2_gvt.client.screen;


import org.jetbrains.annotations.Nullable;

import com.lumina.ae2_gvt.terminal.TwinStarPatternTermMenu;
import com.lumina.ae2_gvt.items.DispatchMarker;
import com.lumina.twinstar.algorithm.ae2.PatternOutputGuiSlots;

import appeng.api.stacks.GenericStack;
import appeng.client.gui.AESubScreen;
import appeng.client.gui.Icon;
import appeng.client.gui.NumberEntryType;
import appeng.client.gui.me.common.ClientDisplaySlot;
import appeng.client.gui.widgets.NumberEntryWidget;
import appeng.client.gui.widgets.TabButton;
import appeng.core.localization.GuiText;
import appeng.core.sync.packets.InventoryActionPacket;
import appeng.helpers.InventoryAction;
import appeng.menu.SlotSemantics;
import com.google.common.primitives.Longs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;

/**
 * AE2's amount dialog of a processing output slot (same layout and behaviour as AE2's
 * {@code SetProcessingPatternAmountScreen}) with an advanced part under it, shown or hidden by its button: the GUI slot
 * the product is taken from, whether it counts as done on dispatch, the marker and NBT. Positions from
 * assets/ae2/screens/ae2_gvt_output_amount.json.
 */
public class SetOutputAmountScreen extends AESubScreen<TwinStarPatternTermMenu, TwinStarPatternTermScreen> {
    private static final int TEXT = 0x404040;

    private final NumberEntryWidget amount;
    private final GenericStack currentStack;
    private final Slot slot;
    private final int outputIndex;
    private final boolean advanced;
    private final net.minecraft.client.gui.components.Button save;
    /** the slot of the machine's GUI the product is taken out of (0 = any result slot) */
    private int guiSlot;
    private final @Nullable net.minecraft.client.gui.components.Button guiLess, guiMore;
    private final @Nullable net.minecraft.client.gui.components.Button marker;

    public SetOutputAmountScreen(TwinStarPatternTermScreen parent, GenericStack currentStack, Slot slot, int outputIndex) {
        this(parent, currentStack, slot, outputIndex, parent.getMenu().getOutputGuiSlot(outputIndex), false);
    }

    private SetOutputAmountScreen(TwinStarPatternTermScreen parent, GenericStack currentStack, Slot slot, int outputIndex,
                                  int guiSlot, boolean advanced) {
        super(parent, advanced ? "/screens/ae2_gvt_output_amount_advanced.json" : "/screens/ae2_gvt_output_amount.json");
        this.advanced = advanced;
        this.guiSlot = guiSlot;
        this.currentStack = currentStack;
        this.slot = slot;
        this.outputIndex = outputIndex;
        save = widgets.addButton("save", GuiText.Set.text(), this::confirm);
        ItemStack icon = getMenu().getHost().getMainMenuIcon();
        widgets.add("back", new TabButton(Icon.ARROW_LEFT, icon.getHoverName(), btn -> returnToParent()));
        amount = widgets.addNumberEntryWidget("amountToStock", NumberEntryType.of(currentStack.what()));
        ((AmountEntry) amount).ae2_gvt$enableAmounts();
        amount.setLongValue(currentStack.amount());
        amount.setMaxValue(getMaxAmount());
        amount.setTextFieldStyle(style.getWidget("amountToStockInput"));
        amount.setMinValue(0);
        amount.setHideValidationIcon(true);
        amount.setOnConfirm(this::confirm);
        addClientSideSlot(new ClientDisplaySlot(currentStack), SlotSemantics.MACHINE_OUTPUT);

        widgets.addButton("advanced", Component.translatable(advanced ? "ae2_gvt.pattern.advanced.hide" : "ae2_gvt.pattern.advanced.show"),
                this::toggleAdvanced);
        if (advanced) {
            var guiField = new SmallAmountField(widgets.addTextField("guiSlotField"), guiSlot, 0,
                    PatternOutputGuiSlots.MAX, value -> {
                        this.guiSlot = value;
                        getMenu().setOutputGuiSlot(outputIndex, value);
                    });
            guiLess = widgets.addButton("guiSlotLess", Component.literal("-"), () -> guiField.move(-1));
            guiMore = widgets.addButton("guiSlotMore", Component.literal("+"), () -> guiField.move(1));
            Tooltip guiHint = Tooltip.create(Component.translatable("ae2_gvt.pattern.gui_slot_out.hint"));
            guiLess.setTooltip(guiHint);
            guiMore.setTooltip(guiHint);
            IgnoreNbt.add(widgets, getMenu(), outputIndex, true);
            // done on dispatch: the run counts as finished once its materials are in the machine (a marker always does)
            boolean isMarker = DispatchMarker.is(currentStack.what());
            appeng.client.gui.widgets.AECheckbox[] done = new appeng.client.gui.widgets.AECheckbox[1];
            done[0] = widgets.addCheckbox("dispatchDone", Component.translatable("ae2_gvt.pattern.done"),
                    () -> getMenu().setOutputDone(outputIndex, done[0].isSelected()));
            done[0].setSelected(getMenu().isOutputDone(outputIndex));
            done[0].active = !isMarker;
            done[0].setTooltip(Tooltip.create(Component.translatable(isMarker ? "ae2_gvt.pattern.done.marker" : "ae2_gvt.pattern.done.tip")));
            marker = widgets.addButton("useMarker", Component.translatable("ae2_gvt.pattern.marker"), this::useMarker);
            marker.active = !isMarker;
            marker.setTooltip(Tooltip.create(Component.translatable("ae2_gvt.pattern.marker.tip")));
        } else {
            guiLess = guiMore = null;
            marker = null;
        }
    }

    /** The product becomes the dispatch marker (the amount stays); the dialog closes, as what it would set no longer applies. */
    private void useMarker() {
        getMenu().useMarker(outputIndex);
        returnToParent();
    }

    /** The same dialog in its other layout, with the amount typed so far. */
    private void toggleAdvanced() {
        long value = amount.getLongValue().orElse(currentStack.amount());
        GenericStack stack = new GenericStack(currentStack.what(), Math.max(1, value));
        TwinStarPatternTermScreen parent = getParent();
        returnToParent();
        parent.openDialog(new SetOutputAmountScreen(parent, stack, slot, outputIndex, guiSlot, !advanced));
    }

    @Override
    protected void init() {
        super.init();
        setSlotsHidden(SlotSemantics.TOOLBOX, true);
    }

    @Override
    public void drawFG(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY) {
        super.drawFG(guiGraphics, offsetX, offsetY, mouseX, mouseY);
        if (!advanced) {
            return;
        }
        guiGraphics.drawString(font, "GUI", 84, 100, TEXT, false);
    }

    private void confirm() {
        amount.getLongValue().ifPresent(value -> {
            value = Longs.constrainToRange(value, 0, getMaxAmount());
            GenericStack stack = value <= 0 ? null : new GenericStack(currentStack.what(), value);
            appeng.core.sync.network.NetworkHandler.instance().sendToServer(new InventoryActionPacket(InventoryAction.SET_FILTER, slot.index,
                    GenericStack.wrapInItemStack(stack)));
            if (stack != null) {
                getMenu().setOutputGuiSlot(outputIndex, guiSlot);
            }
            returnToParent();
        });
    }

    private long getMaxAmount() {
        return 999999L * currentStack.what().getAmountPerUnit();
    }
}
