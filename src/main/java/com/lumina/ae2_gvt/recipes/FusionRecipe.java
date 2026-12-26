package com.lumina.ae2_gvt.recipes;

import java.util.List;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.util.ConfigInventory;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * A 核融合發生器 reaction ({@code ae2_gvt:fusion}): base materials and a seed of what it makes, in any
 * of the input slots, make far more of it; it runs {@code time} ticks at {@code temperature} K or
 * hotter, and while it runs the chamber gives back {@code power} times the energy going in. Besides the
 * items of {@code ingredients}, {@code keys} takes anything else AE2 can hold (fluids, gravitons …).
 * <pre>
 * {"type": "ae2_gvt:fusion",
 *  "ingredients": [{"item": "ae2:fluix_crystal", "count": 256}],
 *  "results": [{"id": "ae2_gvt:gravity_dust", "count": 1024}],
 *  "keys": [{"#c": "ae2:f", "id": "minecraft:water", "#": 1000}],
 *  "temperature": 15000, "time": 40, "power": 1.5}
 * </pre>
 */
public record FusionRecipe(ResourceLocation id, List<SizedIngredient> ingredients, List<GenericStack> keys, List<ItemStack> results,
                           int temperature, int time, double power) implements Recipe<Container> {

    /** The controller's input slots (as a container the recipe is asked about). */
    public static final class Input extends SimpleContainer {
        private final ConfigInventory slots;

        public Input(ConfigInventory slots) {
            super(0);
            this.slots = slots;
        }

        public ConfigInventory slots() {
            return slots;
        }

        @Override
        public ItemStack getItem(int index) {
            return slots.getKey(index) instanceof AEItemKey item ? item.toStack() : ItemStack.EMPTY;
        }

        @Override
        public int getContainerSize() {
            return slots.size();
        }
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    /** What a reaction makes. */
    public List<GenericStack> outputs() {
        return results.stream().map(GenericStack::fromItemStack).toList();
    }

    /** How much each slot gives, or null when the inputs don't cover the reaction. */
    public long[] take(Input input) {
        return take(input, 1);
    }

    /** The same for {@code runs} reactions at once. */
    public long[] take(Input input, long runs) {
        ConfigInventory slots = input.slots();
        long[] left = new long[slots.size()];
        for (int i = 0; i < left.length; i++)
            left[i] = slots.getAmount(i);
        long[] taken = new long[slots.size()];
        for (SizedIngredient ingredient : ingredients) {
            if (!RecipeAmounts.fits(ingredient.count(), runs))
                return null;
            long need = ingredient.count() * runs;
            for (int i = 0; i < left.length && need > 0; i++)
                if (ingredient.ingredient().test(input.getItem(i)))
                    need -= takeFrom(i, need, left, taken);
            if (need > 0)
                return null;
        }
        for (GenericStack key : keys) {
            if (!RecipeAmounts.fits(key.amount(), runs))
                return null;
            long need = key.amount() * runs;
            for (int i = 0; i < left.length && need > 0; i++)
                if (key.what().equals(slots.getKey(i)))
                    need -= takeFrom(i, need, left, taken);
            if (need > 0)
                return null;
        }
        return taken;
    }

    private static long takeFrom(int slot, long need, long[] left, long[] taken) {
        long n = Math.min(need, left[slot]);
        left[slot] -= n;
        taken[slot] += n;
        return n;
    }

    @Override
    public boolean matches(Container input, Level level) {
        return input instanceof Input in && take(in) != null;
    }

    @Override
    public ItemStack assemble(Container input, RegistryAccess registries) {
        return results.isEmpty() ? ItemStack.EMPTY : results.get(0).copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return results.isEmpty() ? ItemStack.EMPTY : results.get(0);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        ingredients.forEach(i -> list.add(i.ingredient()));
        return list;
    }

    @Override
    public boolean isSpecial() {
        return true;    // not in the recipe book
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Recipes.FUSION_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return Recipes.FUSION.get();
    }

    public static final class Serializer extends RecipeCodecs.JsonSerializer<FusionRecipe> {
        @Override
        protected Codec<FusionRecipe> codec(ResourceLocation id) {
            return RecordCodecBuilder.create(i -> i.group(
                    RecipeCodecs.SIZED.listOf().optionalFieldOf("ingredients", List.of()).forGetter(FusionRecipe::ingredients),
                    RecipeCodecs.GENERIC_STACK.listOf().optionalFieldOf("keys", List.of()).forGetter(FusionRecipe::keys),
                    RecipeCodecs.RESULT.listOf().fieldOf("results").forGetter(FusionRecipe::results),
                    Codec.INT.fieldOf("temperature").forGetter(FusionRecipe::temperature),
                    Codec.INT.optionalFieldOf("time", 40).forGetter(FusionRecipe::time),
                    Codec.DOUBLE.optionalFieldOf("power", 1.0).forGetter(FusionRecipe::power)
            ).apply(i, (ingredients, keys, results, temperature, time, power) ->
                    new FusionRecipe(id, ingredients, keys, results, temperature, time, power)));
        }
    }
}
