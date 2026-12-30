package com.lumina.bridge.modern;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.crafting.pattern.AECraftingPattern;
import appeng.crafting.pattern.AESmithingTablePattern;
import appeng.crafting.pattern.AEStonecuttingPattern;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkPattern;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
//? if >=1.21 {
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
//?} else {
/*import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The game's own recipes as AE2's patterns, from what lies in a grid. */
final class Workstations {
    private Workstations() {
    }

    private static @Nullable Item item(Key key) {
        AEItemKey item = key.handle(AEItemKey.class);
        return item == null ? null : item.getItem();
    }

    static boolean is(Key machine) {
        Item item = item(machine);
        return item == Items.CRAFTING_TABLE || item == Items.STONECUTTER || item == Items.SMITHING_TABLE;
    }

    static @Nullable Key of(Key pattern, Level level) {
        IPatternDetails details = PatternDetailsHelper.decodePattern(pattern.handle(AEItemKey.class), level);
        Item at = details instanceof AECraftingPattern ? Items.CRAFTING_TABLE : details instanceof AEStonecuttingPattern ? Items.STONECUTTER
                : details instanceof AESmithingTablePattern ? Items.SMITHING_TABLE : null;
        return at == null ? null : Keys.of(AEItemKey.of(at));
    }

    /** One of each in the first {@code places}, and one product; otherwise null. */
    static @Nullable Key pattern(Key workstation, List<NetworkPattern.@Nullable Stack> in, List<NetworkPattern.Stack> out, ServerLevel level) {
        Item at = item(workstation);
        int places = at == Items.CRAFTING_TABLE ? 9 : at == Items.SMITHING_TABLE ? 3 : 1;
        List<ItemStack> grid = new ArrayList<>();
        boolean any = false;
        for (int i = 0; i < in.size(); i++) {
            NetworkPattern.Stack stack = in.get(i);
            if (stack != null && (i >= places || stack.amount() != 1 || item(stack.key()) == null))
                return null;
            any |= stack != null;
            if (i < places)
                grid.add(stack == null ? ItemStack.EMPTY : stack.key().handle(AEItemKey.class).toStack(1));
        }
        if (!any || out.size() != 1 || item(out.get(0).key()) == null || out.get(0).amount() > Integer.MAX_VALUE)
            return null;
        ItemStack made = out.get(0).key().handle(AEItemKey.class).toStack((int) out.get(0).amount());
        ItemStack pattern = at == Items.CRAFTING_TABLE ? crafting(grid, made, level) : at == Items.SMITHING_TABLE ? smithing(grid, made, level) : cutting(grid.get(0), made, level);
        return pattern == null ? null : Keys.of(AEItemKey.of(pattern));
    }

    private static @Nullable ItemStack crafting(List<ItemStack> grid, ItemStack made, ServerLevel level) {
        //? if >=1.21 {
        CraftingInput laid = CraftingInput.of(3, 3, grid);
        //?} else {
        /*TransientCraftingContainer laid = new TransientCraftingContainer(new net.minecraft.world.inventory.AbstractContainerMenu(null, -1) {
            @Override
            public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int slot) {
                return ItemStack.EMPTY;
            }

            @Override
            public boolean stillValid(net.minecraft.world.entity.player.Player player) {
                return false;
            }
        }, 3, 3);
        for (int i = 0; i < 9; i++)
            laid.setItem(i, grid.get(i));
        *///?}
        // more than one recipe may be laid out so
        //? if >=26.1 {
        /*for (var recipe : level.recipeAccess().recipeMap().getRecipesFor(RecipeType.CRAFTING, laid, level).toList())
            if (ItemStack.matches(recipe.value().assemble(laid), made))
        *///?} elif >=1.21 {
        for (var recipe : level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, laid, level))
            if (ItemStack.matches(recipe.value().assemble(laid, level.registryAccess()), made))
        //?} else {
        /*for (var recipe : level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, laid, level))
            if (ItemStack.matches(recipe.assemble(laid, level.registryAccess()), made))
        *///?}
                return PatternDetailsHelper.encodeCraftingPattern(recipe, grid.toArray(new ItemStack[0]), made, false, false);
        return null;
    }

    private static @Nullable ItemStack smithing(List<ItemStack> grid, ItemStack made, ServerLevel level) {
        //? if >=1.21 {
        SmithingRecipeInput laid = new SmithingRecipeInput(grid.get(0), grid.get(1), grid.get(2));
        //?} else {
        /*SimpleContainer laid = new SimpleContainer(grid.toArray(new ItemStack[0]));
        *///?}
        if (grid.stream().anyMatch(ItemStack::isEmpty))
            return null;
        //? if >=26.1 {
        /*for (var recipe : level.recipeAccess().recipeMap().getRecipesFor(RecipeType.SMITHING, laid, level).toList())
            if (ItemStack.matches(recipe.value().assemble(laid), made))
        *///?} elif >=1.21 {
        for (var recipe : level.getRecipeManager().getRecipesFor(RecipeType.SMITHING, laid, level))
            if (ItemStack.matches(recipe.value().assemble(laid, level.registryAccess()), made))
        //?} else {
        /*for (var recipe : level.getRecipeManager().getRecipesFor(RecipeType.SMITHING, laid, level))
            if (ItemStack.matches(recipe.assemble(laid, level.registryAccess()), made))
        *///?}
                return PatternDetailsHelper.encodeSmithingTablePattern(recipe, AEItemKey.of(grid.get(0)), AEItemKey.of(grid.get(1)), AEItemKey.of(grid.get(2)), AEItemKey.of(made), false);
        return null;
    }

    private static @Nullable ItemStack cutting(ItemStack in, ItemStack made, ServerLevel level) {
        //? if >=1.21 {
        SingleRecipeInput laid = new SingleRecipeInput(in);
        //?} else {
        /*SimpleContainer laid = new SimpleContainer(in);
        *///?}
        //? if >=26.1 {
        /*for (var recipe : level.recipeAccess().recipeMap().getRecipesFor(RecipeType.STONECUTTING, laid, level).toList())
            if (ItemStack.matches(recipe.value().assemble(laid), made))
        *///?} elif >=1.21 {
        for (var recipe : level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, laid, level))
            if (ItemStack.matches(recipe.value().assemble(laid, level.registryAccess()), made))
        //?} else {
        /*for (var recipe : level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, laid, level))
            if (ItemStack.matches(recipe.assemble(laid, level.registryAccess()), made))
        *///?}
                return PatternDetailsHelper.encodeStonecuttingPattern(recipe, AEItemKey.of(in), AEItemKey.of(made), false);
        return null;
    }
}
