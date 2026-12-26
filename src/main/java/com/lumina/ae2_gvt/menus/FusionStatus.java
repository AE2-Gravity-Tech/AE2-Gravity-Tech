package com.lumina.ae2_gvt.menus;

import appeng.menu.guisync.PacketWritable;

import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * What the fusion controller's screen shows; the recipe itself is in Jade ({@link com.lumina.ae2_gvt.structure.Work}).
 *
 * @param need      the temperature it takes; 0 when there is no work
 */
public record FusionStatus(State state, int need, long energyIn, long energyOut) implements PacketWritable {
    public enum State {
        UNFORMED,
        /** no assembly of the tower is on a running ME network */
        UNCONNECTED,
        IDLE,
        /** what was made has no room in the network */
        FULL,
        /** on its way to what the recipe needs */
        HEATING,
        /** the target temperature is below what the recipe needs */
        TOO_COLD,
        RUNNING
    }

    public static final FusionStatus NONE = new FusionStatus(State.UNFORMED, 0, 0, 0);

    /** Read by AE2's {@link appeng.menu.guisync.GuiSync}. */
    public FusionStatus(RegistryFriendlyByteBuf data) {
        this(data.readEnum(State.class), data.readVarInt(), data.readVarLong(), data.readVarLong());
    }

    @Override
    public void writeToPacket(RegistryFriendlyByteBuf data) {
        data.writeEnum(state);
        data.writeVarInt(need);
        data.writeVarLong(energyIn);
        data.writeVarLong(energyOut);
    }
}
