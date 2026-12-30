package com.lumina.bridge.legacy;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
//? if >=1.8
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** Any machine's open screen: its slots, then the player's. */
public final class MachineContainer extends Container implements Talks {
    final ScreenSpec spec;
    private final EntityPlayer player;
    /** On the server only, as is the machine. */
    private final @Nullable MachineTile machine;
    private final @Nullable Panel panel;
    private final int own;
    /** What the panel said last. */
    Data shown = new Data();

    /** @param machine null on the player's computer */
    MachineContainer(EntityPlayer player, ScreenSpec spec, @Nullable MachineTile machine) {
        this.spec = spec;
        this.player = player;
        this.machine = machine;
        this.panel = machine == null ? null : spec.panel().apply(machine.machine());
        for (ScreenSpec.Slots block : spec.slots())
            for (int i = 0; i < block.columns() * block.rows(); i++)
                addSlotToContainer(new MachineSlot(block, i, panel));
        own = inventorySlots.size();
        for (int i = 0; i < 36; i++)
            addSlotToContainer(new Slot(player.inventory, i < 27 ? i + 9 : i - 27, spec.playerLeft() + i % 9 * 18, spec.playerTop() + (i < 27 ? i / 9 * 18 : 58)));
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        if (machine == null)
            return true;
        Pos at = machine.pos();
        return !machine.isInvalid() && player.getDistanceSq(at.x() + 0.5, at.y() + 0.5, at.z() + 0.5) <= 64;
    }

    /**
     * The player's computer works out for itself what a click does, and these versions tell it nothing more. But here a pattern goes to the end of
     * all, and a shift-click is the server's alone: so it gets everything anew after a click that touches our slots.
     */
    //? if >=1.8 {
    @Override
    public ItemStack slotClick(int slot, int button, ClickType type, EntityPlayer player) {
        ItemStack out = super.slotClick(slot, button, type, player);
        if (type != ClickType.PICKUP || slot >= 0 && slot < own)
            tellAll();
        return out;
    }
    //?} else {
    /*@Override
    public ItemStack slotClick(int slot, int button, int type, EntityPlayer player) {
        ItemStack out = super.slotClick(slot, button, type, player);
        if (type != 0 || slot >= 0 && slot < own)
            tellAll();
        return out;
    }
    *///?}

    private void tellAll() {
        if (panel != null && player instanceof EntityPlayerMP to && !(player instanceof GuiFakePlayer))
            to.sendContainerToPlayer(this);
    }

    /** What moves is worked out on the server alone. */
    @Override
    public @Nullable ItemStack transferStackInSlot(EntityPlayer player, int index) {
        Slot slot = (Slot) inventorySlots.get(index);
        if (panel == null || !slot.getHasStack())
            return Stacks.EMPTY;
        ItemStack stack = slot.getStack().copy();
        int before = Stacks.count(stack);
        if (index >= own) {
            int left = before - panel.quickMove(Stacks.key(stack), before);
            slot.putStack(left <= 0 ? Stacks.EMPTY : Stacks.withCount(stack, left));
        } else {
            mergeItemStack(stack, own, inventorySlots.size(), true);
            slot.decrStackSize(before - Stacks.count(stack));
        }
        return Stacks.EMPTY;
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (panel == null || !(player instanceof EntityPlayerMP to))
            return;
        Data now = new Data();
        panel.show(now);
        if (!now.equals(shown)) {
            shown = now;
            LegacyScreens.show(to, windowId, now);
        }
    }

    @Override
    public void act(EntityPlayerMP from, String what, int value) {
        if (panel != null && canInteractWith(from))
            panel.act(new LegacyPlayer(from), what, value);
    }
}
