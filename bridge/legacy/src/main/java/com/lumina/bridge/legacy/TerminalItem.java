package com.lumina.bridge.legacy;

import com.lumina.bridge.ModId;
import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;

import appeng.items.tools.powered.ToolWirelessTerminal;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
//? if >=1.8 {
import appeng.api.AEApi;
import appeng.core.localization.PlayerMessages;
import appeng.helpers.WirelessTerminalGuiObject;

import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
//?} else {
/*import appeng.items.contents.WirelessPatternTerminalGuiObject;
*///?}

/** A {@link TerminalSpec} to carry: AE2's wireless terminal, with the patterns' slots and what is remembered kept in it. */
public final class TerminalItem extends ToolWirelessTerminal {
    private final TerminalSpec spec;

    TerminalItem(TerminalSpec spec) {
        this.spec = spec;
    }

    @Override
    public boolean canHandle(ItemStack stack) {
        return !Stacks.isEmpty(stack) && stack.getItem() == this;
    }

    private static void show(EntityPlayerMP player, int slot) {
        player.openGui(LegacyEntry.self, LegacyScreens.CARRIED, player.getEntityWorld(), slot, 0, 0);
    }

    //? if >=1.8 {
    /** AE2 looks at the same things before it opens one of its own screens. */
    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!(player instanceof EntityPlayerMP who) || hand != EnumHand.MAIN_HAND)
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        String key = getEncryptionKey(stack);
        if (key.isEmpty())
            player.sendMessage(PlayerMessages.DeviceNotLinked.get());
        else if (AEApi.instance().registries().locatable().getLocatableBy(Long.parseLong(key)) == null)
            player.sendMessage(PlayerMessages.StationCanNotBeLocated.get());
        else if (!hasPower(player, 0.5, stack))
            player.sendMessage(PlayerMessages.DeviceNotPowered.get());
        else
            show(who, player.inventory.currentItem);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }
    //?} else {
    /*// AE2 has looked at its link, range and power
    @Override
    public void openGui(ItemStack stack, World world, EntityPlayer player, Object mode) {
        if (player instanceof EntityPlayerMP who)
            show(who, player.inventory.currentItem);
    }
    *///?}

    static Host host(EntityPlayer player, int slot) {
        ItemStack stack = slot < 0 || slot >= player.inventory.getSizeInventory() ? null : player.inventory.getStackInSlot(slot);
        return !Stacks.isEmpty(stack) && stack.getItem() instanceof TerminalItem item ? new Host(item, stack, player, slot) : null;
    }

    //? if >=1.8 {
    static final class Host extends WirelessTerminalGuiObject implements TerminalHost {
    //?} else {
    /*static final class Host extends WirelessPatternTerminalGuiObject implements TerminalHost {
    *///?}
        private static final String KEPT = ModId.ID;
        private final TerminalSpec spec;
        private final int slot;

        Host(TerminalItem item, ItemStack stack, EntityPlayer player, int slot) {
            //? if >=1.8 {
            super(item, stack, player, player.world, slot, 0, 0);
            //?} else {
            /*super(item, stack, player, player.worldObj, slot, 1, 0);       // 1: the smaller of AE2's two pattern terminals
            *///?}
            spec = item.spec;
            this.slot = slot;
        }

        @Override
        public TerminalSpec spec() {
            return spec;
        }

        @Override
        public Data kept() {
            NBTTagCompound tag = getItemStack().getTagCompound();
            return tag == null ? new Data() : Nbt.fromNbt(tag.getCompoundTag(KEPT));
        }

        @Override
        public void keep(Data data) {
            if (getItemStack().getTagCompound() == null)
                getItemStack().setTagCompound(new NBTTagCompound());
            getItemStack().getTagCompound().setTag(KEPT, Nbt.toNbt(data));
        }

        @Override
        public boolean isNear(EntityPlayer player) {
            ItemStack now = player.inventory.getStackInSlot(slot);
            return !player.isDead && !Stacks.isEmpty(now) && now.getItem() == getItemStack().getItem() && rangeCheck();
        }

        @Override
        public void show(EntityPlayerMP player) {
            TerminalItem.show(player, slot);
        }
        //? if <1.8 {

        /*@Override
        public boolean isCraftingRecipe() {
            return false;
        }

        @Override
        public void setCraftingRecipe(boolean crafting) {
        }
        *///?}
    }
}
