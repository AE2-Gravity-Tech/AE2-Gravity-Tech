package com.lumina.bridge.legacy;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;

import net.minecraft.item.ItemStack;

/** An empty stack is null on 1.7.10 and an object of its own on 1.12.2: here it is always asked the same way. */
final class Stacks {
    //? if >=1.11 {
    static final ItemStack EMPTY = ItemStack.EMPTY;
    //?} else {
    /*static final @Nullable ItemStack EMPTY = null;
    *///?}

    private Stacks() {
    }

    static boolean isEmpty(@Nullable ItemStack stack) {
        //? if >=1.11 {
        return stack == null || stack.isEmpty();
        //?} else {
        /*return stack == null || stack.stackSize <= 0;
        *///?}
    }

    static int count(@Nullable ItemStack stack) {
        //? if >=1.11 {
        return isEmpty(stack) ? 0 : stack.getCount();
        //?} else {
        /*return isEmpty(stack) ? 0 : stack.stackSize;
        *///?}
    }

    static ItemStack withCount(ItemStack stack, int count) {
        ItemStack copy = stack.copy();
        //? if >=1.11 {
        copy.setCount(count);
        //?} else {
        /*copy.stackSize = count;
        *///?}
        return copy;
    }

    static @Nullable Key key(@Nullable ItemStack stack) {
        return isEmpty(stack) ? null : Keys.of(stack);
    }

    static ItemStack of(Key key, int count) {
        return key.handle(Keys.ItemHandle.class).toStack(count);
    }

    static boolean same(ItemStack a, ItemStack b) {
        return Keys.of(a).equals(Keys.of(b));
    }
}
