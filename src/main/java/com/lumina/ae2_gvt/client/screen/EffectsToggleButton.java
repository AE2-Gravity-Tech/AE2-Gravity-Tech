package com.lumina.ae2_gvt.client.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Left-toolbar button that turns a machine's drawn effects on or off. The setting is the player's own (the client config),
 * so it changes every machine of that kind on this computer and nobody else's view. Off is told by a slash over the
 * star and by the tooltip, not by colour.
 */
public class EffectsToggleButton extends Button {
    /** a four-pointed star */
    private static final String[] STAR = {
            "...#....", "...#....", "..###...", "#######.", "..###...", "...#....", "...#....", "........"};

    private final ForgeConfigSpec.BooleanValue setting;

    public EffectsToggleButton(ForgeConfigSpec.BooleanValue setting) {
        super(0, 0, 16, 16, Component.translatable("gui.ae2_gvt.effects"), b -> {
            setting.set(!setting.get());
            setting.save();
        }, supplier -> supplier.get());
        this.setting = setting;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean on = setting.get();
        // the tooltip follows the setting, which the config file can change too
        setTooltip(Tooltip.create(Component.translatable(on ? "gui.ae2_gvt.effects.on" : "gui.ae2_gvt.effects.off")
                .append("\n").append(Component.translatable("gui.ae2_gvt.effects.hint").withStyle(ChatFormatting.GRAY))));
        g.pose().pushPose();
        g.pose().translate(0, 0, 10);
        g.fill(getX(), getY(), getX() + width, getY() + height, isHoveredOrFocused() ? 0xFFA082F0 : 0xFF4E4474);
        g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, isHoveredOrFocused() ? 0xFF2C2642 : 0xFF1E1C2C);
        int ink = on ? 0xFFDEDEEA : 0xFF6E6C80;
        for (int row = 0; row < 8; row++)
            for (int col = 0; col < 8; col++)
                if (STAR[row].charAt(col) == '#')
                    g.fill(getX() + 4 + col, getY() + 4 + row, getX() + 5 + col, getY() + 5 + row, ink);
        if (!on)
            for (int i = 0; i < 10; i++)
                g.fill(getX() + 3 + i, getY() + 12 - i, getX() + 4 + i, getY() + 13 - i, 0xFFDEDEEA);
        g.pose().popPose();
    }
}
