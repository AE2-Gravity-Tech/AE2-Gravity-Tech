package com.lumina.bridge.modern;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.MatterSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
//? if >=26.1 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
//? if >=1.21 {
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
//?} else {
/*import net.minecraft.network.FriendlyByteBuf;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One {@link MatterSpec} as AE2 keeps it. It is drawn as an item that nobody can have. */
public final class Matter extends AEKey {
    /** By the kind, and by the full name of each. */
    static final Map<String, Kind> KINDS = new LinkedHashMap<>();
    private static final Map<String, Matter> ALL = new LinkedHashMap<>();

    private final Kind kind;
    private final String id;
    @Nullable Item drawnAs;

    private Matter(Kind kind, String id) {
        this.kind = kind;
        this.id = id;
    }

    static void add(MatterSpec spec) {
        Kind kind = KINDS.computeIfAbsent(spec.kind(), Kind::new);
        Matter matter = new Matter(kind, spec.id());
        ALL.put(ModId.ID + ":" + spec.id(), matter);
    }

    static @Nullable Matter named(String name) {
        return ALL.get(name);
    }

    static java.util.Collection<Matter> all() {
        return ALL.values();
    }

    String id() {
        return id;
    }

    public AEItemKey picture() {
        return AEItemKey.of(new ItemStack(drawnAs));
    }

    /** What terminals call a kind; counted one by one, as items. */
    public static final class Kind extends AEKeyType {
        private Kind(String name) {
            super(ModernScreens.id(name), Matter.class, Component.translatable(ModId.ID + ".key_type." + name));
        }

        public static java.util.Collection<Kind> all() {
            return KINDS.values();
        }

        //? if >=1.21 {
        @Override
        public MapCodec<? extends AEKey> codec() {
            return Codec.STRING.fieldOf("id").xmap(id -> ALL.get(ModId.ID + ":" + id), Matter::id);
        }

        @Override
        public AEKey readFromPacket(RegistryFriendlyByteBuf buf) {
            return ALL.get(ModId.ID + ":" + buf.readUtf());
        }
        //?} else {
        /*@Override
        public @Nullable AEKey loadKeyFromTag(CompoundTag tag) {
            return ALL.get(ModId.ID + ":" + tag.getString("id"));
        }

        @Override
        public AEKey readFromPacket(FriendlyByteBuf buf) {
            return ALL.get(ModId.ID + ":" + buf.readUtf());
        }
        *///?}
    }

    @Override
    public AEKeyType getType() {
        return kind;
    }

    @Override
    public AEKey dropSecondary() {
        return this;
    }

    @Override
    public Object getPrimaryKey() {
        return id;
    }

    //? if >=26.1 {
    /*@Override
    public void toTag(net.minecraft.world.level.storage.ValueOutput out) {
        out.putString("id", id);
    }

    @Override
    public Identifier getId() {
        return ModernScreens.id(id);
    }
    *///?} elif >=1.21 {
    @Override
    public CompoundTag toTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        return tag;
    }

    @Override
    public ResourceLocation getId() {
        return ModernScreens.id(id);
    }
    //?} else {
    /*@Override
    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        return tag;
    }

    @Override
    public ResourceLocation getId() {
        return ModernScreens.id(id);
    }
    *///?}

    //? if >=1.21 {
    @Override
    public void writeToPacket(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(id);
    }

    @Override
    public boolean hasComponents() {
        return false;
    }
    //?} else {
    /*@Override
    public void writeToPacket(FriendlyByteBuf buf) {
        buf.writeUtf(id);
    }
    *///?}

    @Override
    protected Component computeDisplayName() {
        return Component.translatable("item." + ModId.ID + "." + id);
    }

    /** It is nowhere but in a network. */
    @Override
    public void addDrops(long amount, List<ItemStack> drops, Level level, BlockPos pos) {
    }

    @Override
    public String toString() {
        return ModId.ID + ":" + id;
    }
}
