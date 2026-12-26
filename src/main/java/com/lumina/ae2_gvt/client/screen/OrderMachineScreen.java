package com.lumina.ae2_gvt.client.screen;

import java.util.ArrayList;
import java.util.List;

import com.lumina.ae2_gvt.config.ClientConfig;
import com.lumina.ae2_gvt.menus.Menus;
import com.lumina.ae2_gvt.menus.OrderMachineMenu;
import com.lumina.lmb.assembly.MachineStatus;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.util.ReadableNumberConverter;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * The controller GUI of the graviton collider and the space elevator: its state, and the power it takes; the recipes are in Jade. Background:
 * assets/ae2_gvt/textures/gui/graviton_collider.png (made by tools/graviton_collider_textures.py); layout:
 * assets/ae2/screens/graviton_collider.json, space_elevator.json.
 */
public class OrderMachineScreen extends AEBaseScreen<OrderMachineMenu> {
    private static final int TEXT = 0xFF413F54, WARN = 0xFF8A3E00;
    private static final float MIN_SCALE = 0.7f;

    /** the card */
    private static final int LINE_X = 12, LINE_W = 152, CARD_Y = 17, CARD_H = 48, LINE_H = 13;

    public OrderMachineScreen(OrderMachineMenu menu, Inventory playerInventory, Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);
        if (hasEffects())
            addToLeftToolbar(new EffectsToggleButton(ClientConfig.COLLIDER_EFFECTS));
    }

    private boolean hasEffects() {
        return menu.getType() == Menus.GRAVITON_COLLIDER.get();
    }

    /** Without buttons not the empty bar's edge either. */
    @Override
    protected boolean shouldAddToolbar() {
        return hasEffects();
    }

    @Override
    public void drawFG(GuiGraphics g, int offsetX, int offsetY, int mouseX, int mouseY) {
        super.drawFG(g, offsetX, offsetY, mouseX, mouseY);
        MachineStatus status = menu.status;
        Component power = Component.translatable("gui.ae2_gvt.large_factory.power", compact(status.energyPerTick()));
        boolean fine = status.state() == MachineStatus.State.IDLE || status.state() == MachineStatus.State.RUNNING;
        List<Component> lines = new ArrayList<>();
        lines.add(switch (status.state()) {
            case UNFORMED -> Component.translatable("gui.ae2_gvt.large_factory.unformed");
            case UNCONNECTED -> Component.translatable("gui.ae2_gvt.large_factory.unconnected");
            case IDLE -> Component.translatable("gui.ae2_gvt.large_factory.idle");
            case FULL -> Component.translatable("gui.ae2_gvt.collider.full");
            case LOW_POWER -> Component.translatable("gui.ae2_gvt.collider.low_power", power);
            case RUNNING -> Component.translatable("gui.ae2_gvt.fusion.status.running");
        });
        if (status.working() > 0 && status.lines() > 1)
            lines.add(Component.translatable("gui.ae2_gvt.space_elevator.at_once", status.working(), status.lines()));
        if (status.state() == MachineStatus.State.RUNNING)
            lines.add(power);
        for (int i = 0; i < lines.size(); i++)
            line(g, lines.get(i), firstLine(lines.size()) + i * LINE_H, i == 0 && !fine ? WARN : TEXT);
    }

    /** The lines are in the middle of the card. */
    private static int firstLine(int lines) {
        return CARD_Y + (CARD_H - lines * LINE_H) / 2 + 3;
    }

    private static String compact(long amount) {
        return amount < 10_000 ? Long.toString(amount) : ReadableNumberConverter.format(amount, 4);
    }

    /** A line of text, smaller where a language needs it. */
    private void line(GuiGraphics g, Component text, int y, int colour) {
        String shown = text.getString();
        float scale = Math.min(1, Math.max(MIN_SCALE, LINE_W / (float) Math.max(1, font.width(shown))));
        if (font.width(shown) * scale > LINE_W + 0.5f)
            shown = font.plainSubstrByWidth(shown, (int) (LINE_W / scale) - font.width("…")) + "…";
        g.pose().pushPose();
        g.pose().translate(LINE_X, y + (1 - scale) * 4, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, shown, 0, 0, colour, false);
        g.pose().popPose();
    }

    // ── mouse ──

    @Override
    protected void renderTooltip(GuiGraphics g, int x, int y) {
        int mx = x - leftPos, my = y - topPos;
        if (menu.status.state() == MachineStatus.State.UNCONNECTED && mx >= LINE_X && mx < LINE_X + LINE_W && my >= CARD_Y && my < CARD_Y + CARD_H)
            drawTooltip(g, x, y, List.of(Component.translatable(menu.connectHint())));
        else
            super.renderTooltip(g, x, y);
    }
}
