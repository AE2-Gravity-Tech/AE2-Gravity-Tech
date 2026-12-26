package com.lumina.ae2_gvt.elevator;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;

import com.lumina.ae2_gvt.config.ServerConfig;
import com.lumina.ae2_gvt.payload.OreFindsPayload;
import com.lumina.ae2_gvt.recipes.MiningRecipe;
import com.lumina.ae2_gvt.recipes.RecipeAmounts;
import com.lumina.ae2_gvt.recipes.Recipes;
import com.lumina.lmb.assembly.AssemblyRecipe;
import com.lumina.lmb.assembly.AssemblyRecipes;

import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The space elevator's recipes: a {@link MiningRecipe} for each kind of probe, times the {@link Minerals} it is good for. */
public final class MiningRecipes implements AssemblyRecipes {
    static final MiningRecipes INSTANCE = new MiningRecipes();

    /** The server's, until its recipes, and with them the tags, are loaded again. */
    private WeakReference<RecipeManager> from = new WeakReference<>(null);
    private Map<ResourceLocation, Entry> known = Map.of();

    private MiningRecipes() {
    }

    /** One kind of probe on one mineral, by the rock it grows in; the mineral's circuit, or 0 if the probe finds nothing else in that rock. */
    public record Entry(ResourceLocation id, MiningRecipe recipe, Item mineral, Minerals.Find find, int circuit) implements AssemblyRecipe {
        private AEItemKey probeKey() {
            return AEItemKey.of(recipe.probe());
        }

        private AEItemKey mineralKey() {
            return AEItemKey.of(mineral);
        }

        private AEItemKey rockKey() {
            return AEItemKey.of(find.rock());
        }

        /** Ticks of a run: half as long (or what the config says) for each level the probe is above what the mineral takes. */
        public int time() {
            return (int) Math.max(1, recipe.time() / Math.pow(ServerConfig.of(ServerConfig.ELEVATOR_SPEEDUP), Math.max(0, recipe.level() - find.level())));
        }

        public List<GenericStack> inputs() {
            return List.of(new GenericStack(probeKey(), recipe.probes()), new GenericStack(rockKey(), recipe.rocks()));
        }

        /** The mineral first. The probes that come back are extra: how many is not known before. */
        @Override
        public List<GenericStack> outputs() {
            GenericStack found = new GenericStack(mineralKey(), recipe.amount());
            return recipe.rockAmount() > 0 ? List.of(found, new GenericStack(rockKey(), recipe.rockAmount())) : List.of(found);
        }

        /** The runs that make just these; 0 if none do. The rock may be left out of a pattern. */
        private long runsFor(Map<AEKey, Long> wanted) {
            Long amount = wanted.get(mineralKey());
            if (amount == null || amount % recipe.amount() != 0)
                return 0;
            long runs = amount / recipe.amount();
            if (wanted.size() == 1)
                return runs;
            Long rock = wanted.get(rockKey());
            return wanted.size() == 2 && rock != null && RecipeAmounts.fits(recipe.rockAmount(), runs) && rock == recipe.rockAmount() * runs ? runs : 0;
        }

        @Override
        public long most(Map<AEKey, Long> have, long limit) {
            return Math.max(0, Math.min(limit, Math.min(have.getOrDefault(probeKey(), 0L) / recipe.probes(),
                    have.getOrDefault(rockKey(), 0L) / recipe.rocks())));
        }

        @Override
        public Map<AEKey, Long> usedUp(Map<AEKey, Long> have, long runs) {
            Map<AEKey, Long> used = new LinkedHashMap<>();
            used.put(probeKey(), recipe.probes() * runs);
            used.put(rockKey(), recipe.rocks() * runs);
            return used;
        }

        @Override
        public boolean takes(AEKey key) {
            return key.equals(probeKey()) || key.equals(rockKey());
        }
    }

    /** All of them; made anew each time, so to be kept by who needs them often. */
    public static List<Entry> list(RecipeManager recipes) {
        List<Entry> list = new ArrayList<>();
        Map<ResourceLocation, Item> minerals = Minerals.all();
        for (RecipeHolder<MiningRecipe> holder : recipes.getAllRecipesFor(Recipes.MINING.get())) {
            Map<Item, Long> inRock = minerals.values().stream().map(Minerals::find).filter(find -> find.level() <= holder.value().level())
                    .collect(Collectors.groupingBy(Minerals.Find::rock, Collectors.counting()));
            minerals.forEach((name, mineral) -> {
                Minerals.Find find = Minerals.find(mineral);
                if (find.level() <= holder.value().level())
                    list.add(new Entry(holder.id().withSuffix("/" + name.getNamespace() + "/" + name.getPath()), holder.value(), mineral, find,
                            inRock.get(find.rock()) > 1 ? find.number() : 0));
            });
        }
        return list;
    }

    /** To who joins, or to all after a reload; both are before the recipes are sent, which JEI and EMI read ours by. */
    static void sync(OnDatapackSyncEvent event) {
        OreSurvey.update(event.getPlayerList().getServer().overworld());
        OreFindsPayload packet = Minerals.packet();
        List<ServerPlayer> players = event.getPlayer() != null ? List.of(event.getPlayer()) : event.getPlayerList().getPlayers();
        for (ServerPlayer player : players)
            PacketDistributor.sendToPlayer(player, packet);
    }

    private Map<ResourceLocation, Entry> known(Level level) {
        if (level.isClientSide())       // its tags may come after its recipes
            return byId(level);
        if (from.get() != level.getRecipeManager()) {
            if (level instanceof ServerLevel server)
                OreSurvey.update(server);
            known = byId(level);
            from = new WeakReference<>(level.getRecipeManager());
        }
        return known;
    }

    private static Map<ResourceLocation, Entry> byId(Level level) {
        Map<ResourceLocation, Entry> map = new LinkedHashMap<>();
        list(level.getRecipeManager()).forEach(entry -> map.put(entry.id(), entry));
        return map;
    }

    @Override
    public @Nullable Entry find(Level level, ResourceLocation id) {
        return known(level).get(id);
    }

    @Override
    public @Nullable Match match(Level level, List<GenericStack> outputs, Map<AEKey, Long> pushed, @Nullable MEStorage network,
                                 @Nullable IActionSource by) {
        Map<AEKey, Long> wanted = new HashMap<>();
        for (GenericStack out : outputs) {
            long before = wanted.getOrDefault(out.what(), 0L);
            if (out.amount() > Long.MAX_VALUE - before)
                return null;
            wanted.put(out.what(), before + out.amount());
        }
        for (Entry entry : known(level).values()) {
            long runs = entry.runsFor(wanted);
            // nothing pushed may be left over
            if (runs > 0 && RecipeAmounts.fits(entry.recipe.probes(), runs) && RecipeAmounts.fits(entry.recipe.rocks(), runs) && pushed.equals(entry.usedUp(pushed, runs)))
                return new Match(entry, runs, pushed);
        }
        return null;
    }

    @Override
    public List<? extends AssemblyRecipe> all(Level level) {
        return List.copyOf(known(level).values());
    }

    /** The weakest probe first, not to wear out better ones. */
    @Override
    public List<? extends AssemblyRecipe> covered(Level level, Map<AEKey, Long> have) {
        return known(level).values().stream().filter(entry -> entry.most(have, 1) > 0)
                .sorted(Comparator.comparingInt(entry -> entry.recipe.level())).toList();
    }
}
