package com.lumina.bridge.modern.compat;

//? if >=1.21 && <26.1 {
import com.lumina.bridge.ModId;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Our crystals the way of AE2 Crystal Science: a seed that its growth chamber grows into a pure crystal. The seeds are that mod's own kind of item, made by name. */
public final class CrystalScience {
    private static final String MOD = "ae2cs", SEED = "io.github.lounode.ae2cs.common.item.CrystalSeedItem";
    private static final List<Item> SEEDS = new ArrayList<>(), ALL = new ArrayList<>();

    private CrystalScience() {
    }

    public static void register(IEventBus bus, List<String> crystals) {
        if (!ModList.get().isLoaded(MOD) || crystals.isEmpty())
            return;
        bus.addListener((RegisterEvent event) -> event.register(Registries.ITEM, to -> {
            for (String crystal : crystals) {
                Item pure = new Item(new Item.Properties());
                Item seed = seed(() -> pure);
                to.register(ResourceLocation.fromNamespaceAndPath(ModId.ID, "pure_" + crystal + "_crystal"), pure);
                to.register(ResourceLocation.fromNamespaceAndPath(ModId.ID, crystal + "_growth_seed"), seed);
                SEEDS.add(seed);
                ALL.add(seed);
                ALL.add(pure);
            }
        }));
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().location().getNamespace().equals(MOD))
                ALL.forEach(event::accept);
        });
    }

    private static Item seed(Supplier<Item> grown) {
        try {
            return (Item) Class.forName(SEED).getConstructor(Item.Properties.class, Supplier.class).newInstance(new Item.Properties(), grown);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("AE2 Crystal Science's seeds have changed", e);
        }
    }

    /** Their pictures follow how far they have grown. On the player's computer, once the items are there. */
    public static void pictures() {
        for (Item seed : SEEDS)
            try {
                Method grown = seed.getClass().getMethod("getGrowProcess", ItemStack.class);
                net.minecraft.client.renderer.item.ItemProperties.register(seed, ResourceLocation.fromNamespaceAndPath(MOD, "age"), (stack, level, entity, number) -> {
                    try {
                        return (float) grown.invoke(stack.getItem(), stack);
                    } catch (ReflectiveOperationException e) {
                        return 0;
                    }
                });
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException("AE2 Crystal Science's seeds have changed", e);
            }
    }
}
//?}
