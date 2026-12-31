package com.lumina.bridge.modern.client;

import com.lumina.bridge.ModId;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.modern.MachineEntity;
import com.lumina.bridge.modern.ModernLooks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
//? if >=26.1 {
/*import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import org.jetbrains.annotations.Nullable;
*///?} else {
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
//?}
//? if >=26.4 {
/*import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
*///?} elif >=26.1 {
/*import net.neoforged.neoforge.client.event.EntityRenderersEvent;
*///?} elif >=1.21 {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
//?} else {
/*import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
*///?}

import java.util.function.Consumer;

/** {@link com.lumina.bridge.look.Stills}: nothing in the player's world, where the level's own effect draws them. */
//? if >=26.1 {
/*final class StillRenderer implements BlockEntityRenderer<MachineEntity, StillRenderer.Seen> {
*///?} else {
final class StillRenderer implements BlockEntityRenderer<MachineEntity> {
//?}
    /** Not the game's own: 26 has none. */
    private static final String WHITE = "textures/misc/white.png";
    private static final int BRIGHT = 240;
    private final Consumer<Brush> still;

    private StillRenderer(Consumer<Brush> still) {
        this.still = still;
    }

    static void start(IEventBus bus) {
        //? if >=26.4 {
        /*bus.addListener((RegisterEvent event) -> event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, to -> ModernLooks.stills().forEach((type, still) -> {
            BlockEntityRendererProvider<MachineEntity, Seen> made = context -> new StillRenderer(still);
            to.register(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), made);
        })));
        *///?} else {
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> ModernLooks.stills().forEach((type, still) -> event.registerBlockEntityRenderer(type, context -> new StillRenderer(still))));
        //?}
    }

    private static boolean isElsewhere(MachineEntity machine) {
        return machine.getLevel() != Minecraft.getInstance().level;
    }

    private void draw(PoseStack.Pose pose, VertexConsumer to) {
        still.accept((x, y, z, rgb, alpha, u, v, mode, value, nx, ny, nz) ->
                //? if >=1.21 {
                to.addVertex(pose, x, y, z).setColor(rgb >> 16 & 0xff, rgb >> 8 & 0xff, rgb & 0xff, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setUv2(BRIGHT, BRIGHT)
                        .setNormal(pose, nx, ny, nz));
                //?} else {
                /*to.vertex(pose.pose(), x, y, z).color(rgb >> 16 & 0xff, rgb >> 8 & 0xff, rgb & 0xff, alpha).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(BRIGHT, BRIGHT)
                        .normal(pose.normal(), nx, ny, nz).endVertex());
                *///?}
    }

    //? if >=26.1 {
    /*static final class Seen extends BlockEntityRenderState {
        private boolean on;
    }

    @Override
    public Seen createRenderState() {
        return new Seen();
    }

    @Override
    public void extractRenderState(MachineEntity machine, Seen seen, float partial, Vec3 eye, ModelFeatureRenderer.@Nullable CrumblingOverlay cracks) {
        BlockEntityRenderer.super.extractRenderState(machine, seen, partial, eye, cracks);
        seen.on = isElsewhere(machine);
    }

    @Override
    public void submit(Seen seen, PoseStack stack, SubmitNodeCollector to, CameraRenderState camera) {
        if (!seen.on)
            return;
        stack.pushPose();
        stack.translate(0.5, 0.5, 0.5);
        to.submitCustomGeometry(stack, RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(ModId.ID, WHITE)), this::draw);
        stack.popPose();
    }
    *///?} else {
    @Override
    public void render(MachineEntity machine, float partial, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
        if (!isElsewhere(machine))
            return;
        stack.pushPose();
        stack.translate(0.5, 0.5, 0.5);
        //? if >=1.21 {
        ResourceLocation white = ResourceLocation.fromNamespaceAndPath(ModId.ID, WHITE);
        //?} else {
        /*ResourceLocation white = new ResourceLocation(ModId.ID, WHITE);
        *///?}
        draw(stack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(white)));
        stack.popPose();
    }
    //?}
}
