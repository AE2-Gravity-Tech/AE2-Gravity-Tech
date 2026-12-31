package com.lumina.bridge.data;

import java.util.Map;

import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagFloat;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.nbt.NBTTagShort;
import net.minecraft.nbt.NBTTagString;

/** The older versions' side of {@link Data}: Minecraft's NBT in and out, tag types kept as they are. */
public final class Nbt {
    private Nbt() {
    }

    public static NBTTagCompound toNbt(Data data) {
        NBTTagCompound out = new NBTTagCompound();
        for (Map.Entry<String, Object> e : data.raw().entrySet())
            out.setTag(e.getKey(), tagOf(e.getValue()));
        return out;
    }

    public static Data fromNbt(NBTTagCompound tag) {
        Data out = new Data();
        //? if >=1.8 {
        for (String key : tag.getKeySet())
        //?} else {
        /*for (Object each : tag.func_150296_c()) {
            String key = (String) each;
        *///?}
            out.values.put(key, valueOf(tag.getTag(key)));
        //? if <1.8
        /*}*/
        return out;
    }

    /** Into a message. 1.7.10's own way cannot tell more than 32 KB. */
    public static void write(io.netty.buffer.ByteBuf to, Data data) {
        //? if >=1.8 {
        net.minecraftforge.fml.common.network.ByteBufUtils.writeTag(to, toNbt(data));
        //?} else {
        /*try {
            byte[] bytes = net.minecraft.nbt.CompressedStreamTools.compress(toNbt(data));
            to.writeInt(bytes.length);
            to.writeBytes(bytes);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        *///?}
    }

    /** What {@link #write} wrote, for messages of a server. */
    public static Data read(io.netty.buffer.ByteBuf from) {
        //? if >=1.8 {
        return fromNbt(net.minecraftforge.fml.common.network.ByteBufUtils.readTag(from));
        //?} else {
        /*try {
            int length = from.readInt();
            if (length < 0 || length > from.readableBytes())
                throw new java.io.IOException("a message of " + length + " bytes");
            byte[] bytes = new byte[length];
            from.readBytes(bytes);
            return fromNbt(net.minecraft.nbt.CompressedStreamTools.func_152457_a(bytes, net.minecraft.nbt.NBTSizeTracker.field_152451_a));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        *///?}
    }

    private static NBTBase tagOf(Object v) {
        if (v instanceof Integer i)
            return new NBTTagInt(i);
        if (v instanceof Long l)
            return new NBTTagLong(l);
        if (v instanceof Double d)
            return new NBTTagDouble(d);
        if (v instanceof Float f)
            return new NBTTagFloat(f);
        if (v instanceof Short s)
            return new NBTTagShort(s);
        if (v instanceof Byte b)
            return new NBTTagByte(b);
        if (v instanceof String s)
            return new NBTTagString(s);
        if (v instanceof int[] a)
            return new NBTTagIntArray(a.clone());
        if (v instanceof byte[] a)
            return new net.minecraft.nbt.NBTTagByteArray(a.clone());
        if (v instanceof Data d)
            return toNbt(d);
        if (v instanceof DataList l) {
            NBTTagList out = new NBTTagList();
            for (Object o : l.raw())
                out.appendTag(tagOf(o));
            return out;
        }
        throw new IllegalArgumentException("not saveable: " + v);
    }

    private static Object valueOf(NBTBase t) {
        //? if >=1.8 {
        if (t instanceof NBTTagByte n)
            return n.getByte();
        if (t instanceof NBTTagShort n)
            return n.getShort();
        if (t instanceof NBTTagInt n)
            return n.getInt();
        if (t instanceof NBTTagLong n)
            return n.getLong();
        if (t instanceof NBTTagFloat n)
            return n.getFloat();
        if (t instanceof NBTTagDouble n)
            return n.getDouble();
        if (t instanceof NBTTagString s)
            return s.getString();
        if (t instanceof NBTTagIntArray a)
            return a.getIntArray().clone();
        if (t instanceof net.minecraft.nbt.NBTTagByteArray a)
            return a.getByteArray().clone();
        //?} else {
        /*if (t instanceof NBTTagByte n)
            return n.func_150290_f();
        if (t instanceof NBTTagShort n)
            return n.func_150289_e();
        if (t instanceof NBTTagInt n)
            return n.func_150287_d();
        if (t instanceof NBTTagLong n)
            return n.func_150291_c();
        if (t instanceof NBTTagFloat n)
            return n.func_150288_h();
        if (t instanceof NBTTagDouble n)
            return n.func_150286_g();
        if (t instanceof NBTTagString s)
            return s.func_150285_a_();
        if (t instanceof NBTTagIntArray a)
            return a.func_150302_c().clone();
        if (t instanceof net.minecraft.nbt.NBTTagByteArray a)
            return a.func_150292_c().clone();
        *///?}
        if (t instanceof NBTTagCompound c)
            return fromNbt(c);
        if (t instanceof NBTTagList l) {
            DataList out = new DataList();
            //? if >=1.8 {
            for (int i = 0; i < l.tagCount(); i++)
                out.items.add(valueOf(l.get(i)));
            //?} else {
            /*// 1.7.10 shows an entry of any type only when it is taken out: last first, off a copy
            NBTTagList left = (NBTTagList) l.copy();
            while (left.tagCount() > 0)
                out.items.add(0, valueOf(left.removeTag(left.tagCount() - 1)));
            *///?}
            return out;
        }
        throw new IllegalArgumentException("not readable: " + t);
    }
}
