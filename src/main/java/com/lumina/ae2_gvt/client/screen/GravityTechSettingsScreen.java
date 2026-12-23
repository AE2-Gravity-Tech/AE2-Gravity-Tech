package com.lumina.ae2_gvt.client.screen;

import com.lumina.ae2_gvt.config.ClientConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * The look of this mod on the player's own computer, opened from the video settings
 * ({@code VideoSettingsButton}). Every change is saved and seen at once.
 */
public class GravityTechSettingsScreen extends Screen {
    private static final int ROW_WIDTH = 210, ROW_HEIGHT = 24;

    private final Screen parent;
    private int row;

    public GravityTechSettingsScreen(Screen parent) {
        super(Component.translatable("gui.ae2_gvt.video"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        row = height / 6 + 12;
        toggle("collector", ClientConfig.COLLECTOR_EFFECTS);
        toggle("hub", ClientConfig.HUB_EFFECTS);
        toggle("fusion", ClientConfig.FUSION_EFFECTS);
        detail("hole_detail", ClientConfig.HOLE_DETAIL);
        detail("hub_detail", ClientConfig.HUB_DETAIL);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds((width - ROW_WIDTH) / 2, row + 8, ROW_WIDTH, 20).build());
    }

    private void toggle(String name, ForgeConfigSpec.BooleanValue value) {
        String key = "gui.ae2_gvt.video." + name;
        addRenderableWidget(CycleButton.onOffBuilder(value.get())
                .withTooltip(on -> Tooltip.create(Component.translatable(key + ".hint")))
                .create((width - ROW_WIDTH) / 2, row, ROW_WIDTH, 20, Component.translatable(key), (button, on) -> {
                    value.set(on);
                    value.save();
                }));
        row += ROW_HEIGHT;
    }

    private void detail(String name, ForgeConfigSpec.IntValue value) {
        String key = "gui.ae2_gvt.video." + name;
        addRenderableWidget(CycleButton.<Integer>builder(level -> Component.translatable("gui.ae2_gvt.video.level." + level)
                        .withStyle(level == 0 ? ChatFormatting.GRAY : ChatFormatting.WHITE))
                .withValues(0, 1, 2)
                .withInitialValue(value.get())
                .withTooltip(level -> Tooltip.create(Component.translatable(key + ".hint")))
                .create((width - ROW_WIDTH) / 2, row, ROW_WIDTH, 20, Component.translatable(key), (button, level) -> {
                    value.set(level);
                    value.save();
                }));
        row += ROW_HEIGHT;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, height / 6 - 8, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
