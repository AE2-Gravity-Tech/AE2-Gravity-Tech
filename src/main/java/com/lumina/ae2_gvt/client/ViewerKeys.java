package com.lumina.ae2_gvt.client;

import java.util.List;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.lumina.twinstar.client.KeyForms;
import org.jetbrains.annotations.Nullable;

/**
 * Recipe viewers draw a key such as a graviton as a stand-in item. What a pattern is filled from must be the key itself,
 * or the pattern asks the network for an item nobody has.
 */
public final class ViewerKeys {
    private ViewerKeys() {
    }

    public static @Nullable GenericStack real(@Nullable GenericStack stack) {
        if (stack != null && stack.what() instanceof AEItemKey item) {
            var key = KeyForms.keyOf(item.toStack());
            if (key != null)
                return new GenericStack(key, stack.amount());
        }
        return stack;
    }

    /** The same for every stack of a list; empty places (null) stay. */
    public static List<GenericStack> real(List<GenericStack> stacks) {
        return stacks.stream().map(ViewerKeys::real).toList();
    }
}
