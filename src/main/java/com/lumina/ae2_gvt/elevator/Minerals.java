package com.lumina.ae2_gvt.elevator;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.payload.OreFindsPayload;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * What the space elevator can mine: ore blocks (iron ore and the like), any mod's, going by the common tags, so no
 * list of ours has to know them, and what {@link com.lumina.ae2_gvt.recipes.MiningRockRecipe}s name, such as certus quartz. Of an ore's blocks for several rocks only one ({@link OreSurvey}). A pack can add things with {@link #EXTRA}.
 */
public final class Minerals {
    /** Levels of the probe a mineral takes: how rare it is in the world ({@link OreSurvey}), unless a pack puts it into one of the tags. */
    public static final int COMMON = 1, PRECIOUS = 2, RARE = 3;
    private static final TagKey<Item> PRECIOUS_TAG = tag("mining/precious"), RARE_TAG = tag("mining/rare");
    private static final TagKey<Item> EXTRA = tag("mining/extra"), EXCLUDED = tag("mining/excluded");

    private static final String COMMON_TAGS = "c", ORES = "ores";

    /** The level of the probe it takes, the rock it grows in where there is the most of it, the blocks of it per chunk, and its circuit ({@link OreNumbers}). */
    public record Find(int level, Item rock, double blocks, int number) {
    }

    /** For what is no mineral any more. */
    private static final Find UNKNOWN = new Find(PRECIOUS, Items.STONE, 0, 0);
    /** The server's; a client has it from there. */
    private static volatile Map<Item, Find> finds = Map.of();

    private Minerals() {
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, path));
    }

    /** Every ore block there is, and what packs add. The tags are to be there. */
    static Set<Item> ores() {
        Set<Item> found = new LinkedHashSet<>();
        BuiltInRegistries.ITEM.getTagNames().map(TagKey::location)
                .filter(tag -> tag.getNamespace().equals(COMMON_TAGS) && (tag.getPath().equals(ORES) || tag.getPath().startsWith(ORES + "/"))).toList()
                .forEach(tag -> add(found, TagKey.create(Registries.ITEM, tag)));
        found.removeIf(item -> !(item instanceof BlockItem));
        add(found, EXTRA);
        found.removeIf(Minerals::excluded);
        return found;
    }

    static boolean excluded(Item item) {
        return item.builtInRegistryHolder().is(EXCLUDED);
    }

    private static void add(Set<Item> found, TagKey<Item> tag) {
        for (Holder<Item> item : BuiltInRegistries.ITEM.getTagOrEmpty(tag))
            found.add(item.value());
    }

    /** What a pack says for any of an ore's blocks, or else {@code found}. */
    static int level(List<Item> blocks, int found) {
        return blocks.stream().anyMatch(item -> item.builtInRegistryHolder().is(RARE_TAG)) ? RARE
                : blocks.stream().anyMatch(item -> item.builtInRegistryHolder().is(PRECIOUS_TAG)) ? PRECIOUS : found;
    }

    /** What can be mined, by id, in its order; known once the server has looked ({@link OreSurvey#update}). */
    static Map<ResourceLocation, Item> all() {
        Map<ResourceLocation, Item> all = new TreeMap<>();
        finds.keySet().forEach(item -> all.put(BuiltInRegistries.ITEM.getKey(item), item));
        return all;
    }

    public static void finds(Map<Item, Find> now) {
        finds = Map.copyOf(now);
    }

    static OreFindsPayload packet() {
        return new OreFindsPayload(finds);
    }

    static Find find(Item mineral) {
        return finds.getOrDefault(mineral, UNKNOWN);
    }
}
