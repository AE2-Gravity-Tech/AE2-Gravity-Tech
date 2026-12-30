package com.lumina.bridge.legacy;

import com.lumina.bridge.content.TerminalSpec;

import appeng.api.AEApi;
import appeng.api.parts.IPartItem;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
//? if >=1.8 {
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
//?} else {
/*import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.util.IIcon;
*///?}

/** A {@link TerminalPart} in the hand. */
//? if >=1.8 {
final class TerminalPartItem extends Item implements IPartItem<TerminalPart> {
//?} else {
/*final class TerminalPartItem extends Item implements IPartItem {
*///?}
    private final TerminalSpec spec;

    TerminalPartItem(TerminalSpec spec) {
        this.spec = spec;
    }

    @Override
    public TerminalPart createPartFromItemStack(ItemStack stack) {
        return new TerminalPart(stack, spec);
    }

    //? if >=1.8 {
    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing side, float x, float y, float z) {
        return AEApi.instance().partHelper().placeBus(player.getHeldItem(hand), pos, side, player, hand, world);
    }
    //?} else {
    /*@Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float dx, float dy, float dz) {
        return AEApi.instance().partHelper().placeBus(stack, x, y, z, side, player, world);
    }

    // with the blocks' pictures, as AE2's parts
    @Override
    public int getSpriteNumber() {
        return 0;
    }

    @Override
    public void registerIcons(IIconRegister to) {
    }

    @Override
    public IIcon getIconFromDamage(int number) {
        return TerminalPart.SHADES[0];
    }
    *///?}
}
