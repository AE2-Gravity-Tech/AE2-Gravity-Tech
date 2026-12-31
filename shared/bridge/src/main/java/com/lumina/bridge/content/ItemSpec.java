package com.lumina.bridge.content;

import org.jetbrains.annotations.Nullable;

/**
 * An item that is no block, as data. Its picture is textures/item of the same name.
 *
 * @param id    its name in the mod
 * @param tab   the creative tab, as {@link BlockSpec#tab}; null for none
 * @param stack how many lie in one slot
 * @param tool  what it does in the hand; null for a mere material
 * @param cell  how it keeps things in a drive; null for what is no storage cell
 * @param drawnAs not null: it is no real thing but stands for another ({@link Items#mark}), called and described as that one and drawn as this
 *              block of the game. No tab shows it, and it is gone as soon as a player has it
 */
public record ItemSpec(String id, @Nullable String tab, int stack, @Nullable Tool tool, @Nullable Cell cell, @Nullable String drawnAs) {
    public ItemSpec(String id, String tab, int stack, @Nullable Tool tool) {
        this(id, tab, stack, tool, null, null);
    }

    public static ItemSpec cell(String id, @Nullable String tab, Cell cell) {
        return new ItemSpec(id, tab, 1, null, cell, null);
    }

    public static ItemSpec mark(String id, String tab, String drawnAs) {
        return new ItemSpec(id, tab, 64, null, null, drawnAs);
    }
}
