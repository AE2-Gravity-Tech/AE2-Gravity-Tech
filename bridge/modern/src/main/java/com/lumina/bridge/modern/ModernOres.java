package com.lumina.bridge.modern;

import com.google.gson.JsonElement;
import com.lumina.bridge.content.Ore;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import appeng.api.stacks.AEItemKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
//? if >=26.1 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldDimensions;
//? if >=26.4 {
/*import net.minecraft.world.level.levelgen.feature.AbstractOreFeature;
import net.minecraft.world.level.levelgen.feature.BlockReplacement;
import net.minecraft.world.level.levelgen.feature.Feature;
*///?} else {
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
//?}
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * How much of each ore a normal world makes, and in what rock it is at its most, read off the settings of world generation (no chunk is made or looked at): so
 * other mods' ores, and packs that change them, are judged by what they really are. In the dimension that has most of it: the blocks tried in a chunk, on average
 * over its biomes. Ore blocks that give the same when mined are one ore. The world being played is not asked, so that it is the same in all of them.
 */
final class ModernOres {
    private static final Logger LOG = LogUtils.getLogger();
    //? if >=1.21 {
    private static final String COMMON_TAGS = "c";
    //?} else {
    /*private static final String COMMON_TAGS = "forge";
    *///?}
    private static final String ORES = "ores";
    private static final int DRAWS = 1024, HEIGHTS = 8192;
    /** What a vein of another mod's own kind counts as when it does not say. */
    private static final int VEIN = 8;
    /** In a layer so near to the best an ore is as good: the amounts are drawn, and what is the same all the way up differs a little. */
    private static final double SAME = 0.9;

    /** An ore by what mining it gives: raw iron for iron ore. */
    private final Map<Block, Item> kinds = new HashMap<>();
    /** The blocks of each, the plainest name first. */
    private final Map<Item, List<Item>> members = new HashMap<>();
    private final Map<Item, Place> best = new HashMap<>();
    private final ServerLevel overworld;

    /** Where an ore is at its most. */
    private record Place(Item ore, Item rock, double blocks) {
    }

    private ModernOres(ServerLevel overworld, Set<Item> ores) {
        this.overworld = overworld;
        ores.stream().sorted(Comparator.<Item>comparingInt(ore -> name(ore).length()).thenComparing(ModernOres::name)).forEach(ore -> {
            Block block = Block.byItem(ore);
            boolean none = block.defaultBlockState().isAir();
            Item kind = none ? ore : drop(block, ore);
            if (!none)
                kinds.put(block, kind);
            members.computeIfAbsent(kind, k -> new ArrayList<>()).add(ore);
        });
    }

