package com.maixr.ae2_gvt.trade;

import com.lumina.ae2_gvt.AE2GravityTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Independent registry declarations for {@code ae2_gvt:l_gate_trade}; call {@link #register(IEventBus)} from the mod constructor. */
public final class LGateTradeRecipes {
    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, AE2GravityTech.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, AE2GravityTech.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<LGateTradeRecipe>> TYPE = TYPES.register("l_gate_trade",
            () -> RecipeType.simple(ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "l_gate_trade")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<LGateTradeRecipe>> SERIALIZER =
            SERIALIZERS.register("l_gate_trade", LGateTradeRecipe.Serializer::new);

    private LGateTradeRecipes() {
    }

    public static void register(IEventBus modEventBus) {
        TYPES.register(modEventBus);
        SERIALIZERS.register(modEventBus);
    }

}
