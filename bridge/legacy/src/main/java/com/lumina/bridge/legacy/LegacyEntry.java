package com.lumina.bridge.legacy;

import org.apache.logging.log4j.LogManager;
import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.ModContent;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Platform;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Items;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.port.World;

//? if >=1.8 {
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
//?} else {
/*import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
*///?}

/** Where 1.7.10 and 1.12.2 start the mod. */
@Mod(modid = ModId.ID, name = ModId.NAME, dependencies = "required-after:appliedenergistics2")
public final class LegacyEntry implements Platform {
    @Mod.Instance(ModId.ID)
    static LegacyEntry self;
    private final Blocks blocks = new Blocks();

    @Mod.EventHandler
    public void blocks(FMLPreInitializationEvent event) {
        ModContent.registerAll(blocks);
        blocks.done();
        LegacyScreens.start(this);
        if (event.getSide().isClient())
            BlockPictures.start(blocks);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(this);
        appeng.api.AEApi.instance().registries().gridCache().registerGridCache(Ae2Engine.class, Ae2Grid.class);
        blocks.carried.forEach(appeng.api.AEApi.instance().registries().wireless()::registerWirelessHandler);
        // in the place of AE2's own, which it is and goes on being where there is no hub
        appeng.api.AEApi.instance().registries().gridCache().registerGridCache(appeng.api.networking.crafting.ICraftingGrid.class, HubCrafting.class);
        CellItem.start();
        TerminalOrders.start();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Wearers());
        if (event.getSide().isClient())
            LegacyKeys.start();
        ModContent.startAll(this);
        Recipes.tags();
        //? if <1.8
        //Recipes.crafting((name, recipe) -> cpw.mods.fml.common.registry.GameRegistry.addRecipe(recipe));
        Recipes.inscriber();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Cards());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Dismantle());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new InAir());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new LegacyLife.Events());
        LegacyStructures.INSTANCE.start();
    }

    //? if <1.8 {
    /*@Mod.EventHandler
    public void done(cpw.mods.fml.common.event.FMLLoadCompleteEvent event) {
        if (event.getSide().isClient())
            BlockPictures.flat(blocks);
    }
    *///?}

    @Mod.EventHandler
    public void commands(FMLServerStartingEvent event) {
        LegacyCommand.of(blocks.commands, blocks.typed).forEach(event::registerServerCommand);
    }

    @SubscribeEvent
    public void unloaded(net.minecraftforge.event.world.WorldEvent.Unload event) {
        //? if >=1.8 {
        Worlds.forget(event.getWorld());
        //?} else {
        /*Worlds.forget(event.world);
        *///?}
    }

    //? if >=1.8 {
    /** AE2's screens for an order lead back to its own pattern terminal, on ours too: it is ours that was left. */
    @SubscribeEvent
    public void opened(net.minecraftforge.event.entity.player.PlayerContainerEvent.Open event) {
        if (event.getContainer() instanceof appeng.container.implementations.ContainerPatternTerm open && !(open instanceof TerminalContainer)
                && open.getPart() instanceof TerminalPart part && event.getEntityPlayer() instanceof net.minecraft.entity.player.EntityPlayerMP player)
            part.show(player);
    }
    //?}

    private java.util.Map<String, java.util.List<com.lumina.bridge.data.Data>> recipes;

    @Override
    public java.util.List<com.google.gson.JsonObject> files(String kind) {
        return kind.equals("factory_borrow") ? Recipes.borrowed() : java.util.Collections.emptyList();
    }

    @Override
    public com.lumina.bridge.recipe.Workshop workshop() {
        return new LegacyWorkshop();
    }

    @Override
    public java.util.List<com.google.gson.JsonObject> others(String type) {
        return type.equals("ae2:inscriber") ? Recipes.inscribed() : java.util.Collections.emptyList();
    }

    @Override
    public java.util.List<com.lumina.bridge.data.Data> recipes(String kind) {
        if (recipes == null)
            recipes = Recipes.own();
        return recipes.getOrDefault(kind, java.util.Collections.emptyList());
    }

    @Override
    public String minecraft() {
        return Loader.MC_VERSION;
    }

    @Override
    public String ae2() {
        return Loader.instance().getIndexedModList().get("appliedenergistics2").getVersion();
    }

    @Override
    public void log(String message) {
        LogManager.getLogger(ModId.ID).info(message);
    }

    @Override
    public void warn(String message, @Nullable Throwable error) {
        LogManager.getLogger(ModId.ID).warn(message, error);
    }

    @Override
    public java.nio.file.Path worldFolder() {
        return net.minecraftforge.common.DimensionManager.getCurrentSaveRootDirectory().toPath();
    }

    @Override
    public void write(java.nio.file.Path file, com.lumina.bridge.data.Data data) throws java.io.IOException {
        java.nio.file.Path part = file.resolveSibling(file.getFileName() + ".part");
        try (java.io.OutputStream out = java.nio.file.Files.newOutputStream(part)) {
            net.minecraft.nbt.CompressedStreamTools.writeCompressed(com.lumina.bridge.data.Nbt.toNbt(data), out);
        }
        java.nio.file.Files.move(part, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    @Override
    public com.lumina.bridge.data.Data read(java.nio.file.Path file) throws java.io.IOException {
        try (java.io.InputStream in = java.nio.file.Files.newInputStream(file)) {
            return com.lumina.bridge.data.Nbt.fromNbt(net.minecraft.nbt.CompressedStreamTools.readCompressed(in));
        }
    }

    @Override
    public java.nio.file.Path configFolder() {
        return Loader.instance().getConfigDir().toPath();
    }

    @Override
    public HostNode host(World world, Pos pos, NetworkHost host) {
        return Worlds.host(world, pos, host);
    }

    @Override
    public Items items() {
        return LegacyItems.INSTANCE;
    }

    @Override
    public java.util.List<Pos> natural(String id, World world, Pos from, int chunks) {
        return LegacyLand.spots(id, ((LegacyWorld) world).world, from, chunks);
    }

    @Override
    public @Nullable World world(String name) {
        return Worlds.of(LegacyLand.world(name));
    }

    @Override
    public java.util.List<com.lumina.bridge.content.Ore> ores(String extra, java.util.List<com.lumina.bridge.key.Key> more, java.util.function.Predicate<com.lumina.bridge.key.Key> without) {
        return LegacyOres.find(extra, more, without);
    }

    @Override
    public Structures structures() {
        return LegacyStructures.INSTANCE;
    }
}