    static List<Ore> find(ServerLevel overworld, String extra, List<Key> more, Predicate<Key> without) {
        Set<Item> ores = new LinkedHashSet<>();
        BuiltInRegistries.ITEM.getTags().forEach(tag -> {
            //? if >=26.1 {
            /*TagKey<Item> name = tag.key();
            Identifier at = name.location();
            *///?} else {
            TagKey<Item> name = tag.getFirst();
            ResourceLocation at = name.location();
            //?}
            if (at.getNamespace().equals(COMMON_TAGS) && (at.getPath().equals(ORES) || at.getPath().startsWith(ORES + "/")))
                BuiltInRegistries.ITEM.getTagOrEmpty(name).forEach(item -> ores.add(item.value()));
        });
        ores.removeIf(item -> !(item instanceof BlockItem));
        BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id(extra))).forEach(item -> ores.add(item.value()));
        more.forEach(key -> ores.add(key.handle(AEItemKey.class).getItem()));
        ores.removeIf(item -> without.test(key(item)));
        ModernOres survey = new ModernOres(overworld, ores);
        survey.look();
        List<Ore> out = new ArrayList<>();
        survey.members.forEach((kind, blocks) -> {
            Place place = survey.best.get(kind);
            out.add(new Ore(key(kind), blocks.stream().map(ModernOres::key).toList(), key(place == null ? blocks.get(0) : place.ore), place == null ? null : key(place.rock), place == null ? 0 : place.blocks));
        });
        return out;
    }

    private static Key key(Item item) {
        return Keys.of(AEItemKey.of(new ItemStack(item)));
    }

    //? if >=26.1 {
    /*private static Identifier id(String name) {
        return Identifier.parse(name);
    }
    *///?} elif >=1.21 {
    private static ResourceLocation id(String name) {
        return ResourceLocation.parse(name);
    }
    //?} else {
    /*private static ResourceLocation id(String name) {
        return new ResourceLocation(name);
    }
    *///?}

    private static String name(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    /** Whether the best layer is below Y 0, in the deepslate; when many are as good, whether most of them are. */
    private static boolean deep(Map<Integer, Double> layers) {
        double most = layers.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        int below = 0, above = 0;
        for (Map.Entry<Integer, Double> layer : layers.entrySet())
            if (layer.getValue() > 0 && layer.getValue() >= most * SAME) {
                if (layer.getKey() < 0)
                    below++;
                else
                    above++;
            }
        return below > above;
    }

    /** An ore block in a layer 16 high. */
    private record Spot(int layer, Item ore) {
    }

    private void look() {
        WorldPreset normal = overworld.registryAccess()
                //? if >=26.1 {
                /*.lookupOrThrow(Registries.WORLD_PRESET).getValue(WorldPresets.NORMAL);
                *///?} else {
                .registryOrThrow(Registries.WORLD_PRESET).get(WorldPresets.NORMAL);
                //?}
        if (normal == null)
            return;
        WorldDimensions dimensions = normal.createWorldDimensions();
        for (ResourceKey<LevelStem> dimension : List.of(LevelStem.OVERWORLD, LevelStem.NETHER, LevelStem.END)) {
            //? if >=26.1 {
            /*ServerLevel level = overworld.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimension.identifier()));
            *///?} else {
            ServerLevel level = overworld.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimension.location()));
            //?}
            // the level is only asked how high it is
            dimensions.get(dimension).ifPresent(stem -> look(level == null ? overworld : level, stem.generator(), dimension));
        }
    }

    private void look(ServerLevel level, ChunkGenerator generator, ResourceKey<LevelStem> dimension) {
        Item rock = rock(generator, dimension);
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
            Item in = rock == Items.STONE && deep(layers) ? Items.DEEPSLATE : rock;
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
    private static Item rock(ChunkGenerator generator, ResourceKey<LevelStem> dimension) {
        //? if >=26.4 {
        /*return dimension == LevelStem.NETHER ? Items.NETHERRACK : dimension == LevelStem.END ? Items.END_STONE : Items.STONE;       // the settings have no such block any more
        *///?} else {
        Item rock = generator instanceof NoiseBasedChunkGenerator noise ? noise.generatorSettings().value().defaultBlock().getBlock().asItem() : Items.AIR;
        return rock == Items.AIR ? Items.STONE : rock;
        //?}
    }

    /** Blocks per chunk of a feature's ores, by where they are. */
    private Map<Item, Map<Spot, Double>> amounts(PlacedFeature feature, ServerLevel level, ChunkGenerator generator, Item rock) {
        Map<Item, Vein> veins = new HashMap<>();
        //? if >=26.1 {
        /*feature.getFeatures().forEach(f -> veins(f.value(), veins));
        *///?} else {
        feature.getFeatures().forEach(f -> veins(f, veins));
        //?}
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
                    int y = places(modifier, context, random).stream().findFirst().orElse(BlockPos.ZERO).getY();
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
                else if (is(target.rock(), state, random))
                    return target.ore();
            }
            return unsaid.isEmpty() ? null : plain(unsaid, rock);
        }
    }

    private static boolean is(RuleTest rock, BlockState state, RandomSource random) {
        //? if >=26.4 {
        /*return rock.test(state, BlockPos.ZERO, random);
        *///?} else {
        return rock.test(state, random);
        //?}
    }

    /** Going by the names, when nothing else says which block is for which rock. */
    private static Item plain(List<Item> ores, Item rock) {
        boolean deep = rock == Items.DEEPSLATE;
        return ores.stream().filter(ore -> name(ore).contains("deepslate") == deep).findFirst().orElse(ores.get(0));
    }

    private static List<BlockPos> places(PlacementModifier modifier, @Nullable PlacementContext context, RandomSource random) {
        //? if >=26.4 {
        /*List<BlockPos> out = new ArrayList<>();
        modifier.modify(context, random, BlockPos.ZERO, at -> out.add(at.immutable()));
        return out;
        *///?} else {
        return modifier.getPositions(context, random, BlockPos.ZERO).toList();
        //?}
    }

    private static double mean(PlacementModifier modifier, PlacementContext context, RandomSource random) {
        long all = 0;
        for (int i = 0; i < DRAWS; i++)
            all += places(modifier, context, random).size();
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
    //? if >=26.4 {
    /*private void veins(Feature feature, Map<Item, Vein> veins) {
        if (feature instanceof AbstractOreFeature ore) {
            for (BlockReplacement target : ore.targetStates())
                add(veins, target.state().getBlock(), target.target(), ore.size());
            return;
        }
        if (BuiltInRegistries.FEATURE_TYPE.getKey(feature.codec()).getNamespace().equals("minecraft"))
            return;
        read(() -> Feature.DIRECT_CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, overworld.registryAccess()), feature).result().orElse(null), veins);
    }
    *///?} else {
    private void veins(ConfiguredFeature<?, ?> feature, Map<Item, Vein> veins) {
        if (feature.config() instanceof OreConfiguration ore) {
            for (OreConfiguration.TargetBlockState target : ore.targetStates)
                add(veins, target.state.getBlock(), target.target, ore.size);
            return;
        }
        if (BuiltInRegistries.FEATURE.getKey(feature.feature()).getNamespace().equals("minecraft"))
            return;
        read(() -> ConfiguredFeature.DIRECT_CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, overworld.registryAccess()), feature).result().orElse(null), veins);
    }
    //?}

    /** Another mod's own kind of vein: what it is made of stands in what it would be saved as. */
    private void read(java.util.function.Supplier<@Nullable JsonElement> saved, Map<Item, Vein> veins) {
        try {
            JsonElement json = saved.get();
            List<Block> blocks = new ArrayList<>();
            int[] size = {0};
            read(json, blocks, size);
            for (Block block : blocks)
                add(veins, block, null, size[0] > 0 ? size[0] : VEIN);
        } catch (RuntimeException e) {
            LOG.debug("cannot read a kind of vein", e);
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
                //? if >=26.1 {
                /*Identifier id = Identifier.tryParse(value.getAsString());
                *///?} else {
                ResourceLocation id = ResourceLocation.tryParse(value.getAsString());
                //?}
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
                    .filter(drop -> !drop.isEmpty()).map(ItemStack::getItem).min(Comparator.comparing(ModernOres::name)).orElse(itself);
        } catch (RuntimeException e) {
            LOG.debug("cannot tell what {} drops", block, e);
            return itself;
        }
    }
}
