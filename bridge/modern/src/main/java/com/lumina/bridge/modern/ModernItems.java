package com.lumina.bridge.modern;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.lumina.bridge.content.Items;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.World;
import net.minecraft.core.registries.BuiltInRegistries;
//? if >=26.1 {
/*import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
import net.minecraft.server.MinecraftServer;
//? if >=1.21 {
import net.neoforged.neoforge.server.ServerLifecycleHooks;
//?} else {
/*import net.minecraftforge.server.ServerLifecycleHooks;
*///?}
import org.jetbrains.annotations.Nullable;

/** AE2's keys saved and named without a network. */
final class ModernItems implements Items {
    static MinecraftServer server() {
        return ServerLifecycleHooks.getCurrentServer();
    }

    //? if >=1.21 {
    /** The server's; on the computer of a player on another's server, those that one sent. */
    private static net.minecraft.core.RegistryAccess registries() {
        return server() != null ? server().registryAccess() : com.lumina.bridge.modern.client.ClientEntry.registries();
    }
    //?}

    @Override
    public @Nullable Key named(String name) {
        Matter matter = Matter.named(name);
        if (matter != null)
            return Keys.of(matter.key());
        //? if >=26.1 {
        /*Identifier id = Identifier.tryParse(name);
        return id == null || !BuiltInRegistries.ITEM.containsKey(id) ? null : Keys.of(AEItemKey.of(BuiltInRegistries.ITEM.getValue(id)));
        *///?} else {
        ResourceLocation id = ResourceLocation.tryParse(name);
        return id == null || !BuiltInRegistries.ITEM.containsKey(id) ? null : Keys.of(AEItemKey.of(BuiltInRegistries.ITEM.get(id)));
        //?}
    }

    @Override
    public java.util.List<Key> fluids(String name) {
        java.util.List<Key> out = new java.util.ArrayList<>();
        for (var each : BuiltInRegistries.FLUID) {
            if (each == net.minecraft.world.level.material.Fluids.EMPTY || !each.isSource(each.defaultFluidState()))
                continue;
            //? if >=26.1 {
            /*Identifier tag = name.startsWith("#") ? Identifier.tryParse(name.substring(1)) : null;
            *///?} else {
            ResourceLocation tag = name.startsWith("#") ? ResourceLocation.tryParse(name.substring(1)) : null;
            //?}
            if (tag != null ? each.defaultFluidState().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, tag)) : BuiltInRegistries.FLUID.getKey(each).toString().equals(name))
                out.add(Keys.of(appeng.api.stacks.AEFluidKey.of(each)));
        }
        return out;
    }

    @Override
    public java.util.List<Key> all(String name) {
        java.util.List<Key> out = new java.util.ArrayList<>();
        if (!name.startsWith("#")) {
            Key one = named(name);
            if (one != null)
                out.add(one);
            return out;
        }
        for (var each : BuiltInRegistries.ITEM)
            if (each != net.minecraft.world.item.Items.AIR && matches(Keys.of(AEItemKey.of(each)), name))
                out.add(Keys.of(AEItemKey.of(each)));
        return out;
    }

    @Override
    public Key with(Key item, Data data) {
        net.minecraft.world.item.ItemStack stack = item.handle(AEItemKey.class).toStack(1);
        ToolItem.write(stack, data);
        return Keys.of(AEItemKey.of(stack));
    }

    @Override
    public Data write(Key key) {
        return tag(Keys.toAe(key));
    }

    @Override
    public @Nullable Key read(Data data) {
        AEKey key = key(data);
        return key == null ? null : Keys.of(key);
    }

    @Override
    public boolean matches(Key key, String name) {
        AEItemKey item = key.handle(AEItemKey.class);
        if (item == null)
            return key.id().equals(name);
        if (!name.startsWith("#"))
            return BuiltInRegistries.ITEM.getKey(item.getItem()).toString().equals(name);
        //? if >=26.1 {
        /*Identifier tag = Identifier.tryParse(name.substring(1));
        *///?} else {
        ResourceLocation tag = ResourceLocation.tryParse(name.substring(1));
        //?}
        return tag != null && item.toStack(1).is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, tag));
    }

    @Override
    public Key mark(String id, Key origin) {
        return Keys.of(AEItemKey.of(((MarkItem) named(id).handle(AEItemKey.class).getItem()).of(Keys.toAe(origin))));
    }

    static boolean isMarkItem(Key key) {
        AEItemKey item = key.handle(AEItemKey.class);
        return item != null && item.getItem() instanceof MarkItem;
    }

    @Override
    public boolean isMark(Key key) {
        return isMarkItem(key);
    }

    @Override
    public @Nullable Key origin(Key mark) {
        AEKey origin = isMark(mark) ? MarkItem.origin(mark.handle(AEItemKey.class).toStack(1)) : null;
        return origin == null ? null : Keys.of(origin);
    }

    @Override
    public Key craftingCard() {
        return Keys.of(AEItemKey.of(appeng.core.definitions.AEItems.CRAFTING_CARD.asItem()));
    }

    @Override
    public Key speedCard() {
        return Keys.of(AEItemKey.of(appeng.core.definitions.AEItems.SPEED_CARD.asItem()));
    }

    @Override
    public boolean isPattern(Key key) {
        AEItemKey item = key.handle(AEItemKey.class);
        return item != null && PatternDetailsHelper.isEncodedPattern(item.toStack(1));
    }

    @Override
    public com.lumina.bridge.network.@Nullable NetworkPattern pattern(Key pattern, World world) {
        AEItemKey item = pattern.handle(AEItemKey.class);
        var details = item == null ? null : PatternDetailsHelper.decodePattern(item, ((ModernWorld) world).level());
        return details == null ? null : Ae2Grid.read(details);
    }

    @Override
    public boolean isForAssembler(Key pattern, World world) {
        AEItemKey item = pattern.handle(AEItemKey.class);
        return item != null && Ae2Grid.isRecipe(PatternDetailsHelper.decodePattern(item, ((ModernWorld) world).level()));
    }

    static Data tag(AEKey key) {
        //? if >=26.1 {
        /*return Nbt.fromNbt((CompoundTag) AEKey.CODEC.encodeStart(registries().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), key).getOrThrow());
        *///?} elif >=1.21 {
        return Nbt.fromNbt(key.toTagGeneric(registries()));
        //?} else {
        /*return Nbt.fromNbt(key.toTagGeneric());
        *///?}
    }

    static @Nullable AEKey key(Data data) {
        //? if >=26.1 {
        /*return AEKey.CODEC.parse(registries().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), Nbt.toNbt(data)).result().orElse(null);
        *///?} elif >=1.21 {
        return AEKey.fromTagGeneric(registries(), Nbt.toNbt(data));
        //?} else {
        /*return AEKey.fromTagGeneric(Nbt.toNbt(data));
        *///?}
    }
}
