package com.lumina.bridge.legacy;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.content.Items;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.World;

import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.crafting.ICraftingPatternDetails;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

/** Things saved and named without a network. */
final class LegacyItems implements Items {
    static final LegacyItems INSTANCE = new LegacyItems();

    private LegacyItems() {
    }

    /** The one with number 0. */
    @Override
    public @Nullable Key named(String id) {
        ItemStack known = Recipes.known(id);
        if (known != null)
            return Keys.of(known.copy());
        if (id.startsWith("ae2:"))      // as recipes write what AE2 calls otherwise in each version
            return Keys.of(Recipes.ae2(id.substring(4)));
        //? if >=1.8 {
        Item item = Item.REGISTRY.getObject(new net.minecraft.util.ResourceLocation(id));
        //?} else {
        /*Item item = (Item) Item.itemRegistry.getObject(id);
        *///?}
        return item == null ? null : Keys.of(new ItemStack(item, 1, 0));
    }

    @Override
    public java.util.List<Key> all(String name) {
        java.util.List<Key> out = new java.util.ArrayList<>();
        if (name.startsWith("ore:"))
            for (ItemStack each : net.minecraftforge.oredict.OreDictionary.getOres(name.substring(4)))
                out.add(Keys.of(new ItemStack(each.getItem(), 1, each.getItemDamage() == net.minecraftforge.oredict.OreDictionary.WILDCARD_VALUE ? 0 : each.getItemDamage())));
        else if (named(name) != null)
            out.add(named(name));
        return out;
    }

    @Override
    public Key with(Key item, Data data) {
        ItemStack stack = Stacks.of(item, 1);
        stack.setTagCompound(Nbt.toNbt(data));
        return Keys.of(stack);
    }

    @Override
    public Data write(Key key) {
        Keys.FluidHandle fluid = key.handle(Keys.FluidHandle.class);
        if (fluid != null)
            return new Data().put("fluid", Nbt.fromNbt(fluid.toStack(1).writeToNBT(new NBTTagCompound())));
        return new Data().put("item", item(key.handle(Keys.ItemHandle.class).toStack(1)));
    }

    @Override
    public @Nullable Key read(Data data) {
        if (data.contains("fluid")) {
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(Nbt.toNbt(data.getData("fluid")));
            return fluid == null ? null : Keys.of(fluid);
        }
        return Stacks.key(stack(data.getData("item")));
    }

    @Override
    public boolean matches(Key key, String name) {
        Keys.ItemHandle item = key.handle(Keys.ItemHandle.class);
        return item != null && Recipes.is(item.toStack(1), name);
    }

    @Override
    public Key mark(String id, Key origin) {
        return Keys.of(((MarkItem) named(id).handle(Keys.ItemHandle.class).item()).of(origin));
    }

    @Override
    public boolean isMark(Key key) {
        Keys.ItemHandle item = key.handle(Keys.ItemHandle.class);
        return item != null && item.item() instanceof MarkItem;
    }

    @Override
    public @Nullable Key origin(Key mark) {
        return isMark(mark) ? MarkItem.origin(Stacks.of(mark, 1)) : null;
    }

    @Override
    public Key craftingCard() {
        //? if >=1.8 {
        return Keys.of(appeng.api.AEApi.instance().definitions().materials().cardCrafting().maybeStack(1).get());
        //?} else {
        /*return Keys.of((ItemStack) appeng.api.AEApi.instance().definitions().materials().cardCrafting().maybeStack(1).get());
        *///?}
    }

    @Override
    public Key speedCard() {
        //? if >=1.8 {
        return Keys.of(appeng.api.AEApi.instance().definitions().materials().cardSpeed().maybeStack(1).get());
        //?} else {
        /*return Keys.of((ItemStack) appeng.api.AEApi.instance().definitions().materials().cardSpeed().maybeStack(1).get());
        *///?}
    }

    /** One without data is a blank that lost what it was. */
    @Override
    public boolean isPattern(Key key) {
        Keys.ItemHandle item = key.handle(Keys.ItemHandle.class);
        return item != null && item.tag() != null && item.item() instanceof ICraftingPatternItem;
    }

    @Override
    public com.lumina.bridge.network.@Nullable NetworkPattern pattern(Key pattern, World world) {
        Keys.ItemHandle item = pattern.handle(Keys.ItemHandle.class);
        ICraftingPatternDetails details = item == null ? null : Ae2Grid.pattern(item.toStack(1), ((LegacyWorld) world).world);
        return details == null ? null : Ae2Grid.read(details, ((LegacyWorld) world).world);
    }

    @Override
    public boolean isForAssembler(Key pattern, World world) {
        Keys.ItemHandle item = pattern.handle(Keys.ItemHandle.class);
        ICraftingPatternDetails details = item == null ? null : Ae2Grid.pattern(item.toStack(1), ((LegacyWorld) world).world);
        return details != null && details.isCraftable();
    }

    /** By name: the numbers items are saved with may differ in another world. */
    static Data item(ItemStack stack) {
        //? if >=1.8 {
        return Nbt.fromNbt(stack.writeToNBT(new NBTTagCompound()));
        //?} else {
        /*NBTTagCompound tag = stack.writeToNBT(new NBTTagCompound());
        tag.setString("name", String.valueOf(Item.itemRegistry.getNameForObject(stack.getItem())));
        return Nbt.fromNbt(tag);
        *///?}
    }

    static @Nullable ItemStack stack(Data data) {
        NBTTagCompound tag = Nbt.toNbt(data);
        //? if >=1.8 {
        ItemStack stack = new ItemStack(tag);
        //?} else {
        /*Item item = (Item) Item.itemRegistry.getObject(tag.getString("name"));
        if (item == null)
            return null;
        tag.setShort("id", (short) Item.getIdFromItem(item));
        ItemStack stack = ItemStack.loadItemStackFromNBT(tag);
        *///?}
        return Stacks.isEmpty(stack) ? null : stack;
    }
}
