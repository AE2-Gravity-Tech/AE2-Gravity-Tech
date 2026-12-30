package com.lumina.bridge.modern.client;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.modern.MachineMenu;
import com.lumina.bridge.modern.ScreenSide;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.OpenView;
//? if >=26.1 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
//?}
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/** Any machine's screen: the game does the items, {@link OpenView} all the rest. */
public final class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private final OpenView view;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        //? if >=26.1 {
        /*super(menu, inventory, title, ScreenSide.spec(menu).width(), ScreenSide.spec(menu).height());
        *///?} else {
        super(menu, inventory, title);
        imageWidth = ScreenSide.spec(menu).width();
        imageHeight = ScreenSide.spec(menu).height();
        //?}
        view = new OpenView(ScreenSide.spec(menu), (what, value) -> ScreenSide.act(menu, what, value), MachineScreen::shift, ScreenSide.items()::read);
    }

    private static boolean shift() {
        //? if >=26.1 {
        /*return Minecraft.getInstance().hasShiftDown();
        *///?} else {
        return hasShiftDown();
        //?}
    }

    private void before() {
        view.update(ScreenSide.shown(menu));
        ScreenSide.slots(menu, view);
    }

    private void hint(int mouseX, int mouseY, java.util.function.Consumer<List<Component>> show) {
        List<Text> hint = view.hint(mouseX - leftPos, mouseY - topPos);
        if (!hint.isEmpty())
            show.accept(hint.stream().map(ScreenSide::component).toList());
    }

    //? if >=26.4 {
    /*@Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        before();
        view.draw(new Drawing(graphics), graphics.mouseX() - leftPos, graphics.mouseY() - topPos);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics) {
        super.extractContents(graphics);
        if (menu.getCarried().isEmpty())
            hint(graphics.mouseX(), graphics.mouseY(), lines -> graphics.setComponentTooltipForNextFrame(font, lines, graphics.mouseX(), graphics.mouseY()));
    }

    // the view writes its own
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
    }
    *///?} elif >=26.1 {
    /*@Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float part) {
        super.extractBackground(graphics, mouseX, mouseY, part);
        before();
        view.draw(new Drawing(graphics), mouseX - leftPos, mouseY - topPos);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        if (menu.getCarried().isEmpty())
            hint(mouseX, mouseY, lines -> graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY));
    }

    // the view writes its own
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }
    *///?} else {
    @Override
    protected void renderBg(GuiGraphics graphics, float part, int mouseX, int mouseY) {
        before();
        view.draw(new Drawing(graphics), mouseX - leftPos, mouseY - topPos);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float part) {
        //? if <1.21
        /*renderBackground(graphics);*/
        super.render(graphics, mouseX, mouseY, part);
        renderTooltip(graphics, mouseX, mouseY);
        if (menu.getCarried().isEmpty())
            hint(mouseX, mouseY, lines -> graphics.renderComponentTooltip(font, lines, mouseX, mouseY));
    }

    /** The view writes its own. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }
    //?}

    // ── the mouse ──

    //? if >=26.1 {
    /*@Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        return view.clicked(event.x() - leftPos, event.y() - topPos, event.button()) || super.mouseClicked(event, twice);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return view.dragged(event.y() - topPos) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return view.released() || super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double up) {
        return view.wheel(x - leftPos, y - topPos, up) || super.mouseScrolled(x, y, across, up);
    }
    *///?} else {
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return view.clicked(x - leftPos, y - topPos, button) || super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return view.dragged(y - topPos) || super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return view.released() || view.isButton(x - leftPos, y - topPos) || super.mouseReleased(x, y, button);
    }

    //? if >=1.21 {
    @Override
    public boolean mouseScrolled(double x, double y, double across, double up) {
        return view.wheel(x - leftPos, y - topPos, up) || super.mouseScrolled(x, y, across, up);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double x, double y, double up) {
        return view.wheel(x - leftPos, y - topPos, up) || super.mouseScrolled(x, y, up);
    }
    *///?}
    //?}

    private final class Drawing implements Canvas {
        //? if >=26.1 {
        /*private final GuiGraphicsExtractor graphics;

        Drawing(GuiGraphicsExtractor graphics) {
            this.graphics = graphics;
        }
        *///?} else {
        private final GuiGraphics graphics;

        Drawing(GuiGraphics graphics) {
            this.graphics = graphics;
        }
        //?}

        @Override
        public void fill(int left, int top, int width, int height, int argb) {
            graphics.fill(leftPos + left, topPos + top, leftPos + left + width, topPos + top + height, argb);
        }

        @Override
        public void image(String texture, int left, int top, int width, int height, int u, int v) {
            //? if >=26.4 {
            /*graphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, Identifier.parse(texture), leftPos + left, topPos + top, u, v, width, height, 256, 256);
            *///?} elif >=26.1 {
            /*graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, Identifier.parse(texture), leftPos + left, topPos + top, u, v, width, height, 256, 256);
            *///?} elif >=1.21 {
            graphics.blit(ResourceLocation.parse(texture), leftPos + left, topPos + top, u, v, width, height);
            //?} else {
            /*graphics.blit(new ResourceLocation(texture), leftPos + left, topPos + top, u, v, width, height);
            *///?}
        }

        @Override
        public void text(Text text, int left, int top, int argb) {
            //? if >=26.1 {
            /*graphics.text(font, ScreenSide.component(text), leftPos + left, topPos + top, argb, false);
            *///?} else {
            graphics.drawString(font, ScreenSide.component(text), leftPos + left, topPos + top, argb, false);
            //?}
        }

        @Override
        public int width(Text text) {
            return font.width(ScreenSide.component(text));
        }

        @Override
        public void text(Text text, int left, int top, int width, int argb) {
            String all = ScreenSide.component(text).getString();
            text(Text.plain(font.width(all) <= width ? all : font.plainSubstrByWidth(all, width - font.width("…")) + "…"), left, top, argb);
        }

        @Override
        public void key(Key key, int left, int top, int size) {
            float scale = size / 16f;
            //? if >=26.1 {
            /*graphics.pose().pushMatrix();
            graphics.pose().translate(leftPos + left, topPos + top).scale(scale);
            appeng.client.api.AEKeyRendering.drawInGui(minecraft, graphics, 0, 0, Keys.toAe(key));
            graphics.pose().popMatrix();
            *///?} else {
            graphics.pose().pushPose();
            graphics.pose().translate(leftPos + left, topPos + top, 0);
            graphics.pose().scale(scale, scale, scale);
            appeng.api.client.AEKeyRendering.drawInGui(minecraft, graphics, 0, 0, Keys.toAe(key));
            graphics.pose().popPose();
            //?}
        }
    }
}
