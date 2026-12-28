package com.lumina.check;

import com.lumina.bridge.Face;
import com.lumina.bridge.Positions;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.wire.Wire;
import com.lumina.bridge.wire.WireBuf;

import io.netty.buffer.Unpooled;

/** The same for every version, against that version's own Minecraft: what goes through the bridge comes back as it was. */
public final class BridgeCheck {
    private BridgeCheck() {
    }

    private static void expect(boolean holds, String what) {
        if (!holds)
            throw new AssertionError(what);
    }

    public static void main(String[] args) {
        Data data = new Data().putInt("int", -7).putLong("long", Long.MIN_VALUE).putDouble("double", 0.1).putBoolean("yes", true)
                .putString("text", "雙星").putIntArray("ints", new int[]{1, -2, 3}).put("inner", new Data().putInt("n", 1))
                .put("list", new DataList().add(new Data().putInt("n", 1)).add(new Data().putInt("n", 2)).add(new Data().putInt("n", 3)))
                .put("names", new DataList().addString("a").addString("b").addString("c"));
        Data back = Nbt.fromNbt(Nbt.toNbt(data));
        expect(back.equals(data), "saved data: " + back + " instead of " + data);
        expect(back.getList("names").strings().equals(java.util.List.of("a", "b", "c")), "a list keeps its order: " + back);

        for (Face face : Face.values())
            expect(Positions.of(Positions.toMc(face)) == face && Positions.toMc(face).name().equals(face.name()), "face " + face);

        WireBuf wire = Wire.of(Unpooled.buffer());
        int[] numbers = {0, 127, 128, 300, Integer.MAX_VALUE, -1};
        for (int n : numbers)
            wire.writeVarInt(n);
        wire.writeBytes(new byte[]{1, 2, 3});
        for (int n : numbers)
            expect(wire.readVarInt() == n, "number " + n);
        expect(wire.readBytes(3)[2] == 3, "bytes");
        System.out.println("bridge check passed on Minecraft " + args[0]);
    }
}
