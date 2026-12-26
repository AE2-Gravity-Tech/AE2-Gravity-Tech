package com.lumina.ae2_gvt.elevator;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonElement;
import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.config.ServerConfig;
import com.lumina.ae2_gvt.recipes.MiningRockRecipe;
import com.lumina.ae2_gvt.recipes.Recipes;
import com.mojang.serialization.JsonOps;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;

/**
 * How much of each ore a normal world makes, and in what rock it is at its most, read off its world generation settings (no chunk is
 * made or looked at): so other mods' ores, and packs that change them, are judged by what they really are. In the dimension that has
 * most of it: the blocks tried per chunk, on average over its biomes. Ore blocks that give the same when mined are one ore (iron ore and
 * deepslate iron ore): the one that grows where there is the most of it stands for all. The world being
 * played is not asked, so that it is the same in all of them, superflat ones too. The rocks written in {@link MiningRockRecipe}s go before all this.
 */
final class OreSurvey {
    private static final int DRAWS = 1024, HEIGHTS = 8192;
    /** What a vein of another mod's own kind counts as when it does not say. */
    private static final int VEIN = 8;

    /** The recipes come anew with everything else a reload changes, drops included. */
    private static WeakReference<RecipeManager> done = new WeakReference<>(null);

    /** An ore by what mining it gives: raw iron for iron ore. */
    private final Map<Block, Item> kinds = new HashMap<>();
    /** The blocks of each, the plainest name first. */
    private final Map<Item, List<Item>> members = new HashMap<>();
    private final Map<Item, Place> best = new HashMap<>();
    private final ServerLevel overworld;

    /** Where an ore is at its most. */
    private record Place(Item ore, Item rock, double blocks) {
    }

    private OreSurvey(ServerLevel overworld) {
        this.overworld = overworld;
        Minerals.ores().stream().sorted(Comparator.<Item>comparingInt(ore -> name(ore).length()).thenComparing(OreSurvey::name)).forEach(ore -> {
            Block block = Block.byItem(ore);
            Item kind = block == Blocks.AIR ? ore : drop(block, ore);
            if (block != Blocks.AIR)
                kinds.put(block, kind);
            members.computeIfAbsent(kind, k -> new ArrayList<>()).add(ore);
        });
    }

