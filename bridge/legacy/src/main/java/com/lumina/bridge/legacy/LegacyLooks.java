package com.lumina.bridge.legacy;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.look.Dress;
import com.lumina.bridge.look.Looks;

import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.world.IBlockAccess;
//? if >=1.8 {
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
//?} else {
/*import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
*///?}

/** How our blocks look while their structure is formed: what the server tells of it, and what the pictures ask. */
public final class LegacyLooks {
    static final Dress.Room ROOM = new Dress.Room();
    /** Those of no block. */
    static final java.util.List<com.lumina.bridge.content.BlockSpec> ONLY = new java.util.ArrayList<>();
    static final java.util.List<com.lumina.bridge.effect.SceneSpec> SCENES = new java.util.ArrayList<>();
    /** What {@link #SCENES} are told, in the way of how a structure looks. */
    static final String SCENE = "scene";

    private LegacyLooks() {
    }

    private static @Nullable String id(Block block) {
        com.lumina.bridge.content.BlockSpec spec = Ours.of(block);
        return spec == null ? null : ModId.ID + ":" + spec.id();
    }

    private static Block block(IBlockAccess world, int x, int y, int z) {
        //? if >=1.8 {
        return world.getBlockState(new BlockPos(x, y, z)).getBlock();
        //?} else {
        /*return world.getBlock(x, y, z);
        *///?}
    }

    /** Null when the block there looks as it is. Any thread. */
    static @Nullable Dress dress(IBlockAccess world, int x, int y, int z, Block block) {
        return ROOM.of(id(block), x, y, z, new Dress.Blocks() {
            @Override
            public @Nullable String at(int x, int y, int z) {
                return id(block(world, x, y, z));
            }

            @Override
            public int eighths(int x, int y, int z) {
                return Ours.eighths(world, x, y, z);
            }
        });
    }

    /** Part of a picture's width that its tiles take: these versions want a square, so it holds them more than once. */
    static float width(Dress.Layer layer) {
        return layer.columns() == 0 ? 1 : (float) layer.columns() / com.lumina.bridge.look.Joined.TILES;
    }

    /** From the server: how a structure looks from now on, or, without a place, that there is none yet in this world. */
    public static final class Told implements IMessage {
        private @Nullable Pos at;
        private @Nullable Data shown;

        public Told() {
        }

        Told(@Nullable Pos at, @Nullable Data shown) {
            this.at = at;
            this.shown = shown;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeBoolean(at != null);
            if (at == null)
                return;
            buf.writeLong(at.packed());
            buf.writeBoolean(shown != null);
            if (shown != null)
                ByteBufUtils.writeTag(buf, Nbt.toNbt(shown));
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            if (!buf.readBoolean())
                return;
            at = new Pos(buf.readLong());
            shown = buf.readBoolean() ? Nbt.fromNbt(ByteBufUtils.readTag(buf)) : null;
        }
    }

    public static final class ToldArrived implements IMessageHandler<Told, IMessage> {
        @Override
        public @Nullable IMessage onMessage(Told packet, MessageContext context) {
            MachineGui.onThread(player -> {
                if (packet.shown != null && packet.shown.contains(SCENE)) {
                    //? if >=1.8 {
                    long time = player.world.getTotalWorldTime();
                    //?} else {
                    /*long time = player.worldObj.getTotalWorldTime();
                    *///?}
                    SCENES.forEach(spec -> spec.scene().told(packet.at, packet.shown.getData(SCENE), time));
                    return;
                }
                Looks looks = ROOM.looks();
                if (looks == null)
                    return;
                if (packet.at == null) {
                    looks.cleared();
                    return;
                }
                int[] c = looks.changed(packet.at, packet.shown);
                if (c == null || player == null)
                    return;
                //? if >=1.8 {
                player.world.markBlockRangeForRenderUpdate(c[0], c[1], c[2], c[3], c[4], c[5]);
                //?} else {
                /*player.worldObj.markBlockRangeForRenderUpdate(c[0], c[1], c[2], c[3], c[4], c[5]);
                *///?}
            });
            return null;
        }
    }
}
