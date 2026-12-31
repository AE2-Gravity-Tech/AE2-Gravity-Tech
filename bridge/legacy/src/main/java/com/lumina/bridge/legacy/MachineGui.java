package com.lumina.bridge.legacy;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.screen.OpenView;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;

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

    @Override
    protected void drawGuiContainerBackgroundLayer(float part, int mouseX, int mouseY) {
        view.update(container.shown);
        for (Object slot : container.inventorySlots)
            if (slot instanceof MachineSlot own)
                own.there = view.isThere(own.block, own.number);
        view.draw(new Drawing(this, guiLeft, guiTop), mouseX - guiLeft, mouseY - guiTop);
        GL11.glColor4f(1, 1, 1, 1);
    }

    /** For the development runs. */
    public static com.lumina.bridge.content.Player player(net.minecraft.entity.player.EntityPlayerMP of) {
        return new LegacyPlayer(of);
    }

    /** Over the items; from the screen's own corner. */
    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        com.lumina.bridge.screen.Hovers.from(guiLeft, guiTop);
        view.drawOver(new Drawing(this, 0, 0));
        com.lumina.bridge.screen.Hovers.from(0, 0);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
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
        drawHoveringText(hint.stream().flatMap(line -> ((List<?>) Drawing.font().listFormattedStringToWidth(Drawing.words(line), most)).stream()).map(String::valueOf)
                .collect(Collectors.toList()), mouseX, mouseY, Drawing.font());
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
}
