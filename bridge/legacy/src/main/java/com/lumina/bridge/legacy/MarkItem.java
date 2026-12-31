package com.lumina.bridge.legacy;

import java.util.List;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.key.Key;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
//? if >=1.8 {
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.util.text.translation.I18n;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
//?} else {
/*import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.util.StatCollector;
*///?}
import org.jetbrains.annotations.Nullable;

/** An item that only stands for another thing: {@link com.lumina.bridge.content.ItemSpec#drawnAs}. */
final class MarkItem extends Item {
    private static final String ORIGIN = "origin";
    static final java.util.List<MarkItem> ALL = new java.util.ArrayList<>();
    final String drawnAs;

    MarkItem(String drawnAs) {
        this.drawnAs = drawnAs;
        ALL.add(this);
    }

    ItemStack of(Key origin) {
        ItemStack stack = new ItemStack(this);
        stack.setTagCompound(Nbt.toNbt(new Data().put(ORIGIN, LegacyItems.INSTANCE.write(origin))));
        return stack;
    }

    /** Null when it does not say. */
    static @Nullable Key origin(ItemStack mark) {
        Data data = mark.getTagCompound() == null ? new Data() : Nbt.fromNbt(mark.getTagCompound());
        return data.contains(ORIGIN) ? LegacyItems.INSTANCE.read(data.getData(ORIGIN)) : null;
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        Key origin = origin(stack);
        return origin == null ? super.getItemStackDisplayName(stack) : origin.displayName();
    }

    private String own() {
        //? if >=1.8 {
        return "\u00a77" + I18n.translateToLocal(getTranslationKey() + ".tooltip");
        //?} else {
        /*return "\u00a77" + StatCollector.translateToLocal(getUnlocalizedName() + ".tooltip");
        *///?}
    }

    @Override
    @SideOnly(Side.CLIENT)
    //? if >=1.8 {
    public void addInformation(ItemStack stack, World world, List<String> lines, ITooltipFlag flag) {
    //?} else {
    /*@SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer world, List lines, boolean flag) {
    *///?}
        Key origin = origin(stack);
        if (origin != null && origin.kind() == Key.Kind.ITEM) {
            ItemStack product = Stacks.of(origin, 1);
            product.getItem().addInformation(product, world, lines, flag);
        }
        lines.add(own());
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity by, int slot, boolean inHand) {
        if (world.isRemote || !(by instanceof EntityPlayer))
            return;
        //? if >=1.8 {
        stack.setCount(0);
        //?} else {
        /*((EntityPlayer) by).inventory.setInventorySlotContents(slot, null);
        *///?}
    }
}
