package com.lumina.bridge.modern;

import appeng.api.stacks.AEItemKey;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Any machine's open screen: its slots, then the player's. */
public final class MachineMenu extends AbstractContainerMenu implements Talks {
    final ScreenSpec spec;
    private final Player player;
    /** On the server only, as is the machine. */
    private final @Nullable MachineEntity machine;
    private final @Nullable Panel panel;
    private final int own;
    /** What the panel said last. */
    Data shown = new Data();

    /** On the player's computer. */
    MachineMenu(int id, Inventory inventory, ScreenSpec spec) {
        this(id, inventory, spec, null);
    }

    MachineMenu(int id, Inventory inventory, ScreenSpec spec, @Nullable MachineEntity machine) {
        super(ModernScreens.type, id);
        this.spec = spec;
        this.player = inventory.player;
        this.machine = machine;
        this.panel = machine == null ? null : spec.panel().apply(machine.machine());
        for (ScreenSpec.Slots block : spec.slots())
            for (int i = 0; i < block.columns() * block.rows(); i++)
                addSlot(new MachineSlot(block, i, panel));
        own = slots.size();
        for (int i = 0; i < 36; i++) {
            int x = spec.playerLeft() + i % 9 * 18, y = spec.playerTop() + (i < 27 ? i / 9 * 18 : 58);
            //? if >=26.4 {
            /*addSlot(new Slot(inventory, i < 27 ? i + 9 : i - 27, x, y, i < 27 ? Slot.Section.INVENTORY : Slot.Section.HOTBAR));
            *///?} else {
            addSlot(new Slot(inventory, i < 27 ? i + 9 : i - 27, x, y));
            //?}
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return machine == null || !machine.isRemoved() && machine.getBlockPos().distToCenterSqr(player.position()) <= 64;
    }

    /** What moves is worked out on the server alone. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (panel == null || !slot.hasItem())
            return ItemStack.EMPTY;
        ItemStack stack = slot.getItem().copy();
        if (index >= own) {
            stack.shrink(panel.quickMove(Keys.of(AEItemKey.of(stack)), stack.getCount()));
            slot.set(stack);
        } else {
            int before = stack.getCount();
            moveItemStackTo(stack, own, slots.size(), true);
            slot.remove(before - stack.getCount());
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (panel == null || !(player instanceof ServerPlayer to))
            return;
        Data now = new Data();
        panel.show(now);
        if (!now.equals(shown)) {
            shown = now;
            ModernScreens.show(to, containerId, now);
        }
    }

    @Override
    public void shown(Data data) {
        shown = data;
    }

    @Override
    public void act(ServerPlayer from, String what, int value) {
        if (panel != null && stillValid(from))
            panel.act(new ModernPlayer(from), what, value);
    }
}
