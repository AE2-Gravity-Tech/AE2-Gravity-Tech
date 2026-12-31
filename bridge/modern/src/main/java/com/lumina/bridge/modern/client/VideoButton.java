package com.lumina.bridge.modern.client;

import com.lumina.bridge.look.VideoPage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
//? if >=1.21 {
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
//?} else {
/*import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
*///?}

/** {@link VideoPage}. Drawn and pressed here instead of being one of the screen's own buttons: some mods' screens throw those away without a word. */
final class VideoButton {
    private VideoButton() {
    }

    static void start() {
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener(VideoButton::drawn);
        NeoForge.EVENT_BUS.addListener(VideoButton::pressed);
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener(VideoButton::drawn);
        MinecraftForge.EVENT_BUS.addListener(VideoButton::pressed);
        *///?}
    }

    private static void drawn(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!VideoPage.isOn(screen))
            return;
        var g = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int x = screen.width - VideoPage.WIDTH - VideoPage.MARGIN, y = VideoPage.MARGIN;
        //? if >=26.4 {
        /*int mouseX = g.mouseX(), mouseY = g.mouseY();
        *///?} else {
        int mouseX = event.getMouseX(), mouseY = event.getMouseY();
        //?}
        g.fill(x - 2, y - 2, x + VideoPage.WIDTH + 2, y + VideoPage.HEIGHT + 2, VideoPage.FRAME);
        g.fill(x, y, x + VideoPage.WIDTH, y + VideoPage.HEIGHT, VideoPage.isOver(screen.width, mouseX, mouseY) ? VideoPage.HOT : VideoPage.FACE);
        Component title = Component.literal("★ ").append(Component.translatable(VideoPage.title));
        //? if >=26.1 {
        /*g.text(font, title, x + (VideoPage.WIDTH - font.width(title)) / 2, y + 6, 0xFFFFFFFF);
        *///?} else {
        g.drawString(font, title, x + (VideoPage.WIDTH - font.width(title)) / 2, y + 6, 0xFFFFFFFF);
        //?}
    }

    private static void pressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != 0 || !VideoPage.isOn(event.getScreen()) || !VideoPage.isOver(event.getScreen().width, event.getMouseX(), event.getMouseY()))
            return;
        PageScreen.open(VideoPage.page.get(), event.getScreen());
        event.setCanceled(true);
    }
}
