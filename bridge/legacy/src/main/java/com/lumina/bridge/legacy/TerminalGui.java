package com.lumina.bridge.legacy;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.lwjgl.opengl.GL11;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.SideButtons;

import appeng.api.storage.ITerminalHost;
import appeng.client.gui.implementations.GuiPatternTerm;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.InventoryPlayer;
//? if >=1.8 {
import appeng.client.gui.widgets.GuiTabButton;
import appeng.container.implementations.ContainerWirelessPatternTerminal;
//?}

/** AE2's pattern terminal without its choice of kinds, and with our view's buttons: two under the arrow, one left of the screen, one over the arrow. */
public final class TerminalGui extends GuiPatternTerm {
    /** The upper left corners, from the screen's lower left one. */
    private static final int SLOT = 74, BUTTON = 92, UP = -119;
    //? if >=1.8 {
    private static final SideButtons.Spot OVER = new SideButtons.Spot(83, -161);
    //?} else {
    /*private static final SideButtons.Spot OVER = new SideButtons.Spot(91, -157);
    *///?}
    private final SideButtons view;
    Data shown = new Data();

    //? if >=1.8 {
    TerminalGui(InventoryPlayer inventory, TerminalPart part) {
        super(inventory, (ITerminalHost) part);
        view = view(part);
    }

    TerminalGui(InventoryPlayer inventory, TerminalItem.Host host) {
        super(inventory, host, new ContainerWirelessPatternTerminal(inventory, host));
        view = view(host);
    }

    /** Which of the two shows is set each frame; those that are not in the list are not drawn. */
    @Override
    public void initGui() {
        super.initGui();
        for (String tab : new String[]{"tabCraftButton", "tabProcessButton"})
            try {
                java.lang.reflect.Field field = GuiPatternTerm.class.getDeclaredField(tab);
                field.setAccessible(true);
                buttonList.remove((GuiTabButton) field.get(this));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
    }
    //?} else {
    /*TerminalGui(InventoryPlayer inventory, ITerminalHost host) {
        super(inventory, host, new TerminalContainer(inventory, host));
        view = view((TerminalHost) host);
        if (cpw.mods.fml.common.Loader.isModLoaded("NotEnoughItems"))
            NEILuminaConfig.fill();
    }
    *///?}

    private SideButtons view(TerminalHost host) {
        return new SideButtons(host.spec().view().get(), Arrays.asList(new SideButtons.Spot(SLOT, UP), new SideButtons.Spot(BUTTON, UP),
                new SideButtons.Spot(-18, UP), OVER),
                (what, value) -> LegacyScreens.act(inventorySlots.windowId, what, value), GuiScreen::isShiftKeyDown, LegacyItems.INSTANCE::read);
    }

    private int bottom() {
        return guiTop + ySize;
    }

    @Override
    public void drawBG(int left, int top, int mouseX, int mouseY) {
        super.drawBG(left, top, mouseX, mouseY);
        view.update(shown);
        // a slot as AE2's pictures have them
        int x = guiLeft + SLOT - 1, y = bottom() + UP - 1;
        Gui.drawRect(x, y, x + 18, y + 18, 0xFFFFFFFF);
        Gui.drawRect(x, y, x + 17, y + 17, 0xFF373737);
        Gui.drawRect(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
        view.draw(new Drawing(this, guiLeft, bottom()), mouseX - guiLeft, mouseY - bottom());
        GL11.glColor4f(1, 1, 1, 1);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float part) {
        super.drawScreen(mouseX, mouseY, part);
        List<Text> hint = view.hint(mouseX - guiLeft, mouseY - bottom());
        if (hint.isEmpty())
            return;
        drawHoveringText(hint.stream().flatMap(line -> ((List<?>) Drawing.font().listFormattedStringToWidth(Drawing.words(line), Math.max(120, width / 3))).stream())
                .map(String::valueOf).collect(Collectors.toList()), mouseX, mouseY, Drawing.font());
        GL11.glDisable(GL11.GL_LIGHTING);
    }

    //? if >=1.8 {
    @Override
    protected void mouseClicked(int x, int y, int button) throws java.io.IOException {
        if (!view.clicked(x - guiLeft, y - bottom(), button))
            super.mouseClicked(x, y, button);
    }
    //?} else {
    /*@Override
    protected void mouseClicked(int x, int y, int button) {
        if (!view.clicked(x - guiLeft, y - bottom(), button))
            super.mouseClicked(x, y, button);
    }
    *///?}
}
