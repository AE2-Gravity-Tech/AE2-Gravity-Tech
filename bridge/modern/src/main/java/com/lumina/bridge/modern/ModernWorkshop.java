package com.lumina.bridge.modern;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.World;
import com.lumina.bridge.recipe.Workshop;
import net.minecraft.core.registries.BuiltInRegistries;
//? if >=26.1 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
//? if >=1.21 {
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
//?}
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The server's recipes. */
record ModernWorkshop(MinecraftServer server) implements Workshop {
    private static final int GRID = 3;

    /** What the game has of one; 1.20.1 keeps the id in the recipe itself. */
    private record Found(String id, Recipe<?> recipe, Object holder) {
    }

    private List<Found> all() {
        List<Found> out = new ArrayList<>();
        //? if >=26.1 {
        /*server.getRecipeManager().getRecipes().forEach(h -> out.add(new Found(h.id().identifier().toString(), h.value(), h)));
        *///?} elif >=1.21 {
        server.getRecipeManager().getRecipes().forEach(h -> out.add(new Found(h.id().toString(), h.value(), h)));
        //?} else {
        /*server.getRecipeManager().getRecipes().forEach(r -> out.add(new Found(r.getId().toString(), r, r)));
        *///?}
        return out;
    }

    private @Nullable Found found(@Nullable String id) {
        //? if >=26.1 {
        /*Identifier name = id == null ? null : Identifier.tryParse(id);
        Optional<RecipeHolder<?>> there = name == null ? Optional.empty() : server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, name));
        return there.map(h -> new Found(id, h.value(), h)).orElse(null);
        *///?} elif >=1.21 {
        ResourceLocation name = id == null ? null : ResourceLocation.tryParse(id);
        Optional<RecipeHolder<?>> there = name == null ? Optional.empty() : server.getRecipeManager().byKey(name);
        return there.map(h -> new Found(id, h.value(), h)).orElse(null);
        //?} else {
        /*ResourceLocation name = id == null ? null : ResourceLocation.tryParse(id);
        Optional<? extends Recipe<?>> there = name == null ? Optional.empty() : server.getRecipeManager().byKey(name);
        return there.map(r -> new Found(id, r, r)).orElse(null);
        *///?}
    }

    @Override
    public Sort sort(@Nullable String id) {
        Found found = found(id);
        if (found == null)
            return Sort.UNKNOWN;
        if (found.recipe instanceof CraftingRecipe || found.recipe instanceof StonecutterRecipe)
            return Sort.TABLE;
        return found.recipe instanceof SmithingTrimRecipe ? Sort.TRIM : found.recipe.isSpecial() ? Sort.SPECIAL : Sort.FINE;
    }

    @Override
    public String type(@Nullable String id) {
        Found found = found(id);
        return found == null ? "?" : type(found.recipe);
    }

