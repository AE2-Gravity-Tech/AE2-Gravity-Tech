package com.lumina.bridge.legacy;

import com.lumina.bridge.content.Ore;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * The ores by the names of the ore dictionary: blocks of several mods under one name are one ore. These games make their worlds by code that cannot be read, so how
 * much of it there is is known only of the game's own.
 */
final class LegacyOres {
    private static final String ORE = "ore", NETHER = "oreNether", END = "oreEnd";
    /** Blocks that a chunk gets, as many as are tried: veins times their size. */
    private static final Map<String, Double> AMOUNTS = new LinkedHashMap<>();

    static {
        AMOUNTS.put("oreCoal", 20.0 * 17);
        AMOUNTS.put("oreIron", 20.0 * 9);
        AMOUNTS.put("oreGold", 2.0 * 9);
        AMOUNTS.put("oreRedstone", 8.0 * 8);
        AMOUNTS.put("oreDiamond", 1.0 * 8);
        AMOUNTS.put("oreLapis", 1.0 * 7);
        AMOUNTS.put("oreEmerald", 1.0);
        AMOUNTS.put("oreQuartz", 16.0 * 14);
    }

    private LegacyOres() {
    }

    static List<Ore> find(String extra, List<Key> more, Predicate<Key> without) {
        Map<Key, Set<Key>> blocks = new LinkedHashMap<>();
        Map<Key, String> names = new LinkedHashMap<>();
        for (String name : new TreeSet<>(java.util.Arrays.asList(OreDictionary.getOreNames()))) {
            if (!name.startsWith(ORE) || name.length() == ORE.length() || !Character.isUpperCase(name.charAt(ORE.length())))
                continue;
            Key kind = null;
            for (ItemStack stack : stacks(name)) {
                Key ore = stack.getItem() instanceof ItemBlock ? Keys.of(plain(stack)) : null;
                if (ore == null || without.test(ore))
                    continue;
                if (kind == null) {
                    kind = kind(stack, ore);
                    names.putIfAbsent(kind, name);
                }
                blocks.computeIfAbsent(kind, k -> new LinkedHashSet<>()).add(ore);
            }
        }
        List<Key> others = new ArrayList<>(more);
        for (ItemStack stack : stacks(extra))
            others.add(Keys.of(plain(stack)));
        for (Key ore : others)
            if (!without.test(ore) && blocks.values().stream().noneMatch(all -> all.contains(ore)))
                blocks.computeIfAbsent(ore, k -> new LinkedHashSet<>()).add(ore);
        List<Ore> out = new ArrayList<>();
        blocks.forEach((kind, all) -> {
            List<Key> list = new ArrayList<>(all);
            String name = names.getOrDefault(kind, "");
            out.add(new Ore(kind, list, list.get(0), rock(name), AMOUNTS.getOrDefault(name, 0.0)));
        });
        return out;
    }

    private static @Nullable Key rock(String ore) {
        return ore.startsWith(NETHER) || ore.equals("oreQuartz") ? LegacyItems.INSTANCE.named("minecraft:netherrack") : ore.startsWith(END) ? LegacyItems.INSTANCE.named("minecraft:end_stone") : null;
    }

    @SuppressWarnings("unchecked")
    private static List<ItemStack> stacks(String name) {
        return (List<ItemStack>) (List<?>) OreDictionary.getOres(name);
    }

    /** One of it; one that stands for all numbers is the first. */
    private static ItemStack plain(ItemStack stack) {
        ItemStack one = stack.copy();
        if (one.getItemDamage() == OreDictionary.WILDCARD_VALUE)
            one.setItemDamage(0);
        return one;
    }

    /** What mining it gives, when that is a thing of its own; else the block. */
    private static Key kind(ItemStack stack, Key ore) {
        Block block = Block.getBlockFromItem(stack.getItem());
        int number = plain(stack).getItemDamage();
        try {
            //? if >=1.8 {
            net.minecraft.block.state.IBlockState state = block.getStateFromMeta(number);
            Item drop = block.getItemDropped(state, new Random(0), 0);
            int damage = block.damageDropped(state);
            //?} else {
            /*Item drop = block.getItemDropped(number, new Random(0), 0);
            int damage = block.damageDropped(number);
            *///?}
            return drop == null || drop instanceof ItemBlock ? ore : Keys.of(new ItemStack(drop, 1, damage));
        } catch (RuntimeException e) {
            return ore;     // it wants to know where it stands
        }
    }
}
