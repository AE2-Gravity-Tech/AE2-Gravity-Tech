package com.lumina.bridge.screen;

import com.lumina.bridge.content.Machine;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A machine's screen as data. The player's own slots and all that is done with items is the game's.
 *
 * @param texture    256 high, the screen in its upper left corner: "ae2_gvt:textures/gui/hub.png"
 * @param sheet      how wide that is
 * @param playerLeft of the player's 27 slots, whose first item is there; the hotbar is 58 below
 * @param panel      the machine's side, on the server
 * @param view       what is drawn, on the player's computer
 */
public record ScreenSpec(String id, String texture, int sheet, int width, int height, List<Slots> slots, int playerLeft, int playerTop, Function<Machine, Panel> panel,
                         Supplier<View> view) {
    /** With a texture 256 wide. */
    public ScreenSpec(String id, String texture, int width, int height, List<Slots> slots, int playerLeft, int playerTop, Function<Machine, Panel> panel, Supplier<View> view) {
        this(id, texture, 256, width, height, slots, playerLeft, playerTop, panel, view);
    }

    /** A block of slots, by its name; what lies in them is the panel's. {@code left} and {@code top} are the first item's. */
    public record Slots(String name, int left, int top, int columns, int rows) {
    }
}
