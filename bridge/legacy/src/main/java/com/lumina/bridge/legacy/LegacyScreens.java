package com.lumina.bridge.legacy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.ModId;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.ScreenSpec;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.world.World;
//? if >=1.8 {
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
//?} else {
/*import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.IGuiHandler;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
*///?}

/** Our screens, and the two packets between a screen and its panel; and the way for the one of {@link LegacyLooks}. */
public final class LegacyScreens implements IGuiHandler {
    private static final List<ScreenSpec> SCREENS = new ArrayList<>();
    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(ModId.ID);

    static void add(ScreenSpec spec) {
        SCREENS.add(spec);
    }

    static void start(Object mod) {
        NetworkRegistry.INSTANCE.registerGuiHandler(mod, new LegacyScreens());
        CHANNEL.registerMessage(ShownArrived.class, Shown.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(ActArrived.class, Act.class, 1, Side.SERVER);
        CHANNEL.registerMessage(LegacyLooks.ToldArrived.class, LegacyLooks.Told.class, 2, Side.CLIENT);
        CHANNEL.registerMessage(PageShown.class, PagePart.class, 3, Side.CLIENT);
        CHANNEL.registerMessage(PageAsked.class, PagePart.class, 4, Side.SERVER);
    }

    static void open(EntityPlayerMP player, ScreenSpec spec, MachineTile machine) {
        player.openGui(LegacyEntry.self, SCREENS.indexOf(spec), machine.level(), machine.pos().x(), machine.pos().y(), machine.pos().z());
    }

    // ── IGuiHandler ──

    @Override
    public @Nullable Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        //? if >=1.8 {
        return world.getTileEntity(new BlockPos(x, y, z)) instanceof MachineTile machine ? new MachineContainer(player, SCREENS.get(id), machine) : null;
        //?} else {
        /*return world.getTileEntity(x, y, z) instanceof MachineTile machine ? new MachineContainer(player, SCREENS.get(id), machine) : null;
        *///?}
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        return new MachineGui(new MachineContainer(player, SCREENS.get(id), null));
    }

    // ── packets: to a container by its number, for when another one is open by then ──

    static void show(EntityPlayerMP player, int window, Data data) {
        if (!(player instanceof GuiFakePlayer))
            CHANNEL.sendTo(new Shown(window, data), player);
    }

    static void send(EntityPlayerMP player, LegacyLooks.Told packet) {
        if (!(player instanceof GuiFakePlayer))
            CHANNEL.sendTo(packet, player);
    }

    /** From the player's computer. */
    static void act(int window, String what, int value) {
        CHANNEL.sendToServer(new Act(window, what, value));
    }

    /** A piece of what goes between a page and its desk: {@link PageLine} reads it. */
    public static final class PagePart implements IMessage {
        private byte[] bytes;

        public PagePart() {
        }

        private PagePart(byte[] bytes) {
            this.bytes = bytes;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeBytes(bytes);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
        }
    }

    private record PageEnds(Consumer<PagePart> to) implements PageLine.Ends {
        @Override
        public byte[] pack(Data data) throws IOException {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            CompressedStreamTools.writeCompressed(Nbt.toNbt(data), out);
            return out.toByteArray();
        }

        @Override
        public Data unpack(byte[] bytes) throws IOException {
            try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(bytes)))) {
                //? if >=1.8 {
                return Nbt.fromNbt(CompressedStreamTools.read(in, new NBTSizeTracker(MOST_UNPACKED)));
                //?} else {
                /*return Nbt.fromNbt(CompressedStreamTools.func_152456_a(in, new NBTSizeTracker(MOST_UNPACKED)));
                *///?}
            }
        }

        @Override
        public void send(byte[] packet) {
            to.accept(new PagePart(packet));
        }
    }

    /** Bits a tree may take as it is read; a list of all of a large network's products fits. */
    private static final long MOST_UNPACKED = 1L << 31;

    static PageLine.Ends toPlayer(EntityPlayerMP player) {
        return new PageEnds(part -> CHANNEL.sendTo(part, player));
    }

    public static final class PageShown implements IMessageHandler<PagePart, IMessage> {
        @Override
        public @Nullable IMessage onMessage(PagePart packet, MessageContext context) {
            MachineGui.onThread(player -> PageGui.arrived(packet.bytes, new PageEnds(CHANNEL::sendToServer)));
            return null;
        }
    }

    public static final class PageAsked implements IMessageHandler<PagePart, IMessage> {
        @Override
        public @Nullable IMessage onMessage(PagePart packet, MessageContext context) {
            //? if >=1.8 {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> PageLine.fromPlayer(player.getUniqueID(), packet.bytes));
            //?} else {
            /*PageLine.fromPlayer(context.getServerHandler().playerEntity.getUniqueID(), packet.bytes);      // on the server's thread already
            *///?}
            return null;
        }
    }

    public static final class Shown implements IMessage {
        private int window;
        private Data data;

        public Shown() {
        }

        private Shown(int window, Data data) {
            this.window = window;
            this.data = data;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(window);
            ByteBufUtils.writeTag(buf, Nbt.toNbt(data));
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            window = buf.readInt();
            data = Nbt.fromNbt(ByteBufUtils.readTag(buf));
        }
    }

    public static final class ShownArrived implements IMessageHandler<Shown, IMessage> {
        @Override
        public @Nullable IMessage onMessage(Shown packet, MessageContext context) {
            MachineGui.onThread(player -> {
                if (player.openContainer instanceof MachineContainer open && open.windowId == packet.window)
                    open.shown = packet.data;
            });
            return null;
        }
    }

    public static final class Act implements IMessage {
        private static final int LONGEST = 64;
        private int window, value;
        private String what;

        public Act() {
        }

        private Act(int window, String what, int value) {
            this.window = window;
            this.what = what;
            this.value = value;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(window);
            buf.writeInt(value);
            ByteBufUtils.writeUTF8String(buf, what);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            window = buf.readInt();
            value = buf.readInt();
            what = buf.readableBytes() > LONGEST ? "" : ByteBufUtils.readUTF8String(buf);
        }
    }

    public static final class ActArrived implements IMessageHandler<Act, IMessage> {
        @Override
        public @Nullable IMessage onMessage(Act packet, MessageContext context) {
            //? if >=1.8 {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> arrived(packet, player));
            //?} else {
            /*arrived(packet, context.getServerHandler().playerEntity);      // on the server's thread already
            *///?}
            return null;
        }

        private static void arrived(Act packet, EntityPlayerMP player) {
            if (player.openContainer instanceof MachineContainer open && open.windowId == packet.window)
                open.act(player, packet.what, packet.value);
        }
    }
}
