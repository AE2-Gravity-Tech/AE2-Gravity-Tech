package com.lumina.ae2_gvt.armor;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Wear.Piece;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.Window;

import java.util.ArrayList;
import java.util.List;

/** The modules of the armour that is worn: its pieces on the left, what is built into the chosen one with a switch each, and below what the player carries that fits. */
final class ModulesPage implements Page {
    private static final int EDGE = 0xFF413F54, PLATE = 0xFFC9CAD6, SHINE = 0xFFF2F2F2, BUTTON = 0xFFADB0C4, HOT = 0xFFD5D8EC, DARK = 0xFF14141A, FAINT = 0xFF77788C;
    private static final int WIDE = 212, HIGH = 178, TAB = 22, TAB_X = 8, TAB_Y = 22, LIST_X = 38, LIST_Y = 22, ROW = 22, ROWS = 5, LIST_WIDE = WIDE - LIST_X - 8, READY_Y = 146, SLOT = 18,
            SWITCH = 24, SMALL = 14, READY_ROW = LIST_WIDE / SLOT;
    private static final String[] ITEMS = {"antigravity_helmet", "antigravity_chestplate", "antigravity_leggings", "antigravity_boots"};
    private static final String SAYS = "gui.ae2_gvt.armor_modules";

    private Window window;
    private Data pieces = new Data();
    private Piece chosen;
    private int left, top, first;

    @Override
    public void opened(Window window) {
        this.window = window;
    }

    @Override
    public void told(Data said) {
        pieces = said.getData(ModulesDesk.PIECES);
        if (chosen == null || !pieces.contains(chosen.name()))
            for (Piece piece : worn()) {
                chosen = piece;
                break;
            }
        first = Math.max(0, Math.min(first, built().size() - ROWS));
    }

    private List<Piece> worn() {
        List<Piece> out = new ArrayList<>();
        for (Piece piece : Piece.values())
            if (pieces.contains(piece.name()))
                out.add(piece);
        return out;
    }

    private List<Data> of(String what) {
        List<Data> out = new ArrayList<>();
        if (chosen != null)
            pieces.getData(chosen.name()).getList(what).forEach(out::add);
        return out;
    }

    private List<Data> built() {
        return of(ModulesDesk.BUILT);
    }

    private Key item(String id) {
        return window.named(GravityTech.ID + ":" + id);
    }

    private static Module module(Data of) {
        return Module.values()[of.getInt(ModulesDesk.MODULE)];
    }

    private String name(Module module) {
        return window.words(Text.of("item.ae2_gvt." + module.item()));
    }

    private void ask(String what, Module module) {
        window.tell(new Data().putInt(ModulesDesk.PIECE, chosen.ordinal()).putInt(ModulesDesk.MODULE, module.ordinal()).putString(ModulesDesk.DO, what));
    }

