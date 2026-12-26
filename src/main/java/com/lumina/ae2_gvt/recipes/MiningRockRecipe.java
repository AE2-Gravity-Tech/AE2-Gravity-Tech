package com.lumina.ae2_gvt.recipes;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * The rock that ores take in the space elevator ({@code ae2_gvt:mining_rock}): what is written here goes before what world generation
 * says ({@code OreSurvey}). An ore is an item; of those that give the same when mined, the one written here is what comes back. Things
 * that are in no ore tag can be mined by being written here too. {@code level} is that of the probe, 1 to 3; without it how rare the
 * ore is decides. Items of mods that are not there are left out. Another recipe for the same ore goes before this mod's.
 * <pre>
 * {"type": "ae2_gvt:mining_rock", "rock": "ae2:sky_stone_block", "level": 2, "ores": ["ae2:certus_quartz_crystal"]}
 * </pre>
 */
public record MiningRockRecipe(ResourceLocation id, ResourceLocation rock, List<ResourceLocation> ores, int level) implements Recipe<Container> {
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
        return Recipes.MINING_ROCK_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return Recipes.MINING_ROCK.get();
    }

    public static final class Serializer extends RecipeCodecs.JsonSerializer<MiningRockRecipe> {
        @Override
        protected Codec<MiningRockRecipe> codec(ResourceLocation id) {
            return RecordCodecBuilder.create(i -> i.group(
                    ResourceLocation.CODEC.fieldOf("rock").forGetter(MiningRockRecipe::rock),
                    ResourceLocation.CODEC.listOf().fieldOf("ores").forGetter(MiningRockRecipe::ores),
                    Codec.intRange(0, 3).optionalFieldOf("level", 0).forGetter(MiningRockRecipe::level)
            ).apply(i, (rock, ores, level) -> new MiningRockRecipe(id, rock, ores, level)));
        }
    }
}
