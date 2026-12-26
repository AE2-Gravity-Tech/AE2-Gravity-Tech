package com.lumina.ae2_gvt.integration;

import java.util.List;

import appeng.api.config.PowerUnit;
import appeng.api.integrations.igtooltip.ClientRegistration;
import appeng.api.integrations.igtooltip.CommonRegistration;
import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.TooltipProvider;
import appeng.api.stacks.GenericStack;
import appeng.util.ReadableNumberConverter;
import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.blockentities.EnergyPortBlockEntity;
import com.lumina.ae2_gvt.blockentities.FusionControllerBlockEntity;
import com.lumina.ae2_gvt.blockentities.PowerGeneratorBlockEntity;
import com.lumina.ae2_gvt.blocks.EnergyPortBlock;
import com.lumina.ae2_gvt.blocks.FusionController;
import com.lumina.ae2_gvt.blocks.GeneratorBlock;
import com.lumina.ae2_gvt.collider.GravitonColliderBlock;
import com.lumina.ae2_gvt.collider.GravitonColliderBlockEntity;
import com.lumina.ae2_gvt.elevator.SpaceElevatorBlock;
import com.lumina.ae2_gvt.elevator.SpaceElevatorBlockEntity;
import com.lumina.ae2_gvt.hole.GravityHoleBlock;
import com.lumina.ae2_gvt.hole.GravityHoleBlockEntity;
import com.lumina.ae2_gvt.structure.Work;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;

/**
 * What Jade, WTHIT and the like show of our generators, the fusion controller and the black and white holes besides what AE2 adds (the device state): the
 * FE a generator makes, the fusion controller's temperature and its FE, and what the multiblock machines are making. Loaded as a service (see META-INF/services), through AE2's own
 * tooltip registration, so it works with whichever of them is installed.
 */
public class GravityTechTooltips implements TooltipProvider {
    private static final ResourceLocation GENERATOR = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "generator");
    private static final ResourceLocation PORT = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "energy_port");
    private static final ResourceLocation FUSION = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "fusion");
    private static final ResourceLocation HOLE = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "gravity_hole");
    private static final ResourceLocation COLLIDER = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "graviton_collider");
    private static final ResourceLocation ELEVATOR = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "space_elevator");

    @Override
    public void registerCommon(CommonRegistration registration) {
        registration.addBlockEntityData(HOLE, GravityHoleBlockEntity.class, (player, be, tag) -> tag.putLong("nutrients", be.nutrients()));
        registration.addBlockEntityData(GENERATOR, PowerGeneratorBlockEntity.class, (player, be, tag) -> {
            tag.putLong("output", be.lastOutput());
            tag.putInt("burn", be.burnTicks());
        });
        registration.addBlockEntityData(PORT, EnergyPortBlockEntity.class, (player, be, tag) -> {
            var controller = be.getLevel() == null ? null : FusionControllerBlockEntity.controllerOf(be.getLevel(), be.getBlockPos());
            if (controller != null) {
                tag.putLong("out", controller.energyOut());
                tag.putLong("stored_out", controller.outFe());
                tag.putLong("in", controller.energyIn());
                tag.putLong("stored", controller.storedFe());
            }
        });
        registration.addBlockEntityData(FUSION, FusionControllerBlockEntity.class, (player, be, tag) -> {
            tag.putDouble("temperature", be.temperature());
            tag.putLong("in", be.energyIn());
            tag.putLong("out", be.energyOut());
            tag.putLong("stored", be.storedFe());
            tag.putLong("stored_out", be.outFe());
            tag.putBoolean("formed", be.getBlockState().getValue(FusionController.FORMED));
            tag.put("works", Work.write(be.works(), be.getLevel().registryAccess()));
        });
        registration.addBlockEntityData(COLLIDER, GravitonColliderBlockEntity.class, (player, be, tag) -> tag.put("works", Work.write(be.works(), be.getLevel().registryAccess())));
        registration.addBlockEntityData(ELEVATOR, SpaceElevatorBlockEntity.class, (player, be, tag) -> tag.put("works", Work.write(be.works(), be.getLevel().registryAccess())));
    }

    @Override
    public void registerClient(ClientRegistration registration) {
        registration.addBlockEntityBody(GravityHoleBlockEntity.class, GravityHoleBlock.class, HOLE, (be, context, tooltip) -> {
            var data = context.serverData();
            if (data.contains("nutrients"))
                tooltip.addLine(Component.translatable("ae2_gvt.tooltip.hole.nutrients", String.format("%,d", data.getLong("nutrients"))));
        });
        registration.addBlockEntityBody(PowerGeneratorBlockEntity.class, GeneratorBlock.class, GENERATOR, (be, context, tooltip) -> {
            var data = context.serverData();
            if (!data.contains("output"))
                return;
            tooltip.addLine(data.getLong("output") > 0
                    ? Component.translatable("ae2_gvt.tooltip.generator.output", String.format("%,d", (long)PowerUnit.FE.convertTo(PowerUnit.AE,data.getLong("output"))))
                    : Component.translatable("ae2_gvt.tooltip.generator.idle"));
        });
        registration.addBlockEntityBody(EnergyPortBlockEntity.class, EnergyPortBlock.class, PORT, (be, context, tooltip) -> {
            var data = context.serverData();
            if (!data.contains("out"))
                return;
            tooltip.addLine(Component.translatable("ae2_gvt.tooltip.fusion.out", compact(data.getLong("out")),
                    compact(data.getLong("stored_out"))));
            tooltip.addLine(Component.translatable("ae2_gvt.tooltip.fusion.in", compact(data.getLong("in")),
                    compact(data.getLong("stored"))));
        });
        registration.addBlockEntityBody(FusionControllerBlockEntity.class, FusionController.class, FUSION, (be, context, tooltip) -> {
            var data = context.serverData();
            if (!data.contains("temperature") || !data.getBoolean("formed"))
                return;
            tooltip.addLine(Component.translatable("ae2_gvt.tooltip.fusion.temperature", String.format("%,d", Math.round(data.getDouble("temperature")))));
            tooltip.addLine(Component.translatable("ae2_gvt.tooltip.fusion.in", compact(data.getLong("in")),
                    compact(data.getLong("stored"))));
            tooltip.addLine(Component.translatable("ae2_gvt.tooltip.fusion.out", compact(data.getLong("out")),
                    compact(data.getLong("stored_out"))));
            works(be, context, tooltip);
        });
        registration.addBlockEntityBody(GravitonColliderBlockEntity.class, GravitonColliderBlock.class, COLLIDER, GravityTechTooltips::works);
        registration.addBlockEntityBody(SpaceElevatorBlockEntity.class, SpaceElevatorBlock.class, ELEVATOR, GravityTechTooltips::works);
    }

    /** As on the fusion controller's screen. */
    private static String compact(long amount) {
        return amount < 10_000 ? Long.toString(amount) : ReadableNumberConverter.format(amount, 4);
    }

    /** What the machine is making; with Jade it comes with pictures ({@link com.lumina.ae2_gvt.integration.jade.GravityTechJade}). */
    private static void works(BlockEntity be, TooltipContext context, TooltipBuilder tooltip) {
        if (be.getLevel() == null || ModList.get().isLoaded("jade"))
            return;
        List<GenericStack> made = Work.read(context.serverData().getList("works", Tag.TAG_COMPOUND), be.getLevel().registryAccess());
        if (!made.isEmpty())
            tooltip.addLine(Work.TITLE);
        made.forEach(stack -> tooltip.addLine(Work.line(stack)));
    }
}
