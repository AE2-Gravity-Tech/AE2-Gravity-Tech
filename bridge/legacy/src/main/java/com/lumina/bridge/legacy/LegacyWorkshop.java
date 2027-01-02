package com.lumina.bridge.legacy;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.World;
import com.lumina.bridge.recipe.Workshop;

import appeng.api.AEApi;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraftforge.oredict.OreDictionary;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The game's recipes. Those of machines have no names here: each mod keeps its own, and only a recipe viewer knows them all. */
final class LegacyWorkshop implements Workshop {
    private static final int GRID = 3;
    private static final String CRAFTING = "minecraft:crafting";

    @Override
    public Sort sort(@Nullable String id) {
        return Sort.FINE;
    }

    @Override
    public String type(@Nullable String id) {
        return "?";
    }

    @Override
    public List<Table> tables() {
        List<Table> out = new ArrayList<>();
        int n = 0;
        for (IRecipe each : all()) {
            n++;
            try {
                Table table = table(each, n);
                if (table != null)
                    out.add(table);
            } catch (RuntimeException e) {
                // one of a mod that can only answer in its machine
            }
        }
        return out;
    }

    private static @Nullable Table table(IRecipe recipe, int number) {
        List<List<Key>> in = new ArrayList<>();
        int width = laid(recipe, in);
        ItemStack made = recipe.getRecipeOutput();
        if (width < 1 || width > GRID || in.size() > GRID * GRID || Stacks.isEmpty(made))
            return null;
        List<List<Key>> grid = new ArrayList<>();
        for (int i = 0; i < GRID * GRID; i++)
            grid.add(List.of());
        List<Stack> left = new ArrayList<>();
        boolean any = false;
        for (int i = 0; i < in.size(); i++) {
            List<Key> slot = in.get(i);
            if (slot == null)
                continue;
            int at = i / width * GRID + i % width;
            if (slot.isEmpty() || at >= grid.size())
                return null;        // a name with nothing in it: nobody can make it
            grid.set(at, slot);
            any = true;
            ItemStack back = left(Stacks.of(slot.get(0), 1));
            if (!Stacks.isEmpty(back))
                left.add(new Stack(Keys.of(back), Stacks.count(back)));
        }
        return any ? new Table(name(recipe, made, number), CRAFTING, false, grid, new Stack(Keys.of(made), Stacks.count(made)), left) : null;
    }

    /** One that stands for all kinds of an item: the first of them. */
    private static ItemStack usual(ItemStack stack) {
        ItemStack one = Stacks.withCount(stack.copy(), 1);
        if (one.getItemDamage() == OreDictionary.WILDCARD_VALUE)
            one.setItemDamage(0);
        return one;
    }

    private static List<Key> options(Iterable<?> stacks) {
        List<Key> out = new ArrayList<>();
        for (Object each : stacks)
            if (each instanceof ItemStack stack && !Stacks.isEmpty(stack))
                out.add(Keys.of(usual(stack)));
        return out;
    }

