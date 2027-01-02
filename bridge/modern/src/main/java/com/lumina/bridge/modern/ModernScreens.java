package com.lumina.bridge.modern;

import com.lumina.bridge.ModId;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.effect.Mark;
import com.lumina.bridge.screen.Beside;
import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.ScreenSpec;
import net.minecraft.nbt.NbtIo;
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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Our screens: one kind of menu for all of them, and the two packets between a screen and its panel; and the way for the one of {@link ModernLooks}. */
final class ModernScreens {
    private static final Map<String, ScreenSpec> SCREENS = new LinkedHashMap<>();
    static MenuType<MachineMenu> type;

    private ModernScreens() {
    }

    /** No menu's number: what is pointed out in the world, one way; that Ctrl is down for the click that comes next, the other. */
    private static final int MARKS = -1;

    static void mark(ServerPlayer player, String name, java.util.List<Mark> marks, int ticks) {
        show(player, MARKS, Mark.write(name, marks, ticks));
    }

    static void ctrl() {
        act(MARKS, "", 0);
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

    private record Opening(ScreenSpec spec, Standing machine) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return machine.title();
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

    static void open(ServerPlayer player, ScreenSpec spec, Standing machine) {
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
            if (menu == MARKS) {
                if (!Beside.Line.told(data))
                    Mark.read(data);
                return;
            }
            if (player.containerMenu instanceof Talks open && player.containerMenu.containerId == menu)
                open.shown(data);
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
            if (menu == MARKS) {
                ToolItem.ctrl(player);
                return;
            }
            if (player.containerMenu instanceof Talks open && player.containerMenu.containerId == menu)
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

    /** A piece of what goes between a page and its desk, either way: {@link PageLine} reads it. */
    record PagePart(byte[] bytes)
            //? if >=1.21
            implements CustomPacketPayload
    {
        void write(FriendlyByteBuf buf) {
            buf.writeByteArray(bytes);
        }

        static PagePart read(FriendlyByteBuf buf) {
            return new PagePart(buf.readByteArray());
        }

        //? if >=1.21 {
        static final Type<PagePart> TYPE = new Type<>(id("page"));

        @Override
        public Type<PagePart> type() {
            return TYPE;
        }
        //?}
    }

    private record PageEnds(Consumer<PagePart> to) implements PageLine.Ends {
        @Override
        public byte[] pack(Data data) throws IOException {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            NbtIo.writeCompressed(Nbt.toNbt(data), out);
            return out.toByteArray();
        }

        @Override
        public Data unpack(byte[] bytes) throws IOException {
            //? if >=1.21 {
            return Nbt.fromNbt(NbtIo.readCompressed(new ByteArrayInputStream(bytes), net.minecraft.nbt.NbtAccounter.create(MOST_UNPACKED)));
            //?} else {
            /*try (java.io.DataInputStream in = new java.io.DataInputStream(new java.util.zip.GZIPInputStream(new ByteArrayInputStream(bytes)))) {
                return Nbt.fromNbt(NbtIo.read(in, new net.minecraft.nbt.NbtAccounter(MOST_UNPACKED)));
            }
            *///?}
        }

        @Override
        public void send(byte[] packet) {
            to.accept(new PagePart(packet));
        }
    }

    /** Memory a tree may take as it is read; a list of all of a large network's products fits. */
    private static final long MOST_UNPACKED = 1L << 28;

    /** From the player's computer, for {@link Beside}. */
    static boolean ask(Data data) {
        return PageLine.ask(new PageEnds(ModernScreens::fromPlayer), data);
    }

    static void beside(ServerPlayer player, Data data) {
        show(player, MARKS, Beside.Line.wrap(data));
    }

    private static void fromPlayer(ServerPlayer player, byte[] packet) {
        if (PageLine.isAsk(packet, toPlayer(player), said -> {
            if (!com.lumina.bridge.recipe.Gather.arrived(player.getUUID(), said, ScreenSide.items()::read))
                OpenScreen.asked(player, said);
        }))
            return;
        if (!PageLine.isKey(packet, (key, at) -> Wearers.pressed(player, key.isEmpty() ? Wearers.PICKED : key, at)))
            PageLine.fromPlayer(player.getUUID(), packet);
    }

    /** As long as it comes: the server's recipes are more than the game reads otherwise. */
    static net.minecraft.nbt.CompoundTag readNbt(FriendlyByteBuf buf) {
        //? if >=1.21 {
        return (net.minecraft.nbt.CompoundTag) buf.readNbt(net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        //?} else {
        /*return buf.readNbt(net.minecraft.nbt.NbtAccounter.UNLIMITED);
        *///?}
    }

    private static final String SYNCED = "synced";

    static void sync(ServerPlayer player) {
        for (Data each : com.lumina.bridge.recipe.Synced.messages())
            send(player, new ModernLooks.Told(com.lumina.bridge.Pos.of(0, 0, 0), new Data().put(SYNCED, each)));
    }

    /** From the player's computer: a key, or a block picked. */
    static void press(@org.jetbrains.annotations.Nullable String key, com.lumina.bridge.@org.jetbrains.annotations.Nullable Pos at) {
        fromPlayer(new PagePart(PageLine.key(key, at)));
    }

    private static void pageArrived(PagePart packet) {
        com.lumina.bridge.modern.client.PageScreen.arrived(packet.bytes, new PageEnds(ModernScreens::fromPlayer));
    }

    //? if >=1.21 {
    static void packets(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(Shown.TYPE, StreamCodec.<RegistryFriendlyByteBuf, Shown>ofMember(Shown::write, Shown::read), (packet, context) -> context.enqueueWork(() -> packet.arrived(context.player())))
                .playToServer(Act.TYPE, StreamCodec.<RegistryFriendlyByteBuf, Act>ofMember(Act::write, Act::read), (packet, context) -> context.enqueueWork(() -> packet.arrived((ServerPlayer) context.player())))
                .playToClient(PagePart.TYPE, StreamCodec.<RegistryFriendlyByteBuf, PagePart>ofMember(PagePart::write, PagePart::read), (packet, context) -> context.enqueueWork(() -> pageArrived(packet)))
                .playToServer(PagePartBack.TYPE, StreamCodec.<RegistryFriendlyByteBuf, PagePartBack>ofMember(PagePartBack::write, PagePartBack::read), (packet, context) -> context.enqueueWork(() -> fromPlayer((ServerPlayer) context.player(), packet.bytes)))
                .playToClient(ModernLooks.Told.TYPE, StreamCodec.<RegistryFriendlyByteBuf, ModernLooks.Told>ofMember(ModernLooks.Told::write, ModernLooks.Told::read), (packet, context) -> context.enqueueWork(packet::arrived));
    }

    static void send(ServerPlayer player, ModernLooks.Told packet) {
        PacketDistributor.sendToPlayer(player, packet);
    }

    static void show(ServerPlayer player, int menu, Data data) {
        if (!(player instanceof net.neoforged.neoforge.common.util.FakePlayer))
            PacketDistributor.sendToPlayer(player, new Shown(menu, data));
    }

    /** The other way needs a name of its own. */
    private record PagePartBack(byte[] bytes) implements CustomPacketPayload {
        static final Type<PagePartBack> TYPE = new Type<>(id("page_back"));

        void write(FriendlyByteBuf buf) {
            buf.writeByteArray(bytes);
        }

        static PagePartBack read(FriendlyByteBuf buf) {
            return new PagePartBack(buf.readByteArray(1 << 15));
        }

        @Override
        public Type<PagePartBack> type() {
            return TYPE;
        }
    }

    static PageLine.Ends toPlayer(ServerPlayer player) {
        return new PageEnds(part -> PacketDistributor.sendToPlayer(player, part));
    }

    private static void fromPlayer(PagePart part) {
        //? if >=26.1 {
        /*net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new PagePartBack(part.bytes));
        *///?} else {
        PacketDistributor.sendToServer(new PagePartBack(part.bytes));
        //?}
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
        CHANNEL.registerMessage(3, PagePart.class, PagePart::write, PagePart::read, (packet, context) -> {
            context.get().enqueueWork(() -> {
                if (context.get().getSender() != null)
                    fromPlayer(context.get().getSender(), packet.bytes);
                else
                    pageArrived(packet);
            });
            context.get().setPacketHandled(true);
        });
    }

    static PageLine.Ends toPlayer(ServerPlayer player) {
        return new PageEnds(part -> CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), part));
    }

    private static void fromPlayer(PagePart part) {
        CHANNEL.sendToServer(part);
    }

    static void send(ServerPlayer player, ModernLooks.Told packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    static void show(ServerPlayer player, int menu, Data data) {
        if (!(player instanceof net.minecraftforge.common.util.FakePlayer))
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