    private static boolean in(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private static void box(Brush g, int x, int y, int width, int height, int inside) {
        g.fill(x, y, width, height, EDGE);
        g.fill(x + 1, y + 1, width - 2, height - 2, inside);
    }

    private static int switchX() {
        return LIST_X + LIST_WIDE - SWITCH - SMALL - 8;
    }

    private static int removeX() {
        return LIST_X + LIST_WIDE - SMALL - 4;
    }

    @Override
    public void draw(Brush g, int mouseX, int mouseY) {
        left = (window.width() - WIDE) / 2;
        top = (window.height() - HIGH) / 2;
        double mx = mouseX - left, my = mouseY - top;
        List<String> tip = new ArrayList<>();
        g.fill(0, 0, window.width(), window.height(), 0xC0101010);
        g.to(left, top, 1);
        box(g, 0, 0, WIDE, HIGH, SHINE);
        g.fill(2, 2, WIDE - 3, HIGH - 3, PLATE);
        g.text(window.words(Text.of(SAYS)), TAB_X, 8, EDGE);
        List<Piece> worn = worn();
        for (int i = 0; i < worn.size(); i++) {
            int y = TAB_Y + i * (TAB + 4);
            if (worn.get(i) == chosen)      // a frame, not a colour
                g.fill(TAB_X - 2, y - 2, TAB + 4, TAB + 4, DARK);
            box(g, TAB_X, y, TAB, TAB, worn.get(i) == chosen ? SHINE : in(mx, my, TAB_X, y, TAB, TAB) ? HOT : BUTTON);
            g.key(item(ITEMS[worn.get(i).ordinal()]), TAB_X + 3, y + 3, 16);
            if (in(mx, my, TAB_X, y, TAB, TAB))
                tip.add(window.words(Text.of("item.ae2_gvt." + ITEMS[worn.get(i).ordinal()])));
        }
        List<Data> built = built();
        box(g, LIST_X, LIST_Y, LIST_WIDE, ROWS * ROW + 2, BUTTON);
        if (built.isEmpty())
            g.text(window.words(Text.of(SAYS + ".none")), LIST_X + 6, LIST_Y + 8, FAINT);
        for (int i = 0; i < ROWS && first + i < built.size(); i++) {
            Module module = module(built.get(first + i));
            boolean on = built.get(first + i).getBoolean(ModulesDesk.ON);
            int y = LIST_Y + 1 + i * ROW;
            g.fill(LIST_X + 1, y, LIST_WIDE - 2, ROW - 1, in(mx, my, LIST_X, y, LIST_WIDE, ROW - 1) ? HOT : SHINE);
            g.key(item(module.item()), LIST_X + 3, y + 2, 16);
            g.text(window.cut(name(module), switchX() - LIST_X - 26), LIST_X + 22, y + 7, on ? EDGE : FAINT);
            // the knob to the right and a filled track: on
            box(g, switchX(), y + 5, SWITCH, 12, on ? DARK : PLATE);
            g.fill(on ? switchX() + SWITCH - 11 : switchX() + 1, y + 6, 10, 10, on ? SHINE : EDGE);
            box(g, removeX(), y + 4, SMALL, SMALL, in(mx, my, removeX(), y + 4, SMALL, SMALL) ? HOT : BUTTON);
            for (int k = 0; k < 6; k++) {
                g.fill(removeX() + 4 + k, y + 8 + k, 1, 1, EDGE);
                g.fill(removeX() + 9 - k, y + 8 + k, 1, 1, EDGE);
            }
            if (in(mx, my, switchX(), y + 5, SWITCH, 12))
                tip.add(window.words(Text.of(SAYS + (on ? ".on" : ".off"))));
            else if (in(mx, my, removeX(), y + 4, SMALL, SMALL))
                tip.add(window.words(Text.of(SAYS + ".remove")));
            else if (in(mx, my, LIST_X, y, LIST_WIDE, ROW - 1))
                tip.add(name(module));
        }
        if (built.size() > ROWS) {
            int high = ROWS * ROW, bar = high * ROWS / built.size();
            g.fill(LIST_X + LIST_WIDE - 2, LIST_Y + 1 + (high - bar) * first / (built.size() - ROWS), 2, bar, DARK);
        }
        List<Data> ready = of(ModulesDesk.READY);
        g.text(window.cut(window.words(Text.of(SAYS + (ready.isEmpty() ? ".carry_none" : ".carry"))), WIDE - 2 * TAB_X), LIST_X, READY_Y - 10, EDGE);
        for (int i = 0; i < Math.min(ready.size(), READY_ROW); i++) {
            int x = LIST_X + i * SLOT;
            box(g, x, READY_Y, SLOT, SLOT, in(mx, my, x, READY_Y, SLOT, SLOT) ? HOT : BUTTON);
            g.key(item(module(ready.get(i)).item()), x + 1, READY_Y + 1, 16);
            if (in(mx, my, x, READY_Y, SLOT, SLOT)) {
                tip.add(name(module(ready.get(i))));
                tip.add(window.words(Text.of(SAYS + ".build")));
            }
        }
        g.back();
        if (!tip.isEmpty())
            g.tip(tip, mouseX, mouseY);
    }

    @Override
    public void wheel(double x, double y, double up) {
        first = Math.max(0, Math.min(first - (int) Math.signum(up), built().size() - ROWS));
    }

    @Override
    public void pressed(double x, double y, int button) {
        double mx = x - left, my = y - top;
        if (button != 0)
            return;
        List<Piece> worn = worn();
        for (int i = 0; i < worn.size(); i++)
            if (in(mx, my, TAB_X, TAB_Y + i * (TAB + 4), TAB, TAB)) {
                chosen = worn.get(i);
                first = 0;
                return;
            }
        List<Data> built = built(), ready = of(ModulesDesk.READY);
        for (int i = 0; i < ROWS && first + i < built.size(); i++) {
            int rowY = LIST_Y + 1 + i * ROW;
            if (in(mx, my, switchX(), rowY + 5, SWITCH, 12))
                ask(ModulesDesk.SWITCH, module(built.get(first + i)));
            else if (in(mx, my, removeX(), rowY + 4, SMALL, SMALL))
                ask(ModulesDesk.REMOVE, module(built.get(first + i)));
        }
        for (int i = 0; i < Math.min(ready.size(), READY_ROW); i++)
            if (in(mx, my, LIST_X + i * SLOT, READY_Y, SLOT, SLOT))
                ask(ModulesDesk.BUILD, module(ready.get(i)));
    }
}
