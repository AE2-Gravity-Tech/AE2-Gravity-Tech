package com.lumina.ae2_gvt.factory;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import appeng.api.stacks.GenericStack;
import appeng.menu.guisync.PacketWritable;

import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * What the large gravity factory's screen shows of its work: the lines running (at most {@link #LINES}, null = an
 * idle one) and the totals.
 */
public record FactoryStatus(List<@Nullable Line> lines, long energyPerTick, long itemsPerMinute) implements PacketWritable {
    public static final int LINES = 4;
    public static final FactoryStatus IDLE = new FactoryStatus(List.of(), 0, 0);

    /**
     * What a line does in a tick: runs of one recipe, at most the parallel.
     *
     * @param product   the recipe's output times the runs
     * @param energy    for the runs, as {@code gravitons} and {@code antigravitons}: the recipe's, without what
     *                  the parallel costs, which the machine pays by the tick and not by the run
     */
    public record Line(GenericStack product, long energy, long gravitons, long antigravitons) {
    }

    /** Read by AE2's {@link appeng.menu.guisync.GuiSync}. */
    public FactoryStatus(RegistryFriendlyByteBuf data) {
        this(readLines(data), data.readVarLong(), data.readVarLong());
    }

    private static List<@Nullable Line> readLines(RegistryFriendlyByteBuf data) {
        List<@Nullable Line> lines = new ArrayList<>();
        for (int i = data.readVarInt(); i > 0; i--)
            lines.add(data.readBoolean() ? new Line(GenericStack.readBuffer(data), data.readVarLong(), data.readVarLong(), data.readVarLong()) : null);
        return lines;
    }

    @Override
    public void writeToPacket(RegistryFriendlyByteBuf data) {
        data.writeVarInt(lines.size());
        for (Line line : lines) {
            data.writeBoolean(line != null);
            if (line == null)
                continue;
            GenericStack.writeBuffer(line.product, data);
            data.writeVarLong(line.energy);
            data.writeVarLong(line.gravitons);
            data.writeVarLong(line.antigravitons);
        }
        data.writeVarLong(energyPerTick);
        data.writeVarLong(itemsPerMinute);
    }

    public @Nullable Line line(int index) {
        return index < lines.size() ? lines.get(index) : null;
    }

    public int linesBusy() {
        return (int) lines.stream().filter(line -> line != null).count();
    }
}
