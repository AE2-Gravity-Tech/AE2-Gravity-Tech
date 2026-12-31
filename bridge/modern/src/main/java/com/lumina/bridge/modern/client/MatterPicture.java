package com.lumina.bridge.modern.client;

import appeng.api.stacks.AEItemKey;
import com.lumina.bridge.modern.Matter;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.util.List;

//? if >=26.1 {
/*import appeng.client.api.AEKeyRenderer;
import appeng.client.api.AEKeyRendering;
import appeng.client.renderer.keytypes.ItemKeyRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeCollector;
*///?} else {
import appeng.api.client.AEKeyRenderHandler;
import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEKeyType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
//?}

/** Draws {@link Matter} as AE2 draws the item it stands for. */
//? if >=26.1 {
/*record MatterPicture<S>(AEKeyRenderer<? super AEItemKey, S> items) implements AEKeyRenderer<Matter, S> {
    static void start() {
        for (Matter.Kind kind : Matter.Kind.all())
            AEKeyRendering.register(kind, Matter.class, new MatterPicture<>(new ItemKeyRenderer()));
    }

    @Override
    public void drawInGui(Minecraft mc, GuiGraphicsExtractor graphics, int x, int y, Matter matter) {
        items.drawInGui(mc, graphics, x, y, matter.picture());
    }

    @Override
    public Class<S> stateClass() {
        return items.stateClass();
    }

    @Override
    public S createState() {
        return items.createState();
    }

    @Override
    public void extract(S state, Matter matter, Level level, int seed) {
        items.extract(state, matter.picture(), level, seed);
    }

    @Override
    public void submit(PoseStack pose, S state, SubmitNodeCollector to, int light) {
        items.submit(pose, state, to, light);
    }

    @Override
    public List<Component> getTooltip(Matter matter) {
        return List.of(matter.getDisplayName());
    }
}
*///?} else {
final class MatterPicture implements AEKeyRenderHandler<Matter> {
    static void start() {
        for (Matter.Kind kind : Matter.Kind.all())
            AEKeyRendering.register(kind, Matter.class, new MatterPicture());
    }

    @SuppressWarnings("unchecked")
    private static AEKeyRenderHandler<AEItemKey> items() {
        return (AEKeyRenderHandler<AEItemKey>) AEKeyRendering.getOrThrow(AEKeyType.items());
    }

    @Override
    public void drawInGui(Minecraft mc, GuiGraphics graphics, int x, int y, Matter matter) {
        items().drawInGui(mc, graphics, x, y, matter.picture());
    }

    @Override
    public void drawOnBlockFace(PoseStack pose, MultiBufferSource buffers, Matter matter, float scale, int light, Level level) {
        items().drawOnBlockFace(pose, buffers, matter.picture(), scale, light, level);
    }

    @Override
    public Component getDisplayName(Matter matter) {
        return matter.getDisplayName();
    }

    @Override
    public List<Component> getTooltip(Matter matter) {
        return List.of(matter.getDisplayName());
    }
}
//?}
