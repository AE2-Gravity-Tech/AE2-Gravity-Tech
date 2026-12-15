package com.lumina.ae2_gvt.client;

import com.lumina.ae2_gvt.AE2GravityTech;

import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Path;

/** Offers the textures from before the redraw as a resource pack inside the jar, off until the player turns it on. */
@Mod.EventBusSubscriber(modid = AE2GravityTech.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClassicTexturePack {
    private ClassicTexturePack() {
    }

    @SubscribeEvent
    static void addPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES)
            return;
        Path root = ModList.get().getModFileById(AE2GravityTech.MODID).getFile().findResource("resourcepacks", "classic");
        Pack pack = Pack.readMetaAndCreate(AE2GravityTech.MODID + "/classic", Component.translatable("pack.ae2_gvt.classic"),
                false, id -> new PathPackResources(id, root, true), PackType.CLIENT_RESOURCES, Pack.Position.TOP,
                // not BUILT_IN, which would turn it on by itself
                PackSource.create(name -> name, false));
        if (pack != null)
            event.addRepositorySource(consumer -> consumer.accept(pack));
    }
}
