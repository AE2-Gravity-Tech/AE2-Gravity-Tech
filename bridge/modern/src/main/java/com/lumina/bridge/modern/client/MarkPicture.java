//? if <26.1 {
package com.lumina.bridge.modern.client;

import com.lumina.bridge.modern.MarkItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
//? if >=1.21 {
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
//?} else {
/*import net.minecraftforge.client.extensions.common.IClientItemExtensions;
*///?}

/** Draws a mark as a block the game draws by code, a chest: its own drawing, asked for that block. Newer versions do so by the item's file. */
public final class MarkPicture {
    private MarkPicture() {
    }

    /** @param mark may not be finished yet: it is looked at only once something is drawn */
    public static IClientItemExtensions of(MarkItem mark) {
        return new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer picture;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (picture == null)        // the game is not ready when it asks for this object
                    picture = new Drawn(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(mark.drawnAs))));
                return picture;
            }
        };
    }

    private static final class Drawn extends BlockEntityWithoutLevelRenderer {
        private final ItemStack as;

        Drawn(ItemStack as) {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
            this.as = as;
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
            Minecraft.getInstance().getItemRenderer().getBlockEntityRenderer().renderByItem(as, context, pose, buffer, light, overlay);
        }
    }
}
//?}
