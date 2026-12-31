package com.lumina.bridge.modern.client;

import com.lumina.bridge.ModId;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
//? if >=26.1 {
/*import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddPackFindersEvent;
*///?} elif >=1.21 {
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddPackFindersEvent;
//?} else {
/*import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
*///?}

/** The mod's pictures from before they were drawn anew, as a pack of resources inside it that is off until a player turns it on. */
final class ClassicPack {
    private static final String FOLDER = "resourcepacks", NAME = "classic";

    private ClassicPack() {
    }

    static void start(IEventBus bus) {
        bus.addListener(ClassicPack::found);
    }

    private static void found(AddPackFindersEvent event) {
        // not the source of the game's own, which would turn it on by itself
        PackSource source = PackSource.create(name -> name, false);
        Component title = Component.translatable("pack." + ModId.ID + "." + NAME);
        //? if >=26.1 {
        /*event.addPackFinders(Identifier.fromNamespaceAndPath(ModId.ID, FOLDER + "/" + NAME), PackType.CLIENT_RESOURCES, title, source, false, Pack.Position.TOP);
        *///?} elif >=1.21 {
        event.addPackFinders(ResourceLocation.fromNamespaceAndPath(ModId.ID, FOLDER + "/" + NAME), PackType.CLIENT_RESOURCES, title, source, false, Pack.Position.TOP);
        //?} else {
        /*if (event.getPackType() != PackType.CLIENT_RESOURCES)
            return;
        java.nio.file.Path root = net.minecraftforge.fml.ModList.get().getModFileById(ModId.ID).getFile().findResource(FOLDER, NAME);
        Pack pack = Pack.readMetaAndCreate(ModId.ID + "/" + NAME, title, false, id -> new net.minecraft.server.packs.PathPackResources(id, root, true), PackType.CLIENT_RESOURCES, Pack.Position.TOP, source);
        if (pack != null)
            event.addRepositorySource(to -> to.accept(pack));
        *///?}
    }
}
