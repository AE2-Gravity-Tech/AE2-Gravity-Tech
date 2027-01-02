package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.List;

import com.lumina.bridge.ModId;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Beside;
import com.lumina.bridge.screen.SideButtons;

import appeng.api.storage.data.IAEStack;
import appeng.client.gui.implementations.GuiCraftingCPU;
import appeng.client.gui.implementations.GuiMEMonitorable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.inventory.Slot;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
//? if >=1.8 {
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
//?} else {
/*import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
*///?}
import org.jetbrains.annotations.Nullable;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** Draws what {@link Beside} adds to other screens. 1.7.10 does not tell of the mouse there: it is asked with each frame, as is the key. */
public final class BesideScreen {
    private static final int SIZE = 16, GAP = 6, TOOLBAR = 40;
    private final KeyBinding numbers = new KeyBinding("key." + ModId.ID + ".slot_numbers", Keyboard.KEY_G, "key.categories.misc");
    private boolean wasDown = true, wasKey;
    private int wasX, wasY;

    public BesideScreen() {
        ClientRegistry.registerKeyBinding(numbers);
    }

    @SubscribeEvent
    public void drawn(GuiScreenEvent.DrawScreenEvent.Post event) {
        //? if >=1.8 {
        draw(event.getGui(), event.getMouseX(), event.getMouseY());
        //?} else {
        /*draw(event.gui, event.mouseX, event.mouseY);
        *///?}
    }

    private void draw(GuiScreen screen, int mouseX, int mouseY) {
        Beside all = Beside.Line.all;
        if (all == null)
            return;
        Screen over = new Screen(screen, screen.width, screen.height);
        boolean down = Mouse.isButtonDown(0), key = GuiScreen.isCtrlKeyDown() && numbers.getKeyCode() > 0 && Keyboard.isKeyDown(numbers.getKeyCode());
        if (key && !wasKey && screen instanceof GuiContainer)
            all.numbers();
        wasKey = key;
        if (down && !wasDown)
            all.pressed(over, mouseX, mouseY, 0);
        else if (down)
            all.dragged(over, mouseX - wasX, mouseY - wasY);
        else if (wasDown)
            all.released(over, mouseX, mouseY, 0);
        wasDown = down;
        wasX = mouseX;
        wasY = mouseY;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glPushMatrix();
        GL11.glTranslatef(0, 0, 300);       // over the things in the slots
        all.draw(over, new Drawing(screen, 0, 0), mouseX, mouseY);
        List<Text> hint = all.hint(over, mouseX, mouseY);
        if (!hint.isEmpty())
            new Lent(screen.width, screen.height).hint(hint, mouseX, mouseY);
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    @SubscribeEvent
    public void drawnAlone(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        //? if >=1.8 {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || mc.currentScreen != null || Beside.Line.all == null)
            return;
        ScaledResolution size = new ScaledResolution(mc);
        //?} else {
        /*if (event.type != RenderGameOverlayEvent.ElementType.ALL || mc.currentScreen != null || Beside.Line.all == null)
            return;
        ScaledResolution size = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        *///?}
        wasDown = true;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        Beside.Line.all.draw(new Screen(null, size.getScaledWidth(), size.getScaledHeight()), new Drawing(new Lent(size.getScaledWidth(), size.getScaledHeight()), 0, 0), -1, -1);
        GL11.glPopAttrib();
    }

    /** Where a screen is, for others, too. */
    public static Beside.Over over(GuiScreen screen) {
        return new Screen(screen, screen.width, screen.height);
    }

    /** Never open: it lends its ways to draw. */
    private static final class Lent extends GuiScreen {
        Lent(int width, int height) {
            this.width = width;
            this.height = height;
            mc = Minecraft.getMinecraft();
        }

        void hint(List<Text> hint, int mouseX, int mouseY) {
            List<String> lines = new ArrayList<>();
            for (Text line : hint)
                for (Object part : Drawing.font().listFormattedStringToWidth(Drawing.words(line), Math.max(120, width / 2)))
                    lines.add(String.valueOf(part));
            drawHoveringText(lines, mouseX, mouseY, Drawing.font());
        }
    }

    private record Screen(@Nullable GuiScreen screen, int width, int height) implements Beside.Over {
        private static int of(GuiContainer screen, String... names) {
            return (Integer) ReflectionHelper.getPrivateValue(GuiContainer.class, screen, names);
        }

        @Override
        public Beside.Kind kind() {
            if (screen == null)
                return Beside.Kind.NONE;
            if (screen instanceof GuiMEMonitorable && !(screen instanceof TerminalGui))
                return Beside.Kind.TERMINAL;
            return screen instanceof GuiCraftingCPU ? Beside.Kind.STATUS : screen instanceof GuiContainer ? Beside.Kind.SLOTS : Beside.Kind.OTHER;
        }

        @Override
        public int left() {
            return screen instanceof GuiContainer s ? of(s, "guiLeft", "field_147003_i") : 0;
        }

        @Override
        public int top() {
            return screen instanceof GuiContainer s ? of(s, "guiTop", "field_147009_r") : 0;
        }

        @Override
        public int wide() {
            return screen instanceof GuiContainer s ? of(s, "xSize", "field_146999_f") : width;
        }

        @Override
        public SideButtons.Spot free() {
            int left = left(), x = left - SIZE - 2, y = top() + GAP;
            for (Object each : (List<?>) ReflectionHelper.getPrivateValue(GuiScreen.class, screen, "buttonList", "field_146292_n")) {
                GuiButton button = (GuiButton) each;
                //? if >=1.8 {
                int bx = button.x, by = button.y + button.height + GAP;
                //?} else {
                /*int bx = button.xPosition, by = button.yPosition + button.height + GAP;
                *///?}
                if (button.visible && bx < left && bx >= left - TOOLBAR && by > y) {
                    x = bx;
                    y = by;
                }
            }
            return new SideButtons.Spot(x, y);
        }

        /** As the screen worked it out for its own words beside the mouse. */
        @Override
        public @Nullable Key under(double x, double y) {
            if (!(screen instanceof GuiCraftingCPU open))
                return null;
            //? if >=1.8 {
            int at = (Integer) ReflectionHelper.getPrivateValue(GuiCraftingCPU.class, open, "tooltip");
            appeng.client.gui.widgets.GuiScrollbar bar = ReflectionHelper.getPrivateValue(appeng.client.gui.AEBaseGui.class, open, "myScrollBar");
            int index = at + (bar == null ? 0 : bar.getCurrentScroll() * 3);
            IAEStack<?> found = at < 0 || index >= open.getVisual().size() ? null : open.getVisual().get(index);
            //?} else {
            /*IAEStack<?> found = ReflectionHelper.getPrivateValue(GuiCraftingCPU.class, open, "hoveredStack");
            *///?}
            return found == null ? null : Ae2Stacks.key(found);
        }

        @Override
        public List<SideButtons.Spot> slots() {
            List<SideButtons.Spot> out = new ArrayList<>();
            if (screen instanceof GuiContainer s)
                for (Object each : s.inventorySlots.inventorySlots) {
                    Slot slot = (Slot) each;
                    if (!(slot.inventory instanceof net.minecraft.entity.player.InventoryPlayer))
                        //? if >=1.8 {
                        out.add(new SideButtons.Spot(left() + slot.xPos, top() + slot.yPos));
                        //?} else {
                        /*out.add(new SideButtons.Spot(left() + slot.xDisplayPosition, top() + slot.yDisplayPosition));
                        *///?}
                }
            return out;
        }

        @Override
        public void ask(Data data) {
            LegacyScreens.ask(data);
        }
    }
}