    private static String name(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    static void update(ServerLevel any) {
        RecipeManager now = any.getServer().getRecipeManager();
        if (done.get() == now)
            return;
        long start = System.nanoTime();
        OreSurvey survey = new OreSurvey(any.getServer().overworld());
        survey.look();
        Minerals.finds(survey.numbered());
        done = new WeakReference<>(now);
        AE2GravityTech.LOGGER.info("space elevator: found where {} of {} ores grow in {} ms", survey.best.size(), survey.members.size(),
                (System.nanoTime() - start) / 1_000_000);
    }

    /** All of them with their circuits; new ones get theirs in the order of how common they are, so iron is among the first in a new world. */
    private Map<Item, Minerals.Find> numbered() {
        double common = ServerConfig.of(ServerConfig.ELEVATOR_COMMON), precious = ServerConfig.of(ServerConfig.ELEVATOR_PRECIOUS);
        Map<Item, Written> written = written();
        written.forEach((kind, w) -> members.putIfAbsent(kind, List.of(w.ore())));
        OreNumbers numbers = OreNumbers.of(overworld);
        Map<Item, Minerals.Find> all = new HashMap<>();
        members.keySet().stream().sorted(Comparator.<Item>comparingDouble(kind -> best.containsKey(kind) ? -best.get(kind).blocks() : 0)
                .thenComparing(OreSurvey::name)).forEach(kind -> {
            Place place = best.get(kind);
            // what a normal world does not make, or makes in a way that cannot be read
            if (place == null)
                place = new Place(members.get(kind).get(0), Items.STONE, 0);
            double blocks = place.blocks();
            int level = Minerals.level(members.get(kind), blocks >= common ? Minerals.COMMON : blocks >= precious || blocks == 0 ? Minerals.PRECIOUS : Minerals.RARE);
            Written w = written.get(kind);
            if (w != null) {
                place = new Place(w.ore(), w.rock(), blocks);
                if (w.level() > 0)
                    level = w.level();
            }
            all.put(place.ore(), new Minerals.Find(level, place.rock(), blocks, numbers.number(kind)));
        });
        return all;
    }

    /** What a {@link MiningRockRecipe} says of an ore; level 0 if it leaves that open. */
    private record Written(Item ore, Item rock, int level) {
    }

    /** By what mining the ore gives. */
    private Map<Item, Written> written() {
        Map<Item, Written> written = new HashMap<>();
        // this mod's first, for the others to go over them
        overworld.getServer().getRecipeManager().getAllRecipesFor(Recipes.MINING_ROCK.get()).stream()
                .sorted(Comparator.comparing((RecipeHolder<MiningRockRecipe> r) -> !r.id().getNamespace().equals(AE2GravityTech.MODID))
                        .thenComparing(r -> r.id().toString()))
                .forEach(r -> {
                    MiningRockRecipe recipe = r.value();
                    Item rock = BuiltInRegistries.ITEM.getOptional(recipe.rock()).orElse(Items.AIR);
                    for (ResourceLocation id : recipe.ores()) {
                        Item ore = BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
                        if (rock == Items.AIR || ore == Items.AIR || Minerals.excluded(ore))
                            continue;
                        Block block = Block.byItem(ore);
                        written.put(block == Blocks.AIR ? ore : kinds.computeIfAbsent(block, b -> drop(b, ore)), new Written(ore, rock, recipe.level()));
                    }
                });
        return written;
    }

    /** An ore block in a layer 16 high. */
    private record Spot(int layer, Item ore) {
    }

    private void look() {
        WorldPreset normal = overworld.registryAccess().registryOrThrow(Registries.WORLD_PRESET).get(WorldPresets.NORMAL);
        if (normal == null)
            return;
        WorldDimensions dimensions = normal.createWorldDimensions();
        for (ResourceKey<LevelStem> dimension : List.of(LevelStem.OVERWORLD, LevelStem.NETHER, LevelStem.END)) {
            ServerLevel level = overworld.getServer().getLevel(Registries.levelStemToLevel(dimension));
            // the level is only asked how high it is
            dimensions.get(dimension).ifPresent(stem -> look(level == null ? overworld : level, stem.generator()));
        }
    }

    private void look(ServerLevel level, ChunkGenerator generator) {
        Item rock = rock(generator);
        Set<Holder<Biome>> biomes = generator.getBiomeSource().possibleBiomes();
        Map<PlacedFeature, Map<Item, Map<Spot, Double>>> known = new IdentityHashMap<>();
        Map<Item, Map<Spot, Double>> sums = new HashMap<>();
        for (Holder<Biome> biome : biomes)
            for (HolderSet<PlacedFeature> step : generator.getBiomeGenerationSettings(biome).features())
                for (Holder<PlacedFeature> feature : step)
                    known.computeIfAbsent(feature.value(), f -> amounts(f, level, generator, rock)).forEach((kind, spots) -> {
                        Map<Spot, Double> sum = sums.computeIfAbsent(kind, k -> new HashMap<>());
                        spots.forEach((spot, blocks) -> sum.merge(spot, blocks, Double::sum));
                    });
        sums.forEach((kind, spots) -> {
            double blocks = spots.values().stream().mapToDouble(Double::doubleValue).sum() / biomes.size();
            Place old = best.get(kind);
            if (old != null && blocks <= old.blocks())
                return;
            Map<Integer, Double> layers = new HashMap<>();
            spots.forEach((spot, some) -> layers.merge(spot.layer(), some, Double::sum));
            Item in = rock == Items.STONE && OreLayers.deep(layers) ? Items.DEEPSLATE : rock;
            Map<Item, Double> there = new HashMap<>();
            spots.forEach((spot, some) -> {
                if (rockAt(rock, spot.layer()) == in)
                    there.merge(spot.ore(), some, Double::sum);
            });
            Item ore = there.entrySet().stream().max(Map.Entry.<Item, Double>comparingByValue().thenComparing(e -> name(e.getKey()))).orElseThrow().getKey();
            best.put(kind, new Place(ore, in, blocks));
        });
    }

    /** The overworld's stone is deepslate below Y 0. */
    private static Item rockAt(Item rock, int layer) {
        return rock == Items.STONE && layer < 0 ? Items.DEEPSLATE : rock;
    }

    /** What the dimension is made of. */
    private static Item rock(ChunkGenerator generator) {
        Item rock = generator instanceof NoiseBasedChunkGenerator noise ? noise.generatorSettings().value().defaultBlock().getBlock().asItem() : Items.AIR;
        return rock == Items.AIR ? Items.STONE : rock;
    }

    /** Blocks per chunk of a feature's ores, by where they are. */
    private Map<Item, Map<Spot, Double>> amounts(PlacedFeature feature, ServerLevel level, ChunkGenerator generator, Item rock) {
        Map<Item, Vein> veins = new HashMap<>();
        feature.getFeatures().forEach(f -> veins(f, veins));
        if (veins.isEmpty())
            return Map.of();
        // the same each time, whatever the world
        RandomSource random = RandomSource.create(0);
        PlacementContext context = new PlacementContext(level, generator, Optional.of(feature));
        double tries = 1;
        // the share of it in each layer; above Y 0 if it does not say
        Map<Integer, Double> layers = new HashMap<>(Map.of(0, 1.0));
        for (PlacementModifier modifier : feature.placement()) {
            if (modifier instanceof HeightRangePlacement) {
                layers.clear();
                for (int i = 0; i < HEIGHTS; i++) {
                    int y = modifier.getPositions(context, random, BlockPos.ZERO).findFirst().orElse(BlockPos.ZERO).getY();
                    if (!level.isOutsideBuildHeight(y))
                        layers.merge(Math.floorDiv(y, 16), 1.0 / HEIGHTS, Double::sum);
                }
            } else if (modifier instanceof CountPlacement || modifier instanceof RarityFilter) {
                tries *= mean(modifier, context, random);
            } else if (!modifier.getClass().getName().startsWith("net.minecraft.")) {
                // another mod's, such as an ore's own on/off switch; no context, as it might make chunks to look at
                try {
                    tries *= mean(modifier, null, random);
                } catch (RuntimeException e) {
                    // it goes by the place
                }
            }
        }
        Map<Item, Map<Spot, Double>> amounts = new HashMap<>();
        for (Map.Entry<Item, Vein> entry : veins.entrySet()) {
            Vein vein = entry.getValue();
            double blocks = tries * vein.size;
            Map<Spot, Double> spots = new HashMap<>();
            layers.forEach((layer, share) -> {
                Item ore = vein.in(rockAt(rock, layer), random);
                if (ore != null && blocks * share > 0)
                    spots.merge(new Spot(layer, ore), blocks * share, Double::sum);
            });
            // in something else than what the dimension is made of, such as blackstone
            if (spots.isEmpty())
                layers.forEach((layer, share) -> {
                    if (blocks * share > 0)
                        spots.merge(new Spot(layer, plain(vein.targets.stream().map(Target::ore).toList(), rockAt(rock, layer))), blocks * share, Double::sum);
                });
            if (!spots.isEmpty())
                amounts.put(entry.getKey(), spots);
        }
        return amounts;
    }

    /** An ore block, and what it takes the place of; null if that is not known. */
    private record Target(Item ore, @Nullable RuleTest rock) {
    }

    /** One ore of a feature. */
    private static final class Vein {
        final List<Target> targets = new ArrayList<>();
        int size;

        /** The block it is in that rock; null if it does not grow there. */
        @Nullable
        Item in(Item rock, RandomSource random) {
            BlockState state = Block.byItem(rock).defaultBlockState();
            List<Item> unsaid = new ArrayList<>();
            for (Target target : targets) {
                if (target.rock() == null)
                    unsaid.add(target.ore());
                else if (target.rock().test(state, random))
                    return target.ore();
            }
            return unsaid.isEmpty() ? null : plain(unsaid, rock);
        }
    }

    /** Going by the names, when nothing else says which block is for which rock. */
    private static Item plain(List<Item> ores, Item rock) {
        boolean deep = rock == Items.DEEPSLATE;
        return ores.stream().filter(ore -> name(ore).contains("deepslate") == deep).findFirst().orElse(ores.get(0));
    }

    private static double mean(PlacementModifier modifier, PlacementContext context, RandomSource random) {
        long all = 0;
        for (int i = 0; i < DRAWS; i++)
            all += modifier.getPositions(context, random, BlockPos.ZERO).count();
        return (double) all / DRAWS;
    }

    private void add(Map<Item, Vein> veins, Block block, @Nullable RuleTest rock, int size) {
        Item kind = kinds.get(block);
        if (kind == null)
            return;
        Vein vein = veins.computeIfAbsent(kind, k -> new Vein());
        vein.targets.add(new Target(block.asItem(), rock));
        vein.size = Math.max(vein.size, size);
    }

    /** The ores of a feature, and how big its veins are. */
    private void veins(ConfiguredFeature<?, ?> feature, Map<Item, Vein> veins) {
        if (feature.config() instanceof OreConfiguration ore) {
            for (OreConfiguration.TargetBlockState target : ore.targetStates)
                add(veins, target.state.getBlock(), target.target, ore.size);
            return;
        }
        if (BuiltInRegistries.FEATURE.getKey(feature.feature()).getNamespace().equals("minecraft"))
            return;
        // another mod's own kind of vein: what it is made of stands in what it would be saved as
        try {
            JsonElement json = ConfiguredFeature.DIRECT_CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, overworld.registryAccess()), feature)
                    .result().orElse(null);
            List<Block> blocks = new ArrayList<>();
            int[] size = {0};
            read(json, blocks, size);
            for (Block block : blocks)
                add(veins, block, null, size[0] > 0 ? size[0] : VEIN);
        } catch (RuntimeException e) {
            AE2GravityTech.LOGGER.debug("space elevator: cannot read a {}", BuiltInRegistries.FEATURE.getKey(feature.feature()), e);
        }
    }

    private static void read(JsonElement json, List<Block> blocks, int[] size) {
        if (json == null)
            return;
        if (json.isJsonArray())
            json.getAsJsonArray().forEach(e -> read(e, blocks, size));
        if (!json.isJsonObject())
            return;
        json.getAsJsonObject().entrySet().forEach(e -> {
            JsonElement value = e.getValue();
            if (e.getKey().equals("Name") && value.isJsonPrimitive()) {
                ResourceLocation id = ResourceLocation.tryParse(value.getAsString());
                if (id != null)
                    BuiltInRegistries.BLOCK.getOptional(id).ifPresent(blocks::add);
            } else if (e.getKey().equals("size") && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                size[0] = Math.max(size[0], value.getAsInt());
            } else {
                read(value, blocks, size);
            }
        });
    }

    /** What mining it gives; the block itself if that cannot be told. */
    private Item drop(Block block, Item itself) {
        try {
            return Block.getDrops(block.defaultBlockState(), overworld, BlockPos.ZERO, null, null, new ItemStack(Items.NETHERITE_PICKAXE)).stream()
                    .filter(drop -> !drop.isEmpty()).map(ItemStack::getItem).min(Comparator.comparing(OreSurvey::name)).orElse(itself);
        } catch (RuntimeException e) {
            AE2GravityTech.LOGGER.debug("space elevator: cannot tell what {} drops", block, e);
            return itself;
        }
    }
}
