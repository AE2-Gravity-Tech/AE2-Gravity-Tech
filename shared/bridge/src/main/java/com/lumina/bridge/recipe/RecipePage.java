package com.lumina.bridge.recipe;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.screen.Canvas;

import java.util.List;
import java.util.function.Supplier;

/**
 * A kind of recipes as a recipe viewer shows them, JEI, EMI or NEI, whichever is there. On a player's computer.
 *
 * @param icon     an item by its full name
 * @param stations those that do it, by their full names
 * @param recipes  asked whenever the viewer reads recipes anew
 */
public record RecipePage(String id, Text title, String icon, List<String> stations, int width, int height, Supplier<List<Shown>> recipes) {
    public enum Role {
        IN,
        /** has to be there and is not used up */
        KEPT,
        OUT
    }

    /**
     * A thing in a recipe, 18 wide with its frame.
     *
     * @param options any one of them; they take turns
     * @param hint    more lines under its name
     */
    public record Slot(Role role, int x, int y, List<Stack> options, List<Text> hint) {
    }

    /** Words, as many as fit. */
    public record Line(Text text, int x, int y, int width) {
    }

    /**
     * One recipe.
     *
     * @param arrow  where the arrow's left upper corner is, from -1 on for none
     * @param number a circuit's, in the place of a slot; 0 for none
     * @param also   it is found by these as well, though they have no slot
     * @param live   what moves in it; null for nothing
     */
    public record Shown(String id, List<Slot> slots, List<Line> lines, int arrowX, int arrowY, int number, int numberX, int numberY, List<Stack> also, @org.jetbrains.annotations.Nullable Live live) {
        public Shown(String id, List<Slot> slots, List<Line> lines, int arrowX, int arrowY, int number, int numberX, int numberY) {
            this(id, slots, lines, arrowX, arrowY, number, numberX, numberY, List.of(), null);
        }

        private static final int DARK = 0xFF373737, LIGHT = 0xFFFFFFFF, IN = 0xFF8B8B8B, INK = 0xFF404040, CARD = 0xFF2B2E45, KEPT = 0xFF2F86C8;

        /** What is under the things. */
        public void draw(Canvas canvas) {
            for (Slot slot : slots) {
                canvas.fill(slot.x, slot.y, 18, 18, LIGHT);
                canvas.fill(slot.x, slot.y, 17, 17, DARK);
                canvas.fill(slot.x + 1, slot.y + 1, 16, 16, IN);
                if (slot.role == Role.KEPT) {       // a bar below: it stays
                    canvas.fill(slot.x, slot.y + 17, 18, 1, KEPT);
                    canvas.fill(slot.x, slot.y, 18, 1, KEPT);
                }
            }
            if (arrowX >= 0) {
                canvas.fill(arrowX, arrowY + 6, 15, 4, IN);
                for (int i = 0; i < 8; i++)
                    canvas.fill(arrowX + 15 + i, arrowY + i, 1, 16 - 2 * i, IN);
            }
            if (number > 0) {
                canvas.fill(numberX + 1, numberY + 1, 16, 16, CARD);
                Text text = Text.plain(String.valueOf(number));
                canvas.text(text, numberX + 9 - canvas.width(text) / 2, numberY + 5, LIGHT);
            }
            for (Line line : lines)
                canvas.text(line.text, line.x, line.y, line.width, INK);
        }

        /** What to say about the place under the mouse where there is no thing. */
        public List<Text> hint(double x, double y) {
            if (number > 0 && x >= numberX && x < numberX + 18 && y >= numberY && y < numberY + 18)
                return List.of(Text.of("gui.ae2_gvt.recipe.circuit", number));
            for (Line line : lines)
                if (x >= line.x && x < line.x + line.width && y >= line.y && y < line.y + 9)
                    return List.of(line.text);
            return List.of();
        }
    }
}
