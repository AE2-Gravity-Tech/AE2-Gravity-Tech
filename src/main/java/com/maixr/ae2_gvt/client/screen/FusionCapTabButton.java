package com.maixr.ae2_gvt.client.screen;

import com.lumina.ae2_gvt.AE2GravityTech;

import appeng.client.gui.Icon;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.widgets.TabButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The fusion controller's target-temperature tab, with the pack's own 16x16 "max" icon
 * instead of AE2's level-energy icon. Everything else (tab background, hit box, tooltip,
 * click handling) stays identical to a regular {@link TabButton}.
 */
public final class FusionCapTabButton extends TabButton {
    private static final Blitter ICON = Blitter.texture(
            ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "textures/gui/fusion_max_temperature.png"), 16, 16);

    public FusionCapTabButton(Component message, OnPress onPress) {
        super(Icon.LEVEL_ENERGY, message, onPress);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!visible)
            return;
        Icon backdrop = switch (getStyle()) {
            case CORNER -> isFocused() ? Icon.TAB_BUTTON_BACKGROUND_BORDERLESS_FOCUS : Icon.TAB_BUTTON_BACKGROUND_BORDERLESS;
            case BOX -> isFocused() ? Icon.TAB_BUTTON_BACKGROUND_FOCUS : Icon.TAB_BUTTON_BACKGROUND;
            case HORIZONTAL -> isFocused() ? Icon.HORIZONTAL_TAB_FOCUS
                    : (isSelected() ? Icon.HORIZONTAL_TAB_SELECTED : Icon.HORIZONTAL_TAB);
        };
        if (!isDisableBackground())
            backdrop.getBlitter().dest(getX(), getY()).blit(graphics);
        int iconX = switch (getStyle()) {
            case CORNER -> 1;
            case BOX -> 2;
            case HORIZONTAL -> 3;
        };
        int iconY = switch (getStyle()) {
            case CORNER -> 1;
            case BOX -> 2;
            case HORIZONTAL -> 3;
        };
        ICON.dest(getX() + iconX, getY() + iconY - 1).blit(graphics);
    }
}
