package com.lumina.bridge.content;

import org.jetbrains.annotations.Nullable;

/**
 * An item that is no block, as data. Its picture is textures/item of the same name.
 *
 * @param id    its name in the mod
 * @param tab   the creative tab, as {@link BlockSpec#tab}
 * @param stack how many lie in one slot
 * @param tool  what it does in the hand; null for a mere material
 */
public record ItemSpec(String id, String tab, int stack, @Nullable Tool tool) {
}
