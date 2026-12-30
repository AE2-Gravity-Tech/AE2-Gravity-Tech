package com.lumina.bridge.legacy;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.OpenView;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

/** Any machine's screen, on the player's computer: the game does the items, {@link OpenView} all the rest. */
public final class MachineGui extends GuiContainer {
    private final MachineContainer container;
    private final OpenView view;

    MachineGui(MachineContainer container) {
        super(container);
        this.container = container;
        xSize = container.spec.width();
        ySize = container.spec.height();
        view = new OpenView(container.spec, (what, value) -> LegacyScreens.act(container.windowId, what, value), GuiScreen::isShiftKeyDown, LegacyItems.INSTANCE::read);
    }

    /** As its button would. */
    public static void ask(GuiScreen screen, String what) {
        LegacyScreens.act(((MachineGui) screen).container.windowId, what, 0);
    }

    /** Runs it on the game's own thread, for its player. */
    static void onThread(Consumer<EntityPlayer> run) {
        Minecraft mc = Minecraft.getMinecraft();
        //? if >=1.8 {
        mc.addScheduledTask(() -> run.accept(mc.player));
        //?} else {
        /*run.accept(mc.thePlayer);      // it is there already
        *///?}
    }

    private FontRenderer font() {
        //? if >=1.8 {
        return fontRenderer;
        //?} else {
        /*return fontRendererObj;
        *///?}
    }

    private static String words(Text text) {
        return LegacyPlayer.component(text).getUnformattedText();
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float part, int mouseX, int mouseY) {
        view.update(container.shown);
        for (Object slot : container.inventorySlots)
            if (slot instanceof MachineSlot own)
                own.there = view.isThere(own.block, own.number);
        view.draw(new Drawing(), mouseX - guiLeft, mouseY - guiTop);
        GL11.glColor4f(1, 1, 1, 1);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float part) {
        //? if >=1.8
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, part);
        //? if >=1.8
        renderHoveredToolTip(mouseX, mouseY);
        List<Text> hint = view.hint(mouseX - guiLeft, mouseY - guiTop);
        if (hint.isEmpty())
            return;
        int most = Math.max(120, width / 2);
        drawHoveringText(hint.stream().flatMap(line -> ((List<?>) font().listFormattedStringToWidth(words(line), most)).stream()).map(String::valueOf)
                .collect(Collectors.toList()), mouseX, mouseY, font());
        GL11.glDisable(GL11.GL_LIGHTING);
    }

    // ── the mouse ──

    //? if >=1.8 {
    @Override
    protected void mouseClicked(int x, int y, int button) throws java.io.IOException {
        if (!view.clicked(x - guiLeft, y - guiTop, button))
            super.mouseClicked(x, y, button);
    }

    @Override
    protected void mouseReleased(int x, int y, int button) {
        if (!view.released() && !view.isButton(x - guiLeft, y - guiTop))
            super.mouseReleased(x, y, button);
    }

    @Override
    public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        wheel();
    }
    //?} else {
    /*@Override
    protected void mouseClicked(int x, int y, int button) {
        if (!view.clicked(x - guiLeft, y - guiTop, button))
            super.mouseClicked(x, y, button);
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (button < 0 || !view.released() && !view.isButton(x - guiLeft, y - guiTop))
            super.mouseMovedOrUp(x, y, button);
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        wheel();
    }
    *///?}

    @Override
    protected void mouseClickMove(int x, int y, int button, long since) {
        if (!view.dragged(y - guiTop))
            super.mouseClickMove(x, y, button, since);
    }

    private void wheel() {
        int up = Mouse.getEventDWheel();
        if (up != 0)
            view.wheel(Mouse.getEventX() * width / (double) mc.displayWidth - guiLeft, height - Mouse.getEventY() * height / (double) mc.displayHeight - 1 - guiTop, up);
    }

    private final class Drawing implements Canvas {
        @Override
        public void fill(int left, int top, int width, int height, int argb) {
            Gui.drawRect(guiLeft + left, guiTop + top, guiLeft + left + width, guiTop + top + height, argb);
        }

        @Override
        public void image(String texture, int left, int top, int width, int height, int u, int v) {
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            mc.getTextureManager().bindTexture(new ResourceLocation(texture));
            drawTexturedModalRect(guiLeft + left, guiTop + top, u, v, width, height);
        }

        @Override
        public void text(Text text, int left, int top, int argb) {
            font().drawString(words(text), guiLeft + left, guiTop + top, argb);
        }

        @Override
        public int width(Text text) {
            return font().getStringWidth(words(text));
        }

        @Override
        public void text(Text text, int left, int top, int width, int argb) {
            String all = words(text);
            text(Text.plain(font().getStringWidth(all) <= width ? all : font().trimStringToWidth(all, width - font().getStringWidth("…")) + "…"), left, top, argb);
        }

        @Override
        public void key(Key key, int left, int top, int size) {
            Things.draw(MachineGui.this, key, guiLeft + left, guiTop + top, size);
            GL11.glEnable(GL11.GL_DEPTH_TEST);      // the slots come next
        }
    }
}
