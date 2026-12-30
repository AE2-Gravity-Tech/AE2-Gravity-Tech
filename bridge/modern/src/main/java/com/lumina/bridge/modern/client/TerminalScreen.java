package com.lumina.bridge.modern.client;

import appeng.client.Point;
import appeng.client.gui.ICompositeWidget;
import appeng.client.gui.me.items.PatternEncodingTermScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.TabButton;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.modern.ScreenSide;
import com.lumina.bridge.modern.TerminalMenu;
import com.lumina.bridge.modern.Terminals;
import com.lumina.bridge.screen.SideButtons;
//? if >=26.1 {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
*///?} else {
import net.minecraft.client.gui.GuiGraphics;
//?}
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** AE2's pattern terminal without its choice of kinds, and with our view's buttons beside the pattern. */
public final class TerminalScreen extends PatternEncodingTermScreen<TerminalMenu> {
    static final String STYLE = "/screens/terminals/ae2_gvt_pattern_terminal.json";
    /** AE2's picture of the pattern with a slot more; places are from the screen's lower left corner. */
    private static final String PANEL = "ae2_gvt:textures/gui/pattern_terminal_panel.png";
    private final SideButtons view;

    public TerminalScreen(TerminalMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
        view = new SideButtons(Terminals.spec(menu).view().get(), List.of(new SideButtons.Spot(12, -158), new SideButtons.Spot(12, -122),
                new SideButtons.Spot(12, -140), new SideButtons.Spot(91, -122)),
                (what, value) -> Terminals.act(menu, what, value), MachineScreen::shift, ScreenSide.items()::read);
        widgets.add("ae2_gvt_panel", new Panel());
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        view.update(Terminals.shown(menu));
        // AE2 keeps them to itself
        try {
            var field = PatternEncodingTermScreen.class.getDeclaredField("modeTabButtons");
            field.setAccessible(true);
            for (Object tab : ((Map<?, ?>) field.get(this)).values())
                //? if >=26.4 {
                /*((TabButton) tab).setVisible(false);
                *///?} else {
                ((TabButton) tab).visible = false;
                //?}
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private int bottom() {
        return topPos + imageHeight;
    }

    private List<Component> said(int mouseX, int mouseY) {
        List<Component> out = new ArrayList<>();
        for (Text line : view.hint(mouseX - leftPos, mouseY - bottom()))
            out.add(ScreenSide.component(line));
        return out;
    }

    //? if >=26.1 {
    /*@Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        List<Component> said = said(mouseX, mouseY);
        if (said.isEmpty())
            super.extractTooltip(graphics, mouseX, mouseY);
        else
            drawTooltip(graphics, mouseX, mouseY, said);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        return view.clicked(event.x() - leftPos, event.y() - bottom(), event.button()) || super.mouseClicked(event, twice);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return view.isButton(event.x() - leftPos, event.y() - bottom()) || super.mouseReleased(event);
    }
    *///?} else {
    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Component> said = said(mouseX, mouseY);
        if (said.isEmpty())
            super.renderTooltip(graphics, mouseX, mouseY);
        else
            drawTooltip(graphics, mouseX, mouseY, said);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return view.clicked(x - leftPos, y - bottom(), button) || super.mouseClicked(x, y, button);
    }

    /** What the mouse holds stays on it. */
    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return view.isButton(x - leftPos, y - bottom()) || super.mouseReleased(x, y, button);
    }
    //?}

    /** Drawn after AE2's picture of the pattern, which it goes over, and before the items. */
    private final class Panel implements ICompositeWidget {
        @Override
        public void setPosition(Point position) {
        }

        @Override
        public void setSize(int width, int height) {
        }

        @Override
        public Rect2i getBounds() {
            return new Rect2i(8, imageHeight - 165, 124, 66);
        }

        @Override
        //? if >=26.1 {
        /*public void drawBackgroundLayer(GuiGraphicsExtractor graphics, Rect2i bounds, Point mouse) {
        *///?} else {
        public void drawBackgroundLayer(GuiGraphics graphics, Rect2i bounds, Point mouse) {
        //?}
            Drawing on = new Drawing(graphics, leftPos, bottom());
            on.image(PANEL, 8, -165, 124, 66, 0, 0);
            view.draw(on, mouse.getX(), mouse.getY() - imageHeight);
        }
    }
}
