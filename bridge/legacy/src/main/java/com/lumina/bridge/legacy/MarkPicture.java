//? if <1.8 {
/*package com.lumina.bridge.legacy;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;

/^* Draws a mark as a block of the game. ^/
final class MarkPicture implements IItemRenderer {
    private final Block as;

    MarkPicture(Block as) {
        this.as = as;
    }

    @Override
    public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
        return true;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
        return true;
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
        ((RenderBlocks) data[0]).renderBlockAsItem(as, 0, 1);
    }
}
*///?}
