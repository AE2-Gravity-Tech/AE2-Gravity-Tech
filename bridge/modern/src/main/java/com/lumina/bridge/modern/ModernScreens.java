package com.lumina.bridge.modern;

import com.lumina.bridge.ModId;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.screen.ScreenSpec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
//? if >=26.1 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
//? if >=1.21 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
//?} else {
/*import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
*///?}

import java.util.LinkedHashMap;
import java.util.Map;

/** Our screens: one kind of menu for all of them, and the two packets between a screen and its panel; and the way for the one of {@link ModernLooks}. */
final class ModernScreens {
    private static final Map<String, ScreenSpec> SCREENS = new LinkedHashMap<>();
    static MenuType<MachineMenu> type;

    private ModernScreens() {
    }

    static void add(ScreenSpec spec) {
        SCREENS.put(spec.id(), spec);
    }

    static MenuType<MachineMenu> makeType() {
        //? if >=1.21 {
        return type = IMenuTypeExtension.create((id, inventory, buf) -> new MachineMenu(id, inventory, SCREENS.get(buf.readUtf())));
        //?} else {
        /*return type = IForgeMenuType.create((id, inventory, buf) -> new MachineMenu(id, inventory, SCREENS.get(buf.readUtf())));
        *///?}
    }

    private record Opening(ScreenSpec spec, MachineEntity machine) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return machine.getBlockState().getBlock().getName();
        }

        @Override
        public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
            return new MachineMenu(id, inventory, spec, machine);
        }

        //? if >=1.21 {
        @Override
        public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buf) {
            buf.writeUtf(spec.id());
        }
        //?}
    }

    static void open(ServerPlayer player, ScreenSpec spec, MachineEntity machine) {
        //? if >=1.21 {
        player.openMenu(new Opening(spec, machine));
        //?} else {
        /*if (player instanceof GuiFakePlayer)
            player.openMenu(new Opening(spec, machine));
        else
            NetworkHooks.openScreen(player, new Opening(spec, machine), buf -> buf.writeUtf(spec.id()));
        *///?}
    }

    // ── packets: to a menu by its number, for when another one is open by then ──

    record Shown(int menu, Data data)
            //? if >=1.21
            implements CustomPacketPayload
    {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(menu);
            buf.writeNbt(Nbt.toNbt(data));
        }

        static Shown read(FriendlyByteBuf buf) {
            return new Shown(buf.readVarInt(), Nbt.fromNbt(buf.readNbt()));
        }

        /** On the player's computer. */
        void arrived(Player player) {
            if (player.containerMenu instanceof MachineMenu open && open.containerId == menu)
                open.shown = data;
        }

        //? if >=1.21 {
        static final Type<Shown> TYPE = new Type<>(id("shown"));

        @Override
        public Type<Shown> type() {
            return TYPE;
        }
        //?}
    }

    record Act(int menu, String what, int value)
            //? if >=1.21
            implements CustomPacketPayload
    {
        private static final int LONGEST = 64;

        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(menu);
            buf.writeUtf(what, LONGEST);
            buf.writeInt(value);
        }

        static Act read(FriendlyByteBuf buf) {
            return new Act(buf.readVarInt(), buf.readUtf(LONGEST), buf.readInt());
        }

        void arrived(ServerPlayer player) {
            if (player.containerMenu instanceof MachineMenu open && open.containerId == menu)
                open.act(player, what, value);
        }

        //? if >=1.21 {
        static final Type<Act> TYPE = new Type<>(id("act"));

        @Override
        public Type<Act> type() {
            return TYPE;
        }
        //?}
    }

    //? if >=1.21 {
    static void packets(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(Shown.TYPE, StreamCodec.<RegistryFriendlyByteBuf, Shown>ofMember(Shown::write, Shown::read), (packet, context) -> context.enqueueWork(() -> packet.arrived(context.player())))
                .playToServer(Act.TYPE, StreamCodec.<RegistryFriendlyByteBuf, Act>ofMember(Act::write, Act::read), (packet, context) -> context.enqueueWork(() -> packet.arrived((ServerPlayer) context.player())))
                .playToClient(ModernLooks.Told.TYPE, StreamCodec.<RegistryFriendlyByteBuf, ModernLooks.Told>ofMember(ModernLooks.Told::write, ModernLooks.Told::read), (packet, context) -> context.enqueueWork(packet::arrived));
    }

    static void send(ServerPlayer player, ModernLooks.Told packet) {
        PacketDistributor.sendToPlayer(player, packet);
    }

    static void show(ServerPlayer player, int menu, Data data) {
        if (!(player instanceof GuiFakePlayer))
            PacketDistributor.sendToPlayer(player, new Shown(menu, data));
    }

    /** From the player's computer. */
    static void act(int menu, String what, int value) {
        //? if >=26.1 {
        /*net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new Act(menu, what, value));
        *///?} else {
        PacketDistributor.sendToServer(new Act(menu, what, value));
        //?}
    }
    //?} else {
    /*private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(id("screens"), () -> "1", "1"::equals, "1"::equals);

    static void packets() {
        CHANNEL.registerMessage(0, Shown.class, Shown::write, Shown::read, (packet, context) -> {
            context.get().enqueueWork(() -> packet.arrived(com.lumina.bridge.modern.client.ClientEntry.player()));
            context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1, Act.class, Act::write, Act::read, (packet, context) -> {
            context.get().enqueueWork(() -> packet.arrived(context.get().getSender()));
            context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(2, ModernLooks.Told.class, ModernLooks.Told::write, ModernLooks.Told::read, (packet, context) -> {
            context.get().enqueueWork(packet::arrived);
            context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void send(ServerPlayer player, ModernLooks.Told packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    static void show(ServerPlayer player, int menu, Data data) {
        if (!(player instanceof GuiFakePlayer))
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Shown(menu, data));
    }

    // from the player's computer
    static void act(int menu, String what, int value) {
        CHANNEL.sendToServer(new Act(menu, what, value));
    }
    *///?}

    //? if >=26.1 {
    /*static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ModId.ID, path);
    }
    *///?} elif >=1.21 {
    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ModId.ID, path);
    }
    //?} else {
    /*static ResourceLocation id(String path) {
        return new ResourceLocation(ModId.ID, path);
    }
    *///?}
}
