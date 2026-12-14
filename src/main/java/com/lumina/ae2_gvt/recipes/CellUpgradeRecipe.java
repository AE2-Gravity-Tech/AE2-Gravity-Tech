package com.lumina.ae2_gvt.recipes;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Upgrades a storage cell in a crafting grid ({@code ae2_gvt:cell_upgrade}): the cell and the bigger component go in, the bigger
 * cell (with the contents, filter and upgrades of the old one) and the old cell's component come out. AE2 for 1.20.1 has no
 * recipe type for this (1.21 has {@code ae2:storage_cell_upgrade}).
 * <pre>
 * {"type": "ae2_gvt:cell_upgrade", "input_cell": "ae2_gvt:graviton_storage_cell_1k", "input_component": "ae2_gvt:graviton_cell_component_4k",
 *  "result_cell": "ae2_gvt:graviton_storage_cell_4k", "result_component": "ae2_gvt:graviton_cell_component_1k"}
 * </pre>
 */
public record CellUpgradeRecipe(ResourceLocation id, Item inputCell, Item inputComponent, Item resultCell, Item resultComponent)
        implements CraftingRecipe {
    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public CraftingBookCategory category() {
        return CraftingBookCategory.MISC;
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        boolean cell = false, component = false;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack stack = grid.getItem(i);
            if (stack.isEmpty())
                continue;
            if (stack.is(inputCell) && !cell)
                cell = true;
            else if (stack.is(inputComponent) && !component)
                component = true;
            else
                return false;
        }
        return cell && component;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess registries) {
        ItemStack result = new ItemStack(resultCell);
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack stack = grid.getItem(i);
            if (stack.is(inputCell) && stack.hasTag())
                result.setTag(stack.getTag().copy());
        }
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
        NonNullList<ItemStack> rest = NonNullList.withSize(grid.getContainerSize(), ItemStack.EMPTY);
        for (int i = 0; i < rest.size(); i++)
            if (grid.getItem(i).is(inputComponent))
                rest.set(i, new ItemStack(resultComponent));
        return rest;
    }

    /** What JEI / EMI show: the cell and the bigger component. */
    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, Ingredient.of(inputCell), Ingredient.of(inputComponent));
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return new ItemStack(resultCell);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Recipes.CELL_UPGRADE_SERIALIZER.get();
    }

    private static final Codec<Item> ITEM = BuiltInRegistries.ITEM.byNameCodec();

    public static final class Serializer extends RecipeCodecs.JsonSerializer<CellUpgradeRecipe> {
        @Override
        protected Codec<CellUpgradeRecipe> codec(ResourceLocation id) {
            return RecordCodecBuilder.create(i -> i.group(
                    ITEM.fieldOf("input_cell").forGetter(CellUpgradeRecipe::inputCell),
                    ITEM.fieldOf("input_component").forGetter(CellUpgradeRecipe::inputComponent),
                    ITEM.fieldOf("result_cell").forGetter(CellUpgradeRecipe::resultCell),
                    ITEM.fieldOf("result_component").forGetter(CellUpgradeRecipe::resultComponent)
            ).apply(i, (ic, icomp, rc, rcomp) -> new CellUpgradeRecipe(id, ic, icomp, rc, rcomp)));
        }
    }
}
