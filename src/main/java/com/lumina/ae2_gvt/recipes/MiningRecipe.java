package com.lumina.ae2_gvt.recipes;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * What a kind of probe brings back through the space elevator ({@code ae2_gvt:space_mining}). It stands for a recipe for each
 * mineral of its {@code level} and below ({@link com.lumina.ae2_gvt.elevator.Minerals}): {@code probes} of the {@code probe} and
 * {@code rocks} of the rock the mineral grows in make {@code amount} of it, and {@code rock_amount} more
 * of the rock. Each probe breaks with {@code break_chance}; the others
 * come back. {@code time} is for a mineral of that very level; it halves for each level below.
 * <pre>
 * {"type": "ae2_gvt:space_mining", "probe": "ae2_gvt:gravity_mining_probe", "probes": 16, "rocks": 64, "break_chance": 0.1,
 *  "level": 1, "amount": 512, "rock_amount": 128, "time": 80, "energy": 10000000}
 * </pre>
 */
public record MiningRecipe(ResourceLocation id, Item probe, int probes, int rocks, double breakChance, int level, int amount, int rockAmount,
                           int time, long energy)
        implements Recipe<Container> {
    @Override
    public ResourceLocation getId() {
        return id;
    }

    /** It never lies in slots. */
    @Override
    public boolean matches(Container input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(Container input, RegistryAccess registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    /** That is up to the mineral. */
    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isSpecial() {
        return true;    // not in the recipe book
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Recipes.MINING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return Recipes.MINING.get();
    }

    public static final class Serializer extends RecipeCodecs.JsonSerializer<MiningRecipe> {
        @Override
        protected Codec<MiningRecipe> codec(ResourceLocation id) {
            return RecordCodecBuilder.create(i -> i.group(
                    BuiltInRegistries.ITEM.byNameCodec().fieldOf("probe").forGetter(MiningRecipe::probe),
                    Codec.intRange(1, 4096).optionalFieldOf("probes", 16).forGetter(MiningRecipe::probes),
                    Codec.intRange(1, 4096).optionalFieldOf("rocks", 64).forGetter(MiningRecipe::rocks),
                    Codec.doubleRange(0, 1).optionalFieldOf("break_chance", 0.1).forGetter(MiningRecipe::breakChance),
                    Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("level", 1).forGetter(MiningRecipe::level),
                    Codec.intRange(1, Integer.MAX_VALUE).fieldOf("amount").forGetter(MiningRecipe::amount),
                    Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("rock_amount", 0).forGetter(MiningRecipe::rockAmount),
                    Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("time", 200).forGetter(MiningRecipe::time),
                    Codec.LONG.optionalFieldOf("energy", 0L).forGetter(MiningRecipe::energy)
            ).apply(i, (probe, probes, rocks, chance, level, amount, rockAmount, time, energy) ->
                    new MiningRecipe(id, probe, probes, rocks, chance, level, amount, rockAmount, time, energy)));
        }
    }
}
