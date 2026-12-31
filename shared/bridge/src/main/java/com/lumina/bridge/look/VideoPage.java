package com.lumina.bridge.look;

import com.lumina.bridge.screen.Page;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.function.Supplier;

/** The button in the game's video settings that opens the mod's own, whichever mod draws them; they are told apart by name. In the upper right corner. */
public final class VideoPage {
    public static final int WIDTH = 92, HEIGHT = 20, MARGIN = 6;
    /** It stands out by its star and frame too, not by colour alone. */
    public static final int FRAME = 0xFFC890FF, FACE = 0xFF2B2E45, HOT = 0xFF454A70;
    private static final Set<String> SCREENS = Set.of("VideoSettingsScreen", "SodiumOptionsGUI", "EmbeddiumVideoOptionsScreen", "SodiumVideoOptionsScreen", "GuiVideoSettings");
    /** A lang key. */
    public static @Nullable String title;
    public static @Nullable Supplier<Page> page;

    private VideoPage() {
    }

    public static boolean isOn(@Nullable Object screen) {
        return page != null && screen != null && SCREENS.contains(screen.getClass().getSimpleName());
    }

    public static boolean isOver(int screenWidth, double x, double y) {
        return x >= screenWidth - WIDTH - MARGIN && x < screenWidth - MARGIN && y >= MARGIN && y < MARGIN + HEIGHT;
    }
}