    private static @Nullable Key pattern(boolean crafting, NBTTagList in, NBTTagList out, World world) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("in", in);
        tag.setTag("out", out);
        tag.setBoolean("crafting", crafting);
        tag.setBoolean("substitute", crafting);
        //? if >=1.8 {
        ItemStack pattern = AEApi.instance().definitions().items().encodedPattern().maybeStack(1).orElse(ItemStack.EMPTY);
        //?} else {
        /*ItemStack pattern = AEApi.instance().definitions().items().encodedPattern().maybeStack(1).get();
        *///?}
        pattern.setTagCompound(tag);
        try {
            return Ae2Grid.pattern(pattern, ((LegacyWorld) world).world) == null ? null : Keys.of(pattern);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public @Nullable Key pattern(Table of, World world) {
        WorldServer in = ((LegacyWorld) world).world;
        InventoryCrafting grid = new InventoryCrafting(new appeng.container.ContainerNull(), GRID, GRID);
        NBTTagList from = new NBTTagList(), to = new NBTTagList();
        for (int i = 0; i < GRID * GRID; i++) {
            ItemStack each = of.grid().get(i).isEmpty() ? null : Stacks.of(of.grid().get(i).get(0), 1);
            if (each != null)
                grid.setInventorySlotContents(i, each);
            from.appendTag(each == null ? new NBTTagCompound() : each.writeToNBT(new NBTTagCompound()));
        }
        // what the game itself makes of it: another recipe may come first, and AE2 goes by that one
        IRecipe found = find(grid, in);
        ItemStack made = found == null ? null : found.getCraftingResult(grid);
        if (Stacks.isEmpty(made) || !Keys.of(made).equals(of.made().key()) || Stacks.count(made) != of.made().amount())
            return null;
        to.appendTag(made.writeToNBT(new NBTTagCompound()));
        return pattern(true, from, to, world);
    }

    @Override
    public @Nullable Key pattern(List<Stack> in, List<Stack> out, World world) {
        NBTTagList from = written(in), to = written(out);
        return from == null || to == null ? null : pattern(false, from, to, world);
    }

    private static @Nullable NBTTagList written(List<Stack> all) {
        NBTTagList out = new NBTTagList();
        for (Stack each : all) {
            NBTTagCompound one = written(each);
            if (one == null)
                return null;
            out.appendTag(one);
        }
        return out;
    }

    //? if >=1.8 {
    /** A pattern of this AE2 holds items only. */
    private static @Nullable NBTTagCompound written(Stack of) {
        return of.key().handle(Keys.ItemHandle.class) == null || of.amount() > Byte.MAX_VALUE ? null : Stacks.of(of.key(), (int) of.amount()).writeToNBT(new NBTTagCompound());
    }

    private static Iterable<IRecipe> all() {
        return CraftingManager.REGISTRY;
    }

    private static String name(IRecipe recipe, ItemStack made, int number) {
        return String.valueOf(recipe.getRegistryName());
    }

    private static ItemStack left(ItemStack of) {
        return net.minecraftforge.common.ForgeHooks.getContainerItem(of);
    }

    private static @Nullable IRecipe find(InventoryCrafting grid, WorldServer world) {
        return CraftingManager.findMatchingRecipe(grid, world);
    }

    /** What may lie in each place, null for an empty one; returns how wide it is, 0 when it cannot be told. */
    private static int laid(IRecipe recipe, List<List<Key>> in) {
        if (recipe.isDynamic())
            return 0;
        for (net.minecraft.item.crafting.Ingredient each : recipe.getIngredients())
            in.add(each == net.minecraft.item.crafting.Ingredient.EMPTY ? null : options(Arrays.asList(each.getMatchingStacks())));
        return recipe instanceof net.minecraftforge.common.crafting.IShapedRecipe shaped ? shaped.getRecipeWidth() : GRID;
    }
    //?} else {
    /*private static @Nullable NBTTagCompound written(Stack of) {
        appeng.api.storage.data.IAEStack<?> stack = Ae2Stacks.item(of.key(), of.amount());
        return appeng.util.Platform.writeStackNBT(stack != null ? stack : Ae2Stacks.fluid(of.key(), of.amount()), new NBTTagCompound());
    }

    @SuppressWarnings("unchecked")
    private static Iterable<IRecipe> all() {
        return (List<IRecipe>) CraftingManager.getInstance().getRecipeList();
    }

    // they have no names of their own: what is made, and which in the game's list
    private static String name(IRecipe recipe, ItemStack made, int number) {
        return Keys.of(made).id() + "/" + number;
    }

    private static @Nullable ItemStack left(ItemStack of) {
        return of.getItem().hasContainerItem(of) ? of.getItem().getContainerItem(of) : null;
    }

    private static @Nullable IRecipe find(InventoryCrafting grid, WorldServer world) {
        return appeng.util.Platform.findMatchingRecipe(grid, world);
    }

    private static int laid(IRecipe recipe, List<List<Key>> in) {
        if (recipe instanceof net.minecraft.item.crafting.ShapedRecipes shaped)
            return each(Arrays.asList(shaped.recipeItems), in, shaped.recipeWidth);
        if (recipe instanceof net.minecraft.item.crafting.ShapelessRecipes shapeless)
            return each(shapeless.recipeItems, in, GRID);
        if (recipe instanceof net.minecraftforge.oredict.ShapedOreRecipe shaped)
            return each(Arrays.asList(shaped.getInput()), in, width(shaped));
        if (recipe instanceof net.minecraftforge.oredict.ShapelessOreRecipe shapeless)
            return each(shapeless.getInput(), in, GRID);
        if (recipe instanceof appeng.recipes.game.ShapedRecipe shaped)
            return shaped.isEnabled() ? each(Arrays.asList(shaped.getInput()), in, shaped.getWidth()) : 0;
        if (recipe instanceof appeng.recipes.game.ShapelessRecipe shapeless)
            return shapeless.isEnabled() ? each(shapeless.getInput(), in, GRID) : 0;
        return 0;
    }

    // it tells its width to nobody
    private static int width(net.minecraftforge.oredict.ShapedOreRecipe of) {
        return cpw.mods.fml.relauncher.ReflectionHelper.<Integer, net.minecraftforge.oredict.ShapedOreRecipe>getPrivateValue(net.minecraftforge.oredict.ShapedOreRecipe.class, of, "width");
    }

    private static int each(List<?> slots, List<List<Key>> in, int width) {
        for (Object slot : slots) {
            if (slot == null)
                in.add(null);
            else if (slot instanceof ItemStack stack)
                in.add(options(List.of(stack)));
            else if (slot instanceof Iterable<?> many)
                in.add(options(many));
            else if (slot instanceof appeng.api.recipes.IIngredient of)
                try {
                    in.add(of.isAir() ? null : options(Arrays.asList(of.getItemStackSet())));
                } catch (appeng.api.exceptions.RegistrationError | appeng.api.exceptions.MissingIngredientError e) {
                    return 0;
                }
            else
                return 0;
        }
        return width;
    }
    *///?}
}
