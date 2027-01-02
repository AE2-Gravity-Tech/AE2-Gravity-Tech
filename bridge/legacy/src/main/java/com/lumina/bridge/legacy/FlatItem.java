//? if <1.8 {
/*package com.lumina.bridge.legacy;

import com.lumina.bridge.ModId;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.IIcon;

/^* The item of a crystal: a flat picture, the one its model has brought. The block itself has none to give, GTNHLib sees to that. ^/
public final class FlatItem extends ItemBlock {
    public FlatItem(Block block) {
        super(block);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamage(int number) {
        return Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(ModId.ID + ":block/" + ((SpecBlock) field_150939_a).spec.id());
    }
}
*///?}
