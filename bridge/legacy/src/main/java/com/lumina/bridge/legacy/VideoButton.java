package com.lumina.bridge.legacy;

import com.lumina.bridge.look.VideoPage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.GuiScreenEvent;
import org.lwjgl.input.Mouse;
//? if >=1.8 {
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
//?} else {
/*import cpw.mods.fml.common.eventhandler.SubscribeEvent;
*///?}

/** {@link VideoPage}. */
public final class VideoButton {
    /** 1.7.10 does not tell of a mouse button: it is asked with each frame. */
    private boolean wasDown = true;

    @SubscribeEvent
    public void drawn(GuiScreenEvent.DrawScreenEvent.Post event) {
        //? if >=1.8 {
        draw(event.getGui(), event.getMouseX(), event.getMouseY());
        //?} else {
        /*draw(event.gui, event.mouseX, event.mouseY);
        *///?}
    }

    private void draw(GuiScreen screen, int mouseX, int mouseY) {
        boolean down = Mouse.isButtonDown(0), pressed = down && !wasDown;
        wasDown = down;
        if (!VideoPage.isOn(screen))
            return;
        boolean over = VideoPage.isOver(screen.width, mouseX, mouseY);
        int x = screen.width - VideoPage.WIDTH - VideoPage.MARGIN, y = VideoPage.MARGIN;
        Gui.drawRect(x - 2, y - 2, x + VideoPage.WIDTH + 2, y + VideoPage.HEIGHT + 2, VideoPage.FRAME);
        Gui.drawRect(x, y, x + VideoPage.WIDTH, y + VideoPage.HEIGHT, over ? VideoPage.HOT : VideoPage.FACE);
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        String title = "\u2605 " + I18n.format(VideoPage.title);
        font.drawStringWithShadow(title, x + (VideoPage.WIDTH - font.getStringWidth(title)) / 2, y + 6, 0xFFFFFFFF);
        if (over && pressed)
            press(screen);
    }

    public static void press(GuiScreen screen) {
        PageGui.open(VideoPage.page.get(), screen);
    }
}
