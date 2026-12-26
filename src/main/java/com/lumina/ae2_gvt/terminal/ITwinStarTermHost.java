package com.lumina.ae2_gvt.terminal;

import java.util.function.BiConsumer;

import appeng.helpers.IPatternTerminalMenuHost;
import appeng.menu.SlotSemantic;
import net.minecraft.world.inventory.Slot;

/** What the twin-star pattern terminal's menu needs of whatever it is opened from: the terminal part, or the wireless terminal. */
public interface ITwinStarTermHost extends IPatternTerminalMenuHost {
    /** What the terminal remembers besides AE2's pattern logic. */
    TwinStarTermState state();

    /** Slots of the item it is opened from, besides those every such terminal has. */
    default void addSlots(BiConsumer<Slot, SlotSemantic> to) {
    }
}
