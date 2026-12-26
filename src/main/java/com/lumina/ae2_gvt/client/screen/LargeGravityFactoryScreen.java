package com.lumina.ae2_gvt.client.screen;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.factory.FactoryParallel;
import com.lumina.ae2_gvt.factory.FactoryStatus;
import com.lumina.ae2_gvt.graviton.GravitonKey;
import com.lumina.ae2_gvt.menus.LargeGravityFactoryMenu;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.util.ReadableNumberConverter;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * The large gravity factory's controller GUI. Background: assets/ae2_gvt/textures/gui/large_gravity_factory.png (made by
 * tools/large_factory_gui_texture.py); positions: assets/ae2/screens/large_gravity_factory.json.
 * <p>
 * A card for each of the four lines round the black hole, a stream of
 * matter lit from the card to the hole while it works, and the totals. The orders are in the pattern assemblies.
 * Top right: the parallel, set
 * with less and more; its tooltip says what it costs.
 */
public class LargeGravityFactoryScreen extends AEBaseScreen<LargeGravityFactoryMenu> {
    private static final int TEXT = 0xFF413F54, WARN = 0xFF8A3E00;
    private static final float MIN_SCALE = 0.7f;

    private static final int[] CARD_X = {6, 154, 6, 154}, CARD_Y = {18, 18, 75, 75};
    private static final int CARD_W = 96, CARD_H = 55, STRIP_Y = 133;
    private static final int HOLE_X = 105, HOLE_Y = 19, HALF_HOLE_W = 23;
    /** first row of the upper and of the lower streams, and how many they have */
    private static final int UPPER_STREAM = 25, LOWER_STREAM = 62, STREAM_ROWS = 22;

    private static final int LESS_X = 231, MORE_X = 241, BUTTON_Y = 5, BUTTON = 9, PARALLEL_X = 227, PARALLEL_W = 100;

