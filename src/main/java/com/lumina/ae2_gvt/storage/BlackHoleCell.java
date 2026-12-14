package com.lumina.ae2_gvt.storage;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import appeng.api.stacks.AEKey;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.ICellHandler;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import appeng.items.AEBaseItem;
import com.lumina.ae2_gvt.components.DataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.server.ServerLifecycleHooks;

/** 黑洞存儲磁盤: goes in an ME drive; holds anything, without limit. The item has an id, the world has the contents. */
public final class BlackHoleCell extends AEBaseItem {
    final boolean recovery;

    public BlackHoleCell(Properties properties) {
        this(properties, false);
    }

    public BlackHoleCell(Properties properties, boolean recovery) {
        super(properties.stacksTo(1));
        this.recovery = recovery;
    }

    /** Where the disk's contents are kept, or null for a disk never used. */
    static UUID diskId(ItemStack stack) {
        return DataComponents.BLACK_HOLE_DISK.get(stack);
    }

    /** A single extraction-only disk for the contents left when a machine is removed. */
    public static ItemStack recover(MinecraftServer server, Map<AEKey, BigInteger> contents) {
        ItemStack stack = new ItemStack(com.lumina.ae2_gvt.items.Items.RECOVERY_CELL.get());
        UUID id = UUID.randomUUID();
        DataComponents.BLACK_HOLE_DISK.set(stack, id);
        BlackHoleDisks disks = BlackHoleDisks.of(server);
        disks.contents(id).putAll(contents);
        disks.setDirty();
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }

    /** Lets AE2 open the disks (during common setup). */
    public static void registerHandler() {
        StorageCells.addCellHandler(new Handler());
    }

    private static final class Handler implements ICellHandler {
        @Override
        public boolean isCell(ItemStack stack) {
            return stack.getItem() instanceof BlackHoleCell;
        }

        @Override
        public StorageCell getCellInventory(ItemStack stack, ISaveProvider host) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null || !isCell(stack))
                return null;
            UUID id = DataComponents.BLACK_HOLE_DISK.get(stack);
            if (id == null) {
                id = UUID.randomUUID();
                DataComponents.BLACK_HOLE_DISK.set(stack, id);
                if (host != null)
                    host.saveChanges();
            }
            BlackHoleDisks disks = BlackHoleDisks.of(server);
            return new BlackHoleCellInventory(stack, disks, disks.contents(id), host);
        }
    }
}
