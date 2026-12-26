package com.lumina.ae2_gvt.client.screen;

import java.util.List;
import java.util.Locale;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.client.renderer.FusionPlasmaRenderer;
import com.lumina.ae2_gvt.menus.FusionControllerMenu;
import com.lumina.ae2_gvt.menus.FusionStatus;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.TabButton;
import appeng.util.ReadableNumberConverter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 核融合控制器 GUI: no slots of its own, for materials and products are in the tower's assemblies. Background:
 * assets/ae2_gvt/textures/gui/fusion_controller.png (tools/fusion_gui_texture.py); positions:
 * assets/ae2/screens/fusion_controller.json.
 * <ul>
 *   <li>top right: a tab to the target temperature ({@link FusionCapScreen}), as AE2's priority</li>
 *   <li>temperature bar: the plasma's colour path on a log scale, lit up to the current
 *       temperature; white line = current, dashed = where the cap will settle it, triangle = what
 *       the recipe needs</li>
 *   <li>the card: the state in words and the energy; the recipe is in Jade</li>
 * </ul>
 */
public class FusionControllerScreen extends AEBaseScreen<FusionControllerMenu> {
    private static final int TEXT = 0xFF413F54, WARN = 0xFF8A3E00;
    private static final float MIN_SCALE = 0.6f;
    private static final int TX0 = 12, TX1 = 219, TY0 = 20, TY1 = 29;
    private static final double LO = 1500, HI = 1_100_000;
    private static final int TEMP_Y = 37;

    /** in the card */
    private static final int LEFT = 13, RIGHT = 219, STATE_Y = 53, ENERGY_Y = 75;

