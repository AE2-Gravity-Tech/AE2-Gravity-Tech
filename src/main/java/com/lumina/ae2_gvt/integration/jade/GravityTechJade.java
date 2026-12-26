package com.lumina.ae2_gvt.integration.jade;

import java.util.List;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.blocks.FusionController;
import com.lumina.ae2_gvt.collider.GravitonColliderBlock;
import com.lumina.ae2_gvt.elevator.SpaceElevatorBlock;
import com.lumina.ae2_gvt.structure.Work;

import appeng.api.integrations.igtooltip.TooltipProvider;
import appeng.api.stacks.GenericStack;

import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;

/**
 * What the multiblock machines are making, each with its picture: AE2's own tooltips, which the rest goes through
 * ({@link com.lumina.ae2_gvt.integration.GravityTechTooltips}, also the source of the data here), have only text.
 */
@WailaPlugin
public class GravityTechJade implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Making.INSTANCE, FusionController.class);
        registration.registerBlockComponent(Making.INSTANCE, GravitonColliderBlock.class);
        registration.registerBlockComponent(Making.INSTANCE, SpaceElevatorBlock.class);
    }

    private enum Making implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "work");
        /** Below the temperature and the FE. */
        private static final int PRIORITY = TooltipProvider.DEFAULT_PRIORITY + 1;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            List<GenericStack> made = Work.read(accessor.getServerData().getList("works", Tag.TAG_COMPOUND), accessor.getLevel().registryAccess());
            if (made.isEmpty())
                return;
            tooltip.add(Work.TITLE);
            for (GenericStack stack : made) {
                tooltip.add(IElementHelper.get().smallItem(stack.what().wrapForDisplayOrFilter()));
                tooltip.append(Work.line(stack));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return ID;
        }

        /** No switch for it in Jade's settings. */
        @Override
        public boolean isRequired() {
            return true;
        }

        @Override
        public int getDefaultPriority() {
            return PRIORITY;
        }
    }
}
