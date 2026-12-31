package com.lumina.ae2_gvt.fusion;

import com.lumina.ae2_gvt.Options;
import com.lumina.ae2_gvt.factory.Amounts;
import com.lumina.ae2_gvt.factory.FactoryView;
import com.lumina.ae2_gvt.fusion.FusionController.State;
import com.lumina.ae2_gvt.hub.EffectsButton;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The fusion controller's screen as the player sees it. The bar has the star's colours from cold to hot, bright up to how hot it is; a white line is where it is, a dotted
 * one where it will settle, and the triangle below what the reaction needs. A click on it, or on the tab at the top right, leads to the page the temperature is set on.
 */
final class FusionView implements View {
    private static final String GUI = "gui.ae2_gvt.fusion.", FACTORY = "gui.ae2_gvt.large_factory.";
    private static final int TEXT = 0xFF413F54, WARN = 0xFF8A3E00, WHITE = 0xFFFFFFFF, DARK = 0xFF14141A, OPAQUE = 0xFF000000, UNLIT = 0x28282F;
    private static final int BAR_LEFT = 12, BAR_TOP = 20, BAR_WIDE = 208, BAR_HIGH = 10;
    private static final double COLDEST = 1500, HOTTEST = 6_000_000, DIM = 0.68;
    private static final int CARD_LEFT = 13, CARD_WIDE = 206, STATE_Y = 58, ENERGY_Y = 75, DEGREES_Y = 37;
    private static final int TAB_LEFT = 208, TAB_TOP = -5, TAB = 20;
    private static final int PLATE = 0xFFC9CAD6, PLATE_HOT = 0xFFE4E5F0;

    private Controls controls;
    private Data shown = new Data();
    private int mouseX, mouseY;

    @Override
    public void opened(Controls controls) {
        this.controls = controls;
        controls.button(new EffectsButton(Options::fusion, Options::fusion));
    }

    @Override
    public void update(Data shown) {
        this.shown = shown;
    }

    private State state() {
        return State.values()[Math.floorMod(shown.getInt(FusionPanel.STATE), State.values().length)];
    }

    /** From the bar's left edge, on a scale of its logarithm. */
    private static int along(double kelvin) {
        double k = Math.max(COLDEST, Math.min(HOTTEST, kelvin));
        return (int) Math.round(Math.log(k / COLDEST) / Math.log(HOTTEST / COLDEST) * (BAR_WIDE - 1));
    }