    private static final Blitter SHEET = Blitter.texture(
            ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "textures/gui/large_gravity_factory.png"), 512, 256);

    public LargeGravityFactoryScreen(LargeGravityFactoryMenu menu, Inventory playerInventory, Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);
    }

    /** No buttons, so not the empty bar's edge either. */
    @Override
    protected boolean shouldAddToolbar() {
        return false;
    }

    @Override
    public void drawBG(GuiGraphics g, int offsetX, int offsetY, int mouseX, int mouseY, float partialTicks) {
        super.drawBG(g, offsetX, offsetY, mouseX, mouseY, partialTicks);
        for (int i = 0; i < FactoryStatus.LINES; i++) {
            if (menu.status.line(i) == null)
                continue;
            int left = i % 2 == 0 ? 0 : HALF_HOLE_W, top = i < 2 ? UPPER_STREAM : LOWER_STREAM;
            SHEET.copy().src(400 + left, top, HALF_HOLE_W, STREAM_ROWS).dest(offsetX + HOLE_X + left, offsetY + HOLE_Y + top).blit(g);
        }
    }

    @Override
    public void drawFG(GuiGraphics g, int offsetX, int offsetY, int mouseX, int mouseY) {
        super.drawFG(g, offsetX, offsetY, mouseX, mouseY);
        FactoryStatus status = menu.status;
        if (menu.formed) {
            right(g, Component.translatable("gui.ae2_gvt.large_factory.parallel", parallel(menu.parallelSteps)),
                    PARALLEL_X, 6, PARALLEL_W, TEXT);
            button(g, LESS_X, 400, menu.parallelSteps > 0, mouseX - offsetX, mouseY - offsetY);
            button(g, MORE_X, 410, menu.parallelSteps < FactoryParallel.lastPayableStep(), mouseX - offsetX, mouseY - offsetY);
        } else {
            right(g, Component.translatable("gui.ae2_gvt.large_factory.unformed"), 250, 6, 130, WARN);
        }
        for (int i = 0; i < FactoryStatus.LINES; i++)
            drawCard(g, CARD_X[i], CARD_Y[i], status.line(i));

        if (menu.formed && !menu.connected) {
            left(g, Component.translatable("gui.ae2_gvt.large_factory.unconnected"), 10, 138, 236, WARN);
            return;
        }
        left(g, Component.translatable("gui.ae2_gvt.large_factory.power", compact(status.energyPerTick())), 10, 138, 90, TEXT);
        left(g, Component.translatable("gui.ae2_gvt.large_factory.per_minute", compact(status.itemsPerMinute())), 106, 138, 80, TEXT);
        right(g, Component.translatable("gui.ae2_gvt.large_factory.lines", status.linesBusy(), FactoryStatus.LINES), 246, 138, 54, TEXT);
    }

    private void drawCard(GuiGraphics g, int x, int y, FactoryStatus.Line line) {
        if (line == null) {
            left(g, Component.translatable("gui.ae2_gvt.large_factory.idle"), x + 24, y + 4, 69, TEXT);
            return;
        }
        icon(g, line.product().what(), x + 3, y + 3);
        name(g, line.product().what(), x + 24, y + 4, 69);
        left(g, Component.literal(times(line.product())), x + 24, y + 14, 69, TEXT);
        left(g, Component.literal(compact(line.energy()) + " FE"), x + 4, y + 25, 88, TEXT);
        List<Component> gravitons = gravitons(line);
        for (int i = 0; i < gravitons.size(); i++)
            left(g, gravitons.get(i), x + 4, y + 35 + i * 10, 88, TEXT);
    }

    private static List<Component> gravitons(FactoryStatus.Line line) {
        List<Component> parts = new ArrayList<>();
        if (line.gravitons() > 0)
            parts.add(GravitonKey.GRAVITON.getDisplayName().copy().append(" " + digits(line.gravitons())));
        if (line.antigravitons() > 0)
            parts.add(GravitonKey.ANTIGRAVITON.getDisplayName().copy().append(" " + digits(line.antigravitons())));
        return parts;
    }

    private static String times(GenericStack stack) {
        return "×" + digits(stack.amount());
    }

    /** All the digits as long as they fit. */
    private static String digits(long amount) {
        return amount < 100_000_000 ? Long.toString(amount) : compact(amount);
    }

    private static String parallel(int steps) {
        return steps < 63 ? digits(FactoryParallel.runs(steps)) : String.format(Locale.ROOT, "%.2E", new BigDecimal(FactoryParallel.exact(steps))).replace("E+", "E");
    }

    /** Whole name and exact amount, for the tooltips. */
    private static Component amountOf(GenericStack stack) {
        return stack.what().getDisplayName().copy().append(String.format(" ×%,d", stack.amount()));
    }

    private static String compact(long amount) {
        return amount < 10_000 ? Long.toString(amount) : ReadableNumberConverter.format(amount, 4);
    }

    // ── drawing ──

    private void icon(GuiGraphics g, AEKey what, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFFF2F2F2);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFFADB0C4);
        g.fill(x + 1, y + 1, x + 17, y + 2, 0xFF696D88);
        AEKeyRendering.drawInGui(minecraft, g, x + 1, y + 1, what);
    }

    private static void button(GuiGraphics g, int x, int u, boolean active, int mx, int my) {
        int v = !active ? 120 : inside(mx, my, x, BUTTON_Y, BUTTON, BUTTON) ? 110 : 100;
        SHEET.copy().src(u, v, BUTTON, BUTTON).dest(x, BUTTON_Y).blit(g);
    }

    /** A name too long ends in dots; the tooltip has all of it. */
    private void name(GuiGraphics g, AEKey what, int x, int y, int width) {
        String text = what.getDisplayName().getString();
        if (font.width(text) > width)
            text = font.plainSubstrByWidth(text, width - font.width("…")) + "…";
        g.drawString(font, text, x, y, TEXT, false);
    }

    private void left(GuiGraphics g, Component text, int x, int y, int width, int colour) {
        fitted(g, text, x, y, width, colour, false);
    }

    private void right(GuiGraphics g, Component text, int x, int y, int width, int colour) {
        fitted(g, text, x, y, width, colour, true);
    }

    /** Text no wider than width: smaller where a language needs it, and cut off below {@link #MIN_SCALE}. */
    private void fitted(GuiGraphics g, Component text, int x, int y, int width, int colour, boolean toTheLeft) {
        String shown = text.getString();
        float scale = Math.min(1, Math.max(MIN_SCALE, width / (float) Math.max(1, font.width(shown))));
        if (font.width(shown) * scale > width + 0.5f)
            shown = font.plainSubstrByWidth(shown, (int) (width / scale) - font.width("…")) + "…";
        g.pose().pushPose();
        g.pose().translate(toTheLeft ? x - font.width(shown) * scale : x, y + (1 - scale) * 4, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, shown, 0, 0, colour, false);
        g.pose().popPose();
    }

    // ── mouse ──

    @Override
    protected void renderTooltip(GuiGraphics g, int x, int y) {
        int mx = x - leftPos, my = y - topPos;
        if (hoveredSlot == null) {
            if (menu.formed && inside(mx, my, PARALLEL_X - PARALLEL_W, 4, MORE_X + BUTTON - PARALLEL_X + PARALLEL_W, 11)) {
                long cost = FactoryParallel.cost(menu.parallelSteps);
                drawTooltip(g, x, y, List.of(
                        Component.translatable("gui.ae2_gvt.large_factory.parallel", parallel(menu.parallelSteps)),
                        Component.translatable("gui.ae2_gvt.large_factory.parallel.cost", String.format("%,d", cost), String.format("%,d", cost)),
                        Component.translatable("gui.ae2_gvt.large_factory.parallel.next", String.format("%,d", FactoryParallel.costOfStep(menu.parallelSteps + 1))),
                        Component.translatable("gui.ae2_gvt.large_factory.parallel.hint", FactoryParallel.block())));
                return;
            }
            for (int i = 0; i < FactoryStatus.LINES; i++) {
                FactoryStatus.Line line = menu.status.line(i);
                if (line != null && inside(mx, my, CARD_X[i], CARD_Y[i], CARD_W, CARD_H)) {
                    drawTooltip(g, x, y, List.of(amountOf(line.product())));
                    return;
                }
            }
            if (menu.formed && !menu.connected && inside(mx, my, 6, STRIP_Y, 244, 17)) {
                drawTooltip(g, x, y, List.of(Component.translatable("gui.ae2_gvt.large_factory.connect")));
                return;
            }
        }
        super.renderTooltip(g, x, y);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Less or more by one doubling; with shift by sixteen, after which the next ones cost twice as much. */
    private void changeParallel(boolean more) {
        int most = FactoryParallel.lastPayableStep();
        int steps = Mth.clamp(menu.parallelSteps + (more ? 1 : -1) * (hasShiftDown() ? 16 : 1), 0, most);
        if (steps == menu.parallelSteps)
            return;
        menu.setParallelSteps(steps);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && menu.formed) {
            boolean more = inside(mouseX - leftPos, mouseY - topPos, MORE_X, BUTTON_Y, BUTTON, BUTTON);
            if (more || inside(mouseX - leftPos, mouseY - topPos, LESS_X, BUTTON_Y, BUTTON, BUTTON)) {
                changeParallel(more);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
