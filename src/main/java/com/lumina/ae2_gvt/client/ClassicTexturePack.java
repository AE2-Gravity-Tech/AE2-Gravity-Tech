package com.lumina.ae2_gvt.client;

import com.lumina.ae2_gvt.AE2GravityTech;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Offers the textures from before the redraw as a resource pack inside the jar, off until the player turns it on. */
@EventBusSubscriber(modid = AE2GravityTech.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClassicTexturePack {
    private ClassicTexturePack() {
    }

    @SubscribeEvent
    static void addPack(AddPackFindersEvent event) {
        event.addPackFinders(ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "resourcepacks/classic"),
                PackType.CLIENT_RESOURCES, Component.translatable("pack.ae2_gvt.classic"),
                // not BUILT_IN, which would turn it on by itself
                PackSource.create(name -> name, false), false, Pack.Position.TOP);
    }
}
