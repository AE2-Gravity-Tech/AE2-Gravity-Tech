package com.lumina.ae2_gvt.factory;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.lumina.ae2_gvt.payload.FactoryCircuitsPayload;
import com.lumina.ae2_gvt.recipes.BorrowedRecipes;
import com.lumina.ae2_gvt.recipes.GravityProcessingRecipe;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The circuit numbers of the gravity factory's recipes, its own and the borrowed ones ({@link Circuits}); kept with the world. */
public final class FactoryCircuits {
    private static volatile Map<ResourceLocation, Integer> numbers = Map.of();
    /** what they were made from */
    private static WeakReference<RecipeManager> from = new WeakReference<>(null);

    private FactoryCircuits() {
    }

    /** 0 if the recipe needs none. */
    public static int of(ResourceLocation recipe) {
        return numbers.getOrDefault(recipe, 0);
    }

    /** From the server, for JEI and EMI. */
    public static void set(Map<ResourceLocation, Integer> all) {
        numbers = Map.copyOf(all);
    }

    static void update(ServerLevel level) {
        RecipeManager now = level.getServer().getRecipeManager();
        if (from.get() == now)
            return;
        List<Circuits.Recipe> recipes = new ArrayList<>();
        for (var list : List.of(BorrowedRecipes.own(level), BorrowedRecipes.of(level)))
            for (var holder : list)
                recipes.add(recipe(holder));
        Saved saved = level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Saved::new, Saved::load), Saved.NAME);
        Map<String, Integer> before = Map.copyOf(saved.numbers);
        Map<String, Integer> all = Circuits.number(recipes, saved.numbers);
        if (!before.equals(saved.numbers))
            saved.setDirty();
        set(all.entrySet().stream().collect(Collectors.toMap(e -> ResourceLocation.parse(e.getKey()), Map.Entry::getValue)));
        from = new WeakReference<>(now);
    }

    /** To who joins, or to all after a reload. */
    static void sync(OnDatapackSyncEvent event) {
        update(event.getPlayerList().getServer().overworld());
        var packet = new FactoryCircuitsPayload(numbers);
        List<ServerPlayer> players = event.getPlayer() != null ? List.of(event.getPlayer()) : event.getPlayerList().getPlayers();
        for (ServerPlayer player : players)
            PacketDistributor.sendToPlayer(player, packet);
    }

    private static Circuits.Recipe recipe(RecipeHolder<GravityProcessingRecipe> holder) {
        GravityProcessingRecipe r = holder.value();
        List<Set<Object>> materials = new ArrayList<>();
        r.ingredients().forEach(in -> materials.add(items(in.ingredient())));
        r.catalysts().forEach(catalyst -> materials.add(items(catalyst)));
        for (var in : r.fluidIngredients()) {
            Set<Object> fluids = new HashSet<>();
            for (var fluid : in.getFluids())
                fluids.add(AEFluidKey.of(fluid));
            materials.add(fluids);
        }
        for (GenericStack cost : r.networkCosts())
            materials.add(Set.of(cost.what()));
        return new Circuits.Recipe(holder.id().toString(), materials, r.outputs().stream().map(GenericStack::what).collect(Collectors.toSet()));
    }

    private static Set<Object> items(Ingredient ingredient) {
        Set<Object> keys = new HashSet<>();
        for (var stack : ingredient.getItems())
            if (!stack.isEmpty() && !stack.is(Items.BARRIER))       // a barrier stands for an empty tag
                keys.add(AEItemKey.of(stack));
        return keys;
    }

    private static final class Saved extends SavedData {
        private static final String NAME = "ae2_gvt_factory_circuits";
        /** Of recipes that are gone too: they may come back. */
        private final Map<String, Integer> numbers = new HashMap<>();

        private static Saved load(CompoundTag tag, HolderLookup.Provider registries) {
            Saved saved = new Saved();
            CompoundTag all = tag.getCompound("numbers");
            for (String id : all.getAllKeys())
                saved.numbers.put(id, all.getInt(id));
            return saved;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag all = new CompoundTag();
            numbers.forEach(all::putInt);
            tag.put("numbers", all);
            return tag;
        }
    }
}