    private static final Blitter THERMOMETER = Blitter.texture(
            ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "textures/gui/fusion_controller.png"), 256, 256).src(236, 0, 8, 12);

    public FusionControllerScreen(FusionControllerMenu menu, Inventory playerInventory, Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);
        addToLeftToolbar(new EffectsToggleButton(com.lumina.ae2_gvt.config.ClientConfig.FUSION_EFFECTS));
        widgets.add("setCap", new TabButton(ItemStack.EMPTY, Component.translatable("gui.ae2_gvt.fusion.cap"),
                btn -> switchToScreen(new FusionCapScreen(this))) {
            @Override
            public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
                super.renderWidget(g, mouseX, mouseY, partial);
                if (visible)
                    THERMOMETER.copy().dest(getX() + 6, getY() + 4).blit(g);
            }
        });
        if (menu.getToolbox().isPresent())
            widgets.add("toolbox", new appeng.client.gui.widgets.ToolboxPanel(style, menu.getToolbox().getName()));
        widgets.add("upgrades", new appeng.client.gui.widgets.UpgradesPanel(menu.getSlots(appeng.menu.SlotSemantics.UPGRADE),
                () -> appeng.api.upgrades.Upgrades.getTooltipLinesForMachine(com.lumina.ae2_gvt.blocks.Blocks.FUSION_CONTROLLER.get())));
    }

    /** Bar column for a temperature, on a log scale. */
    private static int tempX(double k) {
        k = Math.max(LO, Math.min(HI, k));
        return (int) Math.round(TX0 + Math.log(k / LO) / Math.log(HI / LO) * (TX1 - TX0));
    }

    @Override
    public void drawBG(GuiGraphics g, int ox, int oy, int mouseX, int mouseY, float partialTicks) {
        super.drawBG(g, ox, oy, mouseX, mouseY, partialTicks);
        long temp = menu.temperature;

        // temperature: the colour path, lit up to the current temperature
        for (int x = TX0; x <= TX1; x++) {
            double k = LO * Math.pow(HI / LO, (double) (x - TX0) / (TX1 - TX0));
            int c = FusionPlasmaRenderer.colour(k);
            if (k > temp) {
                c = mix(c, 0x28282f, 0.68);
            }
            g.fill(ox + x, oy + TY0, ox + x + 1, oy + TY1 + 1, 0xFF000000 | c);
        }
        int xt = tempX(temp);
        g.fill(ox + xt, oy + TY0 - 2, ox + xt + 1, oy + TY1 + 3, 0xFFFFFFFF);
        int xe = tempX(menu.equilibrium);
        for (int y = TY0; y <= TY1; y += 2) {
            g.fill(ox + xe, oy + y, ox + xe + 1, oy + y + 1, 0xFF14141A);
        }
        if (menu.status.need() > 0) {
            int xn = tempX(menu.status.need());
            for (int i = 0; i < 4; i++) {
                g.fill(ox + xn - i, oy + TY1 + 2 + i, ox + xn + i + 1, oy + TY1 + 3 + i, TEXT);
            }
        }
    }

    @Override
    public void drawFG(GuiGraphics g, int offsetX, int offsetY, int mouseX, int mouseY) {
        super.drawFG(g, offsetX, offsetY, mouseX, mouseY);
        FusionStatus status = menu.status;
        boolean fine = switch (status.state()) {
            case IDLE, HEATING, RUNNING -> true;
            default -> false;
        };
        line(g, Component.literal(full(menu.temperature) + " K"), TX0, TEMP_Y, 100, 0, TEXT);
        if (status.need() > 0)
            line(g, Component.translatable("gui.ae2_gvt.fusion.recipe_need", full(status.need())), TX1 + 1, TEMP_Y, 100, 1, TEXT);

        state(g, Component.translatable(switch (status.state()) {
            case UNFORMED -> "gui.ae2_gvt.large_factory.unformed";
            case UNCONNECTED -> "gui.ae2_gvt.large_factory.unconnected";
            case FULL -> "gui.ae2_gvt.collider.full";
            case IDLE -> "gui.ae2_gvt.fusion.idle";
            case HEATING, TOO_COLD, RUNNING -> "gui.ae2_gvt.fusion.status." + status.state().name().toLowerCase(Locale.ROOT);
        }), fine ? TEXT : WARN);
        if (status.state() != FusionStatus.State.UNFORMED) {
            line(g, Component.translatable("gui.ae2_gvt.fusion.in", compact(status.energyIn())), LEFT, ENERGY_Y, 100, 0, TEXT);
            line(g, Component.translatable("gui.ae2_gvt.fusion.out", compact(status.energyOut())), RIGHT, ENERGY_Y, 100, 1, TEXT);
        }
    }

    private static String compact(long amount) {
        return amount < 10_000 ? Long.toString(amount) : ReadableNumberConverter.format(amount, 4);
    }

    private static String full(long amount) {
        return String.format("%,d", amount);
    }

    /** A line of text, smaller where a language needs it; {@code align}: 0 begins at x, 1 ends there, a half is in the middle of it. */
    private void line(GuiGraphics g, Component text, float x, float y, int width, float align, int colour) {
        String shown = text.getString();
        float scale = Math.min(1, Math.max(MIN_SCALE, width / (float) Math.max(1, font.width(shown))));
        if (font.width(shown) * scale > width + 0.5f)
            shown = font.plainSubstrByWidth(shown, (int) (width / scale) - font.width("…")) + "…";
        draw(g, Component.literal(shown).getVisualOrderText(), x - font.width(shown) * scale * align, y + (1 - scale) * 4, scale, colour);
    }

    private void draw(GuiGraphics g, FormattedCharSequence text, float x, float y, float scale, int colour) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, colour, false);
        g.pose().popPose();
    }

    /** Across the card. */
    private void state(GuiGraphics g, Component text, int colour) {
        List<FormattedCharSequence> lines = font.split(text, RIGHT - LEFT);
        for (int i = 0; i < Math.min(2, lines.size()); i++)
            draw(g, lines.get(i), (LEFT + RIGHT - font.width(lines.get(i))) / 2f, STATE_Y + (lines.size() == 1 ? 5 : i * 10), 1, colour);
    }

    private static int mix(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xff) + (((b >> 16) & 0xff) - ((a >> 16) & 0xff)) * t);
        int g = (int) Math.round(((a >> 8) & 0xff) + (((b >> 8) & 0xff) - ((a >> 8) & 0xff)) * t);
        int bl = (int) Math.round((a & 0xff) + ((b & 0xff) - (a & 0xff)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int x, int y) {
        int mx = x - leftPos, my = y - topPos;
        FusionStatus status = menu.status;
        List<Component> lines = null;
        if (mx >= TX0 - 1 && mx <= TX1 + 1 && my >= TY0 - 2 && my <= TY1 + 6) {
            Component now = Component.translatable("gui.ae2_gvt.fusion.temperature", full(menu.temperature)),
                    goal = Component.translatable("gui.ae2_gvt.fusion.equilibrium", full(menu.equilibrium));
            lines = status.need() <= 0 ? List.of(now, goal)
                    : List.of(now, goal, Component.translatable("gui.ae2_gvt.fusion.need", full(status.need())));
        } else if (status.state() != FusionStatus.State.UNFORMED && my >= ENERGY_Y - 1 && my < ENERGY_Y + 10 && mx >= LEFT && mx < RIGHT) {
            lines = List.of(mx < (LEFT + RIGHT) / 2 ? Component.translatable("gui.ae2_gvt.fusion.energy_in", full(status.energyIn()))
                    : Component.translatable("gui.ae2_gvt.fusion.energy_out", full(status.energyOut())));
        }
        if (lines != null) {
            drawTooltip(g, x, y, lines);
        } else {
            super.renderTooltip(g, x, y);
        }
    }
}
