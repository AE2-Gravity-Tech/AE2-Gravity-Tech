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
import com.lumina.bridge.effect.Mark;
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
    /** Numbers of screens that are no {@link ScreenSpec}: a terminal on the side added to the first, and one in the player's slot x. */
    static final int ON_CABLE = 1000, CARRIED = 2000;
    /** Added to a {@link ScreenSpec}'s number once for each side: it is of a part there. */
    private static final int ON_PART = 100;
    /** No window's number: what is pointed out in the world, one way; that Ctrl is down for the click that comes next, the other. */
    private static final int MARKS = -1;

    static void mark(EntityPlayerMP player, String name, List<Mark> marks, int ticks) {
        show(player, MARKS, Mark.write(name, marks, ticks));
    }

    static void ctrl() {
        act(MARKS, "", 0);
    }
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

    /** @param part 0 for a block; for a part on a cable the number of its side, from 1 on */
    static void open(EntityPlayerMP player, ScreenSpec spec, Standing machine, int part) {
        player.openGui(LegacyEntry.self, SCREENS.indexOf(spec) + part * ON_PART, player.getEntityWorld(), machine.pos().x(), machine.pos().y(), machine.pos().z());
    }

    /** The part a terminal's number means; null when it is not there any more. */
    private static @Nullable TerminalPart part(int id, World world, int x, int y, int z) {
        //? if >=1.8 {
        return world.getTileEntity(new BlockPos(x, y, z)) instanceof appeng.api.parts.IPartHost host
                && host.getPart(appeng.api.util.AEPartLocation.fromOrdinal(id - ON_CABLE)) instanceof TerminalPart part ? part : null;
        //?} else {
        /*return world.getTileEntity(x, y, z) instanceof appeng.api.parts.IPartHost host
                && host.getPart(net.minecraftforge.common.util.ForgeDirection.getOrientation(id - ON_CABLE)) instanceof TerminalPart part ? part : null;
        *///?}
    }

    /** AE2's further screens ask the container where it was opened. */
    private static <C extends appeng.container.AEBaseContainer> C opened(C container, Object on, World world, int x, int y, int z, int side) {
        appeng.container.ContainerOpenContext context = new appeng.container.ContainerOpenContext(on);
        context.setWorld(world);
        context.setX(x);
        context.setY(y);
        context.setZ(z);
        //? if >=1.8 {
        context.setSide(appeng.api.util.AEPartLocation.fromOrdinal(side));
        //?} else {
        /*context.setSide(net.minecraftforge.common.util.ForgeDirection.getOrientation(side));
        *///?}
        container.setOpenContext(context);
        return container;
    }

    /** One that is open without a screen, for the checks. */
    public static appeng.container.implementations.ContainerPatternTerm open(EntityPlayerMP player, TerminalPart part) {
        TerminalContainer open = new TerminalContainer(player.inventory, part);
        player.openContainer = open;
        return open;
    }

    // ── IGuiHandler ──

    @Override
    public @Nullable Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id >= CARRIED) {
            TerminalItem.Host host = TerminalItem.host(player, x);
            //? if >=1.8 {
            return host == null ? null : opened(new TerminalContainer.Carried(player.inventory, host), host, world, x, y, z, 6);
            //?} else {
            /*return host == null ? null : opened(new TerminalContainer(player.inventory, host), host, world, x, y, z, 6);
            *///?}
        }
        if (id >= ON_CABLE) {
            TerminalPart part = part(id, world, x, y, z);
            return part == null ? null : opened(new TerminalContainer(player.inventory, part), part, world, x, y, z, id - ON_CABLE);
        }
        if (id >= ON_PART) {
            MachinePart part = MachinePart.at(world, x, y, z, id / ON_PART - 1);
            return part == null ? null : new MachineContainer(player, SCREENS.get(id % ON_PART), part);
        }
        //? if >=1.8 {
        return world.getTileEntity(new BlockPos(x, y, z)) instanceof MachineTile machine ? new MachineContainer(player, SCREENS.get(id), machine) : null;
        //?} else {
        /*return world.getTileEntity(x, y, z) instanceof MachineTile machine ? new MachineContainer(player, SCREENS.get(id), machine) : null;
        *///?}
    }

    @Override
    public @Nullable Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id >= CARRIED) {
            TerminalItem.Host host = TerminalItem.host(player, x);
            return host == null ? null : new TerminalGui(player.inventory, host);
        }
        if (id >= ON_CABLE) {
            TerminalPart part = part(id, world, x, y, z);
            return part == null ? null : new TerminalGui(player.inventory, part);
        }
        return new MachineGui(new MachineContainer(player, SCREENS.get(id % ON_PART), null));
    }

    // ── packets: to a container by its number, for when another one is open by then ──

    static void show(EntityPlayerMP player, int window, Data data) {
        if (!(player instanceof net.minecraftforge.common.util.FakePlayer))
            CHANNEL.sendTo(new Shown(window, data), player);
    }

    static void send(EntityPlayerMP player, LegacyLooks.Told packet) {
        if (!(player instanceof GuiFakePlayer))
            CHANNEL.sendTo(packet, player);
    }

    /** From the player's computer, for {@link com.lumina.bridge.screen.Beside}. */
    static boolean ask(Data data) {
        return PageLine.ask(new PageEnds(CHANNEL::sendToServer), data);
    }

    static void beside(EntityPlayerMP player, Data data) {
        show(player, MARKS, com.lumina.bridge.screen.Beside.Line.wrap(data));
    }

    private static void fromPlayer(EntityPlayerMP player, byte[] packet) {
        if (PageLine.isAsk(packet, toPlayer(player), said -> {
            if (!com.lumina.bridge.recipe.Gather.arrived(player.getUniqueID(), said, LegacyItems.INSTANCE::read))
                OpenScreen.asked(player, said);
        }))
            return;
        if (!PageLine.isKey(packet, (key, at) -> Wearers.pressed(player, key.isEmpty() ? Wearers.PICKED : key, at)))
            PageLine.fromPlayer(player.getUniqueID(), packet);
    }

    static void sync(EntityPlayerMP player) {
        for (Data each : com.lumina.bridge.recipe.Synced.messages())
            send(player, new LegacyLooks.Told(com.lumina.bridge.Pos.of(0, 0, 0), new Data().put("synced", each)));
    }

    /** From the player's computer: a key, or a block picked. */
    static void press(@Nullable String key, com.lumina.bridge.@Nullable Pos at) {
        PagePart packet = new PagePart();
        packet.bytes = PageLine.key(key, at);
        CHANNEL.sendToServer(packet);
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
            player.getServerWorld().addScheduledTask(() -> fromPlayer(player, packet.bytes));
            //?} else {
            /*fromPlayer(context.getServerHandler().playerEntity, packet.bytes);      // on the server's thread already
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
            Nbt.write(buf, data);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            window = buf.readInt();
            data = Nbt.read(buf);
        }
    }

    public static final class ShownArrived implements IMessageHandler<Shown, IMessage> {
        @Override
        public @Nullable IMessage onMessage(Shown packet, MessageContext context) {
            MachineGui.onThread(player -> {
                if (packet.window == MARKS) {
                    if (!com.lumina.bridge.screen.Beside.Line.told(packet.data))
                        Mark.read(packet.data);
                } else if (player.openContainer instanceof MachineContainer open && open.windowId == packet.window)
                    open.shown = packet.data;
                else if (net.minecraft.client.Minecraft.getMinecraft().currentScreen instanceof TerminalGui gui && gui.inventorySlots.windowId == packet.window)
                    gui.shown = packet.data;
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
            if (packet.window == MARKS)
                ToolItem.ctrl(player);
            else if (player.openContainer instanceof Talks open && player.openContainer.windowId == packet.window)
                open.act(player, packet.what, packet.value);
        }
    }
}
