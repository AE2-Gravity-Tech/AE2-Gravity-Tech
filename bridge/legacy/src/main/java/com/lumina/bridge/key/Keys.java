package com.lumina.bridge.key;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

/** Wrapping and unwrapping of {@link Key}, for the versions whose items have a number next to their name. */
public final class Keys {
    // one Key per kind of thing; the set of distinct ones in a world stays small, so it is never trimmed
    private static final Map<Object, Key> CACHE = new ConcurrentHashMap<>();

    /** One kind of item: {@code number} is its wear when it has any, else what tells it from the others of its name. */
    public record ItemHandle(Item item, int number, @Nullable NBTTagCompound tag) {
        public ItemStack toStack(int amount) {
            ItemStack stack = new ItemStack(item, amount, number);
            if (tag != null)
                stack.setTagCompound((NBTTagCompound) tag.copy());
            return stack;
        }
    }

    public record FluidHandle(Fluid fluid, @Nullable NBTTagCompound tag) {
        public FluidStack toStack(int amount) {
            FluidStack stack = new FluidStack(fluid, amount);
            if (tag != null)
                stack.tag = (NBTTagCompound) tag.copy();
            return stack;
        }
    }

    private Keys() {
    }

    /** The same kind of item always gives the same instance; its amount is left out. */
    public static Key of(ItemStack stack) {
        // the stack's own tag to look with, a copy of it to keep: it may change with the stack
        Key known = CACHE.get(new ItemHandle(stack.getItem(), stack.getItemDamage(), stack.getTagCompound()));
        return known != null ? known : CACHE.computeIfAbsent(new ItemHandle(stack.getItem(), stack.getItemDamage(), copy(stack.getTagCompound())),
                h -> wrap((ItemHandle) h));
    }

    public static Key of(FluidStack stack) {
        Key known = CACHE.get(new FluidHandle(stack.getFluid(), stack.tag));
        return known != null ? known : CACHE.computeIfAbsent(new FluidHandle(stack.getFluid(), copy(stack.tag)), h -> wrap((FluidHandle) h));
    }

    private static @Nullable NBTTagCompound copy(@Nullable NBTTagCompound tag) {
        return tag == null ? null : (NBTTagCompound) tag.copy();
    }

    /** What {@link Key#variety()} says of an item: its name, with its number where that is not wear. */
    static String varietyOf(String name, int number, boolean wears) {
        return wears ? name : name + "@" + number;
    }

    private static Key wrap(ItemHandle h) {
        ItemStack one = h.toStack(1);
        //? if >=1.8 {
        String name = String.valueOf(Item.REGISTRY.getNameForObject(h.item()));
        //?} else {
        /*String name = String.valueOf(Item.itemRegistry.getNameForObject(h.item()));
        *///?}
        return new Key(Key.Kind.ITEM, name, varietyOf(name, h.number(), h.item().isDamageable()), "", 1, one.getMaxStackSize(), h,
                one::getDisplayName, () -> "Items", Keys::looselyEqual);
    }

    private static Key wrap(FluidHandle h) {
        FluidStack bucket = h.toStack(1000);
        return new Key(Key.Kind.FLUID, h.fluid().getName(), "B", 1000, 1, h, bucket::getLocalizedName, () -> "Fluids", Keys::looselyEqual);
    }

    /** The same item with the same number (so the same durability), whatever else is on them. */
    private static boolean looselyEqual(Key a, Key b) {
        ItemHandle x = a.handle(ItemHandle.class), y = b.handle(ItemHandle.class);
        return x != null && y != null && x.item() == y.item() && x.number() == y.number();
    }
}
