package com.lumina.ae2_gvt.mixins;

import appeng.client.gui.me.common.StackSizeRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client only: a slot label longer than AE2's four characters (9.2E) is drawn smaller, about the slot's bottom right corner, so it stays readable. */
@Mixin(value = StackSizeRenderer.class, remap = false)
public abstract class StackSizeRendererMixin {
    private static final String DESCRIPTOR = "renderSizeLabel(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;FFLjava/lang/String;Z)V";
    private static final int FITS = 4;
    private static final float SLOT = 16;
    /** The label being drawn was scaled (rendering is on one thread, and labels are not nested). */
    private static boolean ae2_gvt$scaled;

    @Inject(method = DESCRIPTOR, at = @At("HEAD"))
    private static void ae2_gvt$shrinkLong(GuiGraphics graphics, Font font, float x, float y, String text, boolean largeFont, CallbackInfo ci) {
        ae2_gvt$scaled = text != null && text.length() > FITS;
        if (!ae2_gvt$scaled)
            return;
        float scale = Math.max(0.5f, (float) FITS / text.length());
        graphics.pose().pushPose();
        graphics.pose().translate(x + SLOT, y + SLOT, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.pose().translate(-(x + SLOT), -(y + SLOT), 0);
    }

    @Inject(method = DESCRIPTOR, at = @At("RETURN"))
    private static void ae2_gvt$restore(GuiGraphics graphics, Font font, float x, float y, String text, boolean largeFont, CallbackInfo ci) {
        if (ae2_gvt$scaled) {
            graphics.pose().popPose();
            ae2_gvt$scaled = false;
        }
    }
}
