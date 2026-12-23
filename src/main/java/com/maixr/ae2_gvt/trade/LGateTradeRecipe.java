package com.maixr.ae2_gvt.trade;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.lumina.ae2_gvt.recipes.Recipes;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** Pure L-Gate trade recipe data and matching. Transaction / item consumption is owned elsewhere. */
public record LGateTradeRecipe(List<SizedIngredient> ingredients, ItemStack result) implements Recipe<Recipes.NoInput> {
    public LGateTradeRecipe {
        ingredients = List.copyOf(ingredients);
        result = result.copy();
        if (ingredients.isEmpty())
            throw new IllegalArgumentException("An L-Gate trade needs at least one ingredient");
        if (result.isEmpty())
            throw new IllegalArgumentException("An L-Gate trade needs a non-empty result");
    }

    /** Do not expose the recipe's mutable stored stack. */
    @Override
    public ItemStack result() {
        return result.copy();
    }

    /**
     * Pure unordered inventory match; extra offered items are allowed. Counts may be split across
     * stacks. Requirements with fewer matching slots are assigned first, with backtracking so
     * overlapping ingredients do not make a valid allocation fail.
     */
    public boolean matchesItems(List<ItemStack> offered) {
        int[] remaining = new int[offered.size()];
        for (int i = 0; i < offered.size(); i++) {
            ItemStack stack = offered.get(i);
            remaining[i] = stack == null || stack.isEmpty() ? 0 : stack.getCount();
        }
        List<SizedIngredient> ordered = new ArrayList<>(ingredients);
        ordered.sort(Comparator.comparingInt(req -> candidateSlots(req, offered)));
        return matchRequirement(ordered, 0, offered, remaining);
    }

    private static int candidateSlots(SizedIngredient requirement, List<ItemStack> offered) {
        int result = 0;
        for (ItemStack stack : offered)
            if (stack != null && !stack.isEmpty() && requirement.ingredient().test(stack))
                result++;
        return result;
    }

    private static boolean matchRequirement(List<SizedIngredient> requirements, int index,
                                            List<ItemStack> offered, int[] remaining) {
        if (index == requirements.size())
            return true;
        SizedIngredient requirement = requirements.get(index);
        long available = 0;
        for (int i = 0; i < offered.size(); i++)
            if (remaining[i] > 0 && offered.get(i) != null && requirement.ingredient().test(offered.get(i)))
                available += remaining[i];
        if (available < requirement.count())
            return false;
        return allocate(requirements, index, requirement, 0, requirement.count(), offered, remaining);
    }

    private static boolean allocate(List<SizedIngredient> requirements, int requirementIndex,
                                    SizedIngredient requirement, int slotIndex, int needed,
                                    List<ItemStack> offered, int[] remaining) {
        if (needed == 0)
            return matchRequirement(requirements, requirementIndex + 1, offered, remaining);
        if (slotIndex >= offered.size())
            return false;

        ItemStack stack = offered.get(slotIndex);
        if (stack == null || stack.isEmpty() || remaining[slotIndex] == 0 || !requirement.ingredient().test(stack))
            return allocate(requirements, requirementIndex, requirement, slotIndex + 1, needed, offered, remaining);

        int maxTake = Math.min(needed, remaining[slotIndex]);
        for (int take = maxTake; take >= 0; take--) {
            remaining[slotIndex] -= take;
            if (allocate(requirements, requirementIndex, requirement, slotIndex + 1, needed - take, offered, remaining))
                return true;
            remaining[slotIndex] += take;
        }
        return false;
    }

    @Override
    public boolean matches(Recipes.NoInput input, Level level) {
        return false; // Not a crafting-grid recipe; call matchesItems from the L-Gate interaction.
    }

    @Override
    public ItemStack assemble(Recipes.NoInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> flattened = NonNullList.create();
        ingredients.forEach(sized -> flattened.add(sized.ingredient()));
        return flattened;
    }

    @Override
    public boolean isSpecial() {
        return true; // World / L-Gate interaction, not the recipe book.
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return LGateTradeRecipes.SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return LGateTradeRecipes.TYPE.get();
    }

    public static final class Serializer implements RecipeSerializer<LGateTradeRecipe> {
        private static final MapCodec<LGateTradeRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                SizedIngredient.FLAT_CODEC.listOf().fieldOf("ingredients").forGetter(LGateTradeRecipe::ingredients),
                Recipes.RESULT.fieldOf("result").forGetter(LGateTradeRecipe::result)
        ).apply(i, LGateTradeRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, LGateTradeRecipe> STREAM_CODEC =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

        @Override
        public MapCodec<LGateTradeRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, LGateTradeRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
