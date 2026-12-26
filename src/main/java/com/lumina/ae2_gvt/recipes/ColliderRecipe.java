package com.lumina.ae2_gvt.recipes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.lumina.ae2_gvt.graviton.Gravitons;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

import com.mojang.serialization.Codec;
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

/**
 * What a run of the graviton collider ({@code ae2_gvt:graviton_collider}) uses up and makes: items and {@code energy} FE, spread
 * over {@code time} ticks, into anything AE2 can hold.
 * <pre>
 * {"type": "ae2_gvt:graviton_collider",
 *  "ingredients": [{"item": "ae2_gvt:gravity_dust", "count": 64}],
 *  "results": [{"#t": "ae2_gvt:graviton", "id": "graviton", "#": 262144}],
 *  "time": 20, "energy": 5000000000}
 * </pre>
 */
public record ColliderRecipe(List<SizedIngredient> ingredients, List<GenericStack> results, int time, long energy)
        implements Recipe<Recipes.NoInput> {
    /** Of these amounts, what so many runs use up; null when they are not enough. */
    public @Nullable Map<AEKey, Long> take(Map<AEKey, Long> have, long runs) {
        Map<AEKey, Long> used = new LinkedHashMap<>();
        for (SizedIngredient ingredient : ingredients) {
            if (!RecipeAmounts.fits(ingredient.count(), runs))
                return null;
            long need = ingredient.count() * runs;
            for (var entry : have.entrySet()) {
                if (need <= 0)
                    break;
                if (!(entry.getKey() instanceof AEItemKey item) || !ingredient.ingredient().test(item.toStack()))
                    continue;
                long n = Math.min(need, entry.getValue() - used.getOrDefault(item, 0L));
                if (n > 0) {
                    used.merge(item, n, Long::sum);
                    need -= n;
                }
            }
            if (need > 0)
                return null;
        }
        return used;
    }

    /** The runs, up to {@code limit}, that these amounts cover. */
    public long most(Map<AEKey, Long> have, long limit) {
        if (ingredients.isEmpty() || limit <= 0 || take(have, 1) == null)
            return 0;
        long low = 1, high = limit;
        while (low < high) {
            long mid = low + (high - low + 1) / 2;
            if (take(have, mid) != null)
                low = mid;
            else
                high = mid - 1;
        }
        return low;
    }

    /** One of each ingredient, in its amount, to show. */
    public List<GenericStack> inputs() {
        return ingredients.stream().filter(in -> in.ingredient().getItems().length > 0)
                .map(in -> new GenericStack(AEItemKey.of(in.ingredient().getItems()[0]), in.count())).toList();
    }

    /** It never lies in slots: the collider asks {@link #take}. */
    @Override
    public boolean matches(Recipes.NoInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(Recipes.NoInput input, HolderLookup.Provider registries) {
        return getResultItem(registries);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return results.isEmpty() ? ItemStack.EMPTY : Gravitons.shown(results.get(0));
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
        return Recipes.COLLIDER_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return Recipes.COLLIDER.get();
    }

    public static final class Serializer implements RecipeSerializer<ColliderRecipe> {
        private static final MapCodec<ColliderRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                SizedIngredient.FLAT_CODEC.listOf().fieldOf("ingredients").forGetter(ColliderRecipe::ingredients),
                GenericStack.CODEC.listOf().fieldOf("results").forGetter(ColliderRecipe::results),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("time", 20).forGetter(ColliderRecipe::time),
                Codec.LONG.optionalFieldOf("energy", 0L).forGetter(ColliderRecipe::energy)
        ).apply(i, ColliderRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ColliderRecipe> STREAM_CODEC = StreamCodec.composite(
                SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), ColliderRecipe::ingredients,
                GenericStack.STREAM_CODEC.apply(ByteBufCodecs.list()), ColliderRecipe::results,
                ByteBufCodecs.VAR_INT, ColliderRecipe::time,
                ByteBufCodecs.VAR_LONG, ColliderRecipe::energy,
                ColliderRecipe::new);

        @Override
        public MapCodec<ColliderRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ColliderRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
