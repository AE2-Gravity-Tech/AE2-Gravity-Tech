package com.lumina.ae2_gvt.client;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.client.screen.GravityTechSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

/**
 * The "Gravity Tech" button in the video settings, whichever mod draws them: vanilla, Sodium, Embeddium or Reese's. They
 * are told apart by name, so none of them is needed to build. The button is drawn and clicked here rather than added as a
 * widget: Sodium and Embeddium clear and refill their widgets without telling anyone.
 */
@Mod.EventBusSubscriber(modid = AE2GravityTech.MODID, value = Dist.CLIENT)
public final class VideoSettingsButton {
    private static final Set<String> VIDEO_SCREENS = Set.of("VideoSettingsScreen", "SodiumOptionsGUI",
            "EmbeddiumVideoOptionsScreen", "SodiumVideoOptionsScreen");
    /** top right, where the eye looks and no video screen keeps buttons of its own */
    private static final int WIDTH = 92, HEIGHT = 20, MARGIN = 6;
    /** the twin-star purple, and a star before the name: it stands out by shape too, not by colour alone */
    private static final int FRAME = 0xFFC890FF;

    private VideoSettingsButton() {
    }

    private static boolean isVideoSettings(Screen screen) {
        return VIDEO_SCREENS.contains(screen.getClass().getSimpleName());
    }

    private static Button button(Screen screen) {
        return Button.builder(Component.literal("★ ").append(Component.translatable("gui.ae2_gvt.video")),
                        b -> Minecraft.getInstance().setScreen(new GravityTechSettingsScreen(screen)))
                .bounds(screen.width - WIDTH - MARGIN, MARGIN, WIDTH, HEIGHT).build();
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Post event) {
        if (!isVideoSettings(event.getScreen()))
            return;
        Button button = button(event.getScreen());
        button.render(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
        // two pixels wide, around the button
        event.getGuiGraphics().renderOutline(button.getX() - 1, button.getY() - 1, WIDTH + 2, HEIGHT + 2, FRAME);
        event.getGuiGraphics().renderOutline(button.getX() - 2, button.getY() - 2, WIDTH + 4, HEIGHT + 4, FRAME);
    }

    @SubscribeEvent
    public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (event.getButton() != 0 || !isVideoSettings(screen))
            return;
        Button button = button(screen);
        if (!button.isMouseOver(event.getMouseX(), event.getMouseY()))
            return;
        button.playDownSound(Minecraft.getInstance().getSoundManager());
        button.onPress();
        event.setCanceled(true);
    }
}
