package com.lumina.bridge.modern;

import appeng.helpers.IPatternTerminalMenuHost;
import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.data.Data;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** What a {@link TerminalMenu} is opened on: AE2's part or item with what ours remembers besides. */
interface TerminalHost extends IPatternTerminalMenuHost {
    TerminalSpec spec();

    Data kept();

    void keep(Data data);

    /** Why nothing can be written now; null when it can. */
    default @Nullable Component cutOff() {
        return null;
    }

    boolean isNear(Player player);

    /** Slots of the item it is opened on, besides those that all have. */
    default void addSlots(java.util.function.BiConsumer<net.minecraft.world.inventory.Slot, appeng.menu.SlotSemantic> to) {
    }
}
