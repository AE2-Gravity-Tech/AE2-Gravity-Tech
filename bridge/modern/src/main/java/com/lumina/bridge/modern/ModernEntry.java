package com.lumina.bridge.modern;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.lumina.bridge.ModContent;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Platform;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Items;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.port.World;
import com.mojang.logging.LogUtils;

import net.minecraft.SharedConstants;
//? if >=1.21 {
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
//?} else {
/*import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
*///?}

/** Where 1.20.1 and newer start the mod. */
@Mod(ModId.ID)
public final class ModernEntry implements Platform {
    private static final Logger LOG = LogUtils.getLogger();

    //? if >=1.21 {
    public ModernEntry(net.neoforged.bus.api.IEventBus bus) {
    //?} else {
    /*public ModernEntry() {
        var bus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
    *///?}
        ModContent.registerAll(new Blocks(bus));
        //? if >=26.1 {
        /*if (net.neoforged.fml.loading.FMLEnvironment.getDist().isClient())
        *///?} elif >=1.21 {
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient())
        //?} else {
        /*if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient())
        *///?}
            com.lumina.bridge.modern.client.ClientEntry.start(bus);
        //? if >=1.21 {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.LevelEvent.Unload e) -> {
        //?} else {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.level.LevelEvent.Unload e) -> {
        *///?}
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                Worlds.forget(level);
        });
        appeng.api.networking.GridServices.register(Ae2Engine.class, Ae2Grid.class);
        com.lumina.bridge.modern.compat.ModCompat.register();
        //? if >=1.21 {
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            CellItem.start();
            OtherStores.start();
            WornItem.start();
        }));
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent event) -> event.enqueueWork(OtherStores::fillUp));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) -> ExactAmounts.tick(event.getServer()));
        //?} else {
        /*bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            CellItem.start();
            OtherStores.start();
            WornItem.start();
        }));
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent event) -> event.enqueueWork(OtherStores::fillUp));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent event) -> {
            if (event.phase == net.minecraftforge.event.TickEvent.Phase.END)
                ExactAmounts.tick(event.getServer());
        });
        *///?}
        com.lumina.bridge.recipe.Synced.add("recipes", this::tell, this::told);
        // before the game's own recipes are sent, at which the recipe viewers read theirs
        //? if >=1.21 {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.OnDatapackSyncEvent event) -> event.getRelevantPlayers().forEach(ModernScreens::sync));
        //?} else {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.OnDatapackSyncEvent event) -> event.getPlayers().forEach(ModernScreens::sync));
        *///?}
        Wearers.start();
        ModContent.startAll(this);
        ModernStructures.INSTANCE.start();
    }

    @Override
    public String minecraft() {
        //? if >=26.1 {
        /*return SharedConstants.getCurrentVersion().name();
        *///?} else {
        return SharedConstants.getCurrentVersion().getName();
        //?}
    }

    @Override
    public String ae2() {
        return ModList.get().getModContainerById("ae2").map(m -> m.getModInfo().getVersion().toString()).orElse("missing");
    }

    @Override
    public void log(String message) {
        LOG.info(message);
    }

    @Override
    public void warn(String message, @Nullable Throwable error) {
        LOG.warn(message, error);
    }

    @Override
    public java.nio.file.Path worldFolder() {
        return ModernItems.server().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
    }

    @Override
    public void write(java.nio.file.Path file, com.lumina.bridge.data.Data data) throws java.io.IOException {
        java.nio.file.Path part = file.resolveSibling(file.getFileName() + ".part");
        try (java.io.OutputStream out = java.nio.file.Files.newOutputStream(part)) {
            net.minecraft.nbt.NbtIo.writeCompressed(com.lumina.bridge.data.Nbt.toNbt(data), out);
        }
        java.nio.file.Files.move(part, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    @Override
    public com.lumina.bridge.data.Data read(java.nio.file.Path file) throws java.io.IOException {
        try (java.io.InputStream in = java.nio.file.Files.newInputStream(file)) {
            //? if >=1.21 {
            return com.lumina.bridge.data.Nbt.fromNbt(net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap()));
            //?} else {
            /*return com.lumina.bridge.data.Nbt.fromNbt(net.minecraft.nbt.NbtIo.readCompressed(in));
            *///?}
        }
    }

    @Override
    public java.nio.file.Path configFolder() {
        //? if >=1.21 {
        return net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get();
        //?} else {
        /*return net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get();
        *///?}
    }

    @Override
    public HostNode host(World world, Pos pos, NetworkHost host) {
        return Worlds.host(world, pos, host);
    }

    @Override
    public Items items() {
        return new ModernItems();
    }

    @Override
    public java.util.List<com.google.gson.JsonObject> files(String kind) {
        var server = ModernItems.server();
        java.util.List<com.google.gson.JsonObject> out = new java.util.ArrayList<>();
        if (server != null)
            server.getResourceManager().listResources("gvt_recipe/" + kind, name -> name.getPath().endsWith(".json")).forEach((name, resource) -> {
                try (var in = resource.openAsReader()) {
                    out.add(com.google.gson.JsonParser.parseReader(in).getAsJsonObject());
                } catch (java.io.IOException | RuntimeException e) {
                    LOG.warn("Cannot read {}", name, e);
                }
            });
        return out;
    }

    @Override
    public com.lumina.bridge.recipe.Workshop workshop() {
        return new ModernWorkshop(ModernItems.server());
    }

    @Override
    public java.util.List<com.google.gson.JsonObject> others(String type) {
        var server = ModernItems.server();
        java.util.List<com.google.gson.JsonObject> out = new java.util.ArrayList<>();
        if (server == null)
            return out;
        //? if >=1.21 {
        // written back by its own mod: scripts that changed it are heard too
        var ops = server.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        for (var holder : server.getRecipeManager().getRecipes()) {
            var id = net.minecraft.core.registries.BuiltInRegistries.RECIPE_SERIALIZER.getKey(holder.value().getSerializer());
            if (id == null || !id.toString().equals(type))
                continue;
            //? if >=26.4 {
            /*var written = net.minecraft.world.item.crafting.Recipe.DIRECT_CODEC.encodeStart(ops, holder.value()).result();
            *///?} else {
            var written = net.minecraft.world.item.crafting.Recipe.CODEC.encodeStart(ops, holder.value()).result();
            //?}
            if (written.isPresent() && written.get().isJsonObject()) {
                com.google.gson.JsonObject json = written.get().getAsJsonObject();
                //? if >=26.1 {
                /*json.addProperty("id", holder.id().identifier().toString());
                *///?} else {
                json.addProperty("id", holder.id().toString());
                //?}
                out.add(json);
            }
        }
        //?} else {
        /*server.getResourceManager().listResources("recipes", name -> name.getPath().endsWith(".json")).forEach((name, resource) -> {
            var id = new net.minecraft.resources.ResourceLocation(name.getNamespace(), name.getPath().substring("recipes/".length(), name.getPath().length() - ".json".length()));
            var there = server.getRecipeManager().byKey(id);
            if (there.isEmpty() || !type.equals(String.valueOf(net.minecraft.core.registries.BuiltInRegistries.RECIPE_SERIALIZER.getKey(there.get().getSerializer()))))
                return;     // of another kind, or taken away
            try (var in = resource.openAsReader()) {
                com.google.gson.JsonObject json = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
                json.addProperty("id", id.toString());
                out.add(json);
            } catch (java.io.IOException | RuntimeException e) {
                LOG.warn("Cannot read the recipe {}", name, e);
            }
        });
        *///?}
        return out;
    }

    private static final String[] KINDS = {"gravity_processing", "fusion", "graviton_collider", "hole_conversion", "explosion", "space_mining", "mining_rock"};
    /** On the computer of a player on another's server: what that has said. */
    private volatile java.util.Map<String, java.util.List<com.lumina.bridge.data.Data>> told = java.util.Map.of();

    private com.lumina.bridge.data.Data tell() {
        com.lumina.bridge.data.Data out = new com.lumina.bridge.data.Data();
        for (String kind : KINDS) {
            com.lumina.bridge.data.DataList list = new com.lumina.bridge.data.DataList();
            recipes(kind).forEach(list::add);
            out.put(kind, list);
        }
        return out;
    }

    private void told(com.lumina.bridge.data.Data all) {
        java.util.Map<String, java.util.List<com.lumina.bridge.data.Data>> now = new java.util.HashMap<>();
        for (String kind : KINDS) {
            java.util.List<com.lumina.bridge.data.Data> list = new java.util.ArrayList<>();
            all.getList(kind).forEach(list::add);
            now.put(kind, list);
        }
        told = now;
    }

    private net.minecraft.server.packs.resources.ResourceManager readFrom;
    private final java.util.Map<String, java.util.List<com.lumina.bridge.data.Data>> recipes = new java.util.HashMap<>();

    /** Loading data anew gives the server another manager. */
    @Override
    public java.util.List<com.lumina.bridge.data.Data> recipes(String kind) {
        var server = ModernItems.server();
        if (server == null)
            return told.getOrDefault(kind, java.util.List.of());
        if (readFrom != server.getResourceManager()) {
            readFrom = server.getResourceManager();
            recipes.clear();
        }
        return recipes.computeIfAbsent(kind, k -> {
            java.util.List<com.lumina.bridge.data.Data> out = new java.util.ArrayList<>();
            readFrom.listResources("gvt_recipe/" + k, name -> name.getPath().endsWith(".json")).forEach((name, resource) -> {
                try (var in = resource.openAsReader()) {
                    out.add(com.lumina.bridge.data.Json.read(com.google.gson.JsonParser.parseReader(in).getAsJsonObject()));
                } catch (java.io.IOException | RuntimeException e) {
                    LOG.warn("Cannot read the recipe {}", name, e);
                }
            });
            return out;
        });
    }

    @Override
    public java.util.List<Pos> natural(String id, World world, Pos from, int chunks) {
        return ModernLand.spots(id, ((ModernWorld) world).level(), from, chunks);
    }

    @Override
    public @Nullable World world(String name) {
        return Worlds.named(name);
    }

    @Override
    public java.util.List<com.lumina.bridge.content.Ore> ores(String extra, java.util.List<com.lumina.bridge.key.Key> more, java.util.function.Predicate<com.lumina.bridge.key.Key> without) {
        var server = ModernItems.server();
        return server == null ? java.util.List.of() : ModernOres.find(server.overworld(), extra, more, without);
    }

    @Override
    public Structures structures() {
        return ModernStructures.INSTANCE;
    }
}