    private static int mixed(int a, int b, double part) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8)
            out |= (int) Math.round((a >> shift & 0xff) + ((b >> shift & 0xff) - (a >> shift & 0xff)) * part) << shift;
        return out;
    }

    private static Text words(State state) {
        return Text.of(switch (state) {
            case UNFORMED -> FACTORY + "unformed";
            case UNCONNECTED -> FACTORY + "unconnected";
            case FULL -> "gui.ae2_gvt.collider.full";
            case IDLE -> GUI + "idle";
            default -> GUI + "status." + state.name().toLowerCase(Locale.ROOT);
        });
    }

    @Override
    public void draw(Canvas canvas) {
        FactoryView.cards(canvas, FusionPanel.CARDS_LEFT, FusionPanel.CARDS_TOP, FusionController.CARDS);
        canvas.fill(TAB_LEFT, TAB_TOP, TAB, TAB, TEXT);
        canvas.fill(TAB_LEFT + 1, TAB_TOP + 1, TAB - 2, TAB - 1, isOnTab(mouseX, mouseY) ? PLATE_HOT : PLATE);
        canvas.image(FusionPanel.SCREEN.texture(), TAB_LEFT + 6, TAB_TOP + 4, 8, 12, 236, 0);
        canvas.text(Text.of("block.ae2_gvt.fusion_controller"), 8, 6, 190, TEXT);
        canvas.text(Text.of("container.inventory"), 35, 97, TEXT);
        if (!shown.contains(FusionPanel.STATE))
            return;
        long now = shown.getLong(FusionPanel.NOW);
        for (int x = 0; x < BAR_WIDE; x++) {
            double kelvin = COLDEST * Math.pow(HOTTEST / COLDEST, x / (BAR_WIDE - 1.0));
            canvas.fill(BAR_LEFT + x, BAR_TOP, 1, BAR_HIGH, OPAQUE | (kelvin > now ? mixed(Plasma.colour(kelvin), UNLIT, DIM) : Plasma.colour(kelvin)));
        }
        canvas.fill(BAR_LEFT + along(now), BAR_TOP - 2, 1, BAR_HIGH + 4, WHITE);
        for (int y = 0; y < BAR_HIGH; y += 2)
            canvas.fill(BAR_LEFT + along(shown.getLong(FusionPanel.GOAL)), BAR_TOP + y, 1, 1, DARK);
        int need = shown.getInt(FusionPanel.NEED);
        canvas.text(Text.plain(Amounts.exact(now) + " K"), BAR_LEFT, DEGREES_Y, 100, TEXT);
        if (need > 0) {
            for (int i = 0; i < 4; i++)
                canvas.fill(BAR_LEFT + along(need) - i, BAR_TOP + BAR_HIGH + 1 + i, 2 * i + 1, 1, TEXT);
            right(canvas, Text.of(GUI + "recipe_need", Amounts.exact(need)), BAR_LEFT + BAR_WIDE, DEGREES_Y);
        }
        Text words = words(state());
        boolean fine = state() == State.IDLE || state() == State.HEATING || state() == State.RUNNING;
        canvas.text(words, CARD_LEFT + (CARD_WIDE - Math.min(CARD_WIDE, canvas.width(words))) / 2, STATE_Y, CARD_WIDE, fine ? TEXT : WARN);
        if (state() != State.UNFORMED) {
            canvas.text(Text.of(GUI + "in", Amounts.brief(shown.getLong(FusionPanel.IN))), CARD_LEFT, ENERGY_Y, 100, TEXT);
            right(canvas, Text.of(GUI + "out", Amounts.brief(shown.getLong(FusionPanel.OUT))), CARD_LEFT + CARD_WIDE, ENERGY_Y);
        }
    }

    private static void right(Canvas canvas, Text text, int right, int y) {
        canvas.text(text, right - Math.min(100, canvas.width(text)), y, 100, TEXT);
    }

    private static boolean isOnTab(int x, int y) {
        return x >= TAB_LEFT && x < TAB_LEFT + TAB && y >= TAB_TOP && y < TAB_TOP + TAB;
    }

    private static boolean isOnBar(int x, int y) {
        return x >= BAR_LEFT - 1 && x <= BAR_LEFT + BAR_WIDE && y >= BAR_TOP - 2 && y < BAR_TOP + BAR_HIGH + 5;
    }

    @Override
    public List<Text> hint(int x, int y) {
        mouseX = x;
        mouseY = y;
        if (isOnTab(x, y))
            return List.of(Text.of(GUI + "cap"));
        if (isOnBar(x, y)) {
            List<Text> out = new ArrayList<>(List.of(Text.of(GUI + "temperature", Amounts.exact(shown.getLong(FusionPanel.NOW))), Text.of(GUI + "equilibrium", Amounts.exact(shown.getLong(FusionPanel.GOAL)))));
            if (shown.getInt(FusionPanel.NEED) > 0)
                out.add(Text.of(GUI + "need", Amounts.exact(shown.getInt(FusionPanel.NEED))));
            return out;
        }
        if (x < CARD_LEFT || x >= CARD_LEFT + CARD_WIDE)
            return List.of();
        if (y >= STATE_Y && y < STATE_Y + 10)
            return List.of(words(state()));
        return y < ENERGY_Y || y >= ENERGY_Y + 10 || state() == State.UNFORMED ? List.of()
                : List.of(x < CARD_LEFT + CARD_WIDE / 2 ? Text.of(GUI + "energy_in", Amounts.exact(shown.getLong(FusionPanel.IN))) : Text.of(GUI + "energy_out", Amounts.exact(shown.getLong(FusionPanel.OUT))));
    }

    @Override
    public boolean clicked(int x, int y, int button) {
        if (button != 0 || !isOnTab(x, y) && !isOnBar(x, y))
            return false;
        controls.act(FusionPanel.OPEN, 0);
        return true;
    }
}