    private static String type(Recipe<?> recipe) {
        return String.valueOf(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()));
    }

    @Override
    public List<Table> tables() {
        List<Table> out = new ArrayList<>();
        for (Found each : all())
            try {
                Table table = table(each);
                if (table != null)
                    out.add(table);
            } catch (RuntimeException e) {
                // one of a mod that can only answer in its machine
            }
        return out;
    }

    /** What may lie in each place as the recipe is shaped, one without a shape in its order; null when it does not fit. */
    private static @Nullable List<List<Key>> grid(Recipe<?> recipe) {
        List<Optional<Ingredient>> in = new ArrayList<>();
        //? if >=26.1 {
        /*if (recipe instanceof ShapedRecipe shaped)
            in.addAll(shaped.getIngredients());
        else
            recipe.placementInfo().ingredients().forEach(i -> in.add(Optional.of(i)));
        *///?} else {
        recipe.getIngredients().forEach(i -> in.add(i.isEmpty() ? Optional.empty() : Optional.of(i)));
        //?}
        int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : GRID;
        if (width > GRID || in.size() > GRID * GRID)
            return null;
        List<List<Key>> out = new ArrayList<>();
        for (int i = 0; i < GRID * GRID; i++)
            out.add(List.of());
        for (int i = 0; i < in.size(); i++) {
            if (in.get(i).isEmpty())
                continue;
            List<Key> options = new ArrayList<>();
            //? if >=26.1 {
            /*in.get(i).get().items().forEach(item -> options.add(Keys.of(AEItemKey.of(new ItemStack(item)))));
            *///?} else {
            for (ItemStack each : in.get(i).get().getItems())
                options.add(Keys.of(AEItemKey.of(each)));
            //?}
            int at = i / width * GRID + i % width;
            if (options.isEmpty() || at >= out.size())
                return null;        // a group with nothing in it: nobody can make it
            out.set(at, options);
        }
        return out.stream().allMatch(List::isEmpty) ? null : out;
    }

    private static ItemStack first(List<Key> slot) {
        return slot.isEmpty() ? ItemStack.EMPTY : slot.get(0).handle(AEItemKey.class).toStack(1);
    }

    private @Nullable Table table(Found of) {
        boolean cuts = of.recipe instanceof StonecutterRecipe;
        if (!cuts && !(of.recipe instanceof CraftingRecipe) || of.recipe.isSpecial())
            return null;
        List<List<Key>> grid = grid(of.recipe);
        if (grid == null)
            return null;
        ItemStack made;
        List<Stack> left = new ArrayList<>();
        //? if >=26.1 {
        /*CraftingInput laid = CraftingInput.of(GRID, GRID, grid.stream().map(ModernWorkshop::first).toList());
        made = of.recipe instanceof StonecutterRecipe cutting ? cutting.assemble(new SingleRecipeInput(first(grid.get(0)))) : ((CraftingRecipe) of.recipe).assemble(laid);
        if (!cuts)
            for (ItemStack each : ((CraftingRecipe) of.recipe).getRemainingItems(laid))
                if (!each.isEmpty())
                    left.add(stack(each));
        *///?} else {
        made = of.recipe.getResultItem(server.registryAccess());
        for (List<Key> slot : grid)
            if (!cuts && first(slot).hasCraftingRemainingItem())
                left.add(stack(first(slot).getCraftingRemainingItem()));
        //?}
        return made.isEmpty() ? null : new Table(of.id, type(of.recipe), cuts, cuts ? List.of(grid.get(0)) : grid, stack(made), left);
    }

    private static Stack stack(ItemStack of) {
        return new Stack(Keys.of(AEItemKey.of(of)), of.getCount());
    }

    private static @Nullable Key checked(@Nullable ItemStack pattern, World world) {
        return pattern == null || PatternDetailsHelper.decodePattern(pattern, ((ModernWorld) world).level()) == null ? null : Keys.of(AEItemKey.of(pattern));
    }

    @Override
    @SuppressWarnings("unchecked")
    public @Nullable Key pattern(Table of, World world) {
        Found found = found(of.id());
        if (found == null)
            return null;
        ItemStack made = of.made().key().handle(AEItemKey.class).toStack((int) of.made().amount());
        try {
            //? if >=1.21 {
            return checked(of.cutting()
                    ? PatternDetailsHelper.encodeStonecuttingPattern((RecipeHolder<StonecutterRecipe>) found.holder, AEItemKey.of(first(of.grid().get(0))), AEItemKey.of(made), true)
                    : PatternDetailsHelper.encodeCraftingPattern((RecipeHolder<CraftingRecipe>) found.holder, of.grid().stream().map(ModernWorkshop::first).toArray(ItemStack[]::new), made, true, false), world);
            //?} else {
            /*return checked(of.cutting() ? PatternDetailsHelper.encodeStonecuttingPattern((StonecutterRecipe) found.holder, AEItemKey.of(first(of.grid().get(0))), AEItemKey.of(made), true)
                    : PatternDetailsHelper.encodeCraftingPattern((CraftingRecipe) found.holder, of.grid().stream().map(ModernWorkshop::first).toArray(ItemStack[]::new), made, true, false), world);
            *///?}
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static List<GenericStack> stacks(List<Stack> of) {
        return of.stream().map(s -> new GenericStack(Keys.toAe(s.key()), s.amount())).toList();
    }

    @Override
    public @Nullable Key pattern(List<Stack> in, List<Stack> out, World world) {
        try {
            //? if >=1.21 {
            return checked(PatternDetailsHelper.encodeProcessingPattern(stacks(in), stacks(out)), world);
            //?} else {
            /*return checked(PatternDetailsHelper.encodeProcessingPattern(stacks(in).toArray(new GenericStack[0]), stacks(out).toArray(new GenericStack[0])), world);
            *///?}
        } catch (RuntimeException e) {
            return null;
        }
    }
}
