package com.lumina.ae2_gvt.client;

import java.util.HashSet;
import java.util.Set;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.structure.ControllerPlacing;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * While a controller is held, the cell it would go in and every one the structure reaches down below it are boxed, through the ground
 * as well: how high off the ground the controller belongs. A cell with a block in it already is red and filled.
 */
@Mod.EventBusSubscriber(modid = AE2GravityTech.MODID, value = Dist.CLIENT)
public final class ControllerHeightClient {
    private ControllerHeightClient() {
    }

    @SubscribeEvent
    public static void afterParticles(RenderLevelStageEvent event) {
        if (!LevelPass.isDue(event))
            return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null)
            return;
        for (InteractionHand hand : InteractionHand.values()) {
            int below = ControllerPlacing.layersBelow(mc.player.getItemInHand(hand));
            if (below < 0)
                continue;
            BlockPos controller = ControllerPlacing.context(mc.player, hand).getClickedPos();
            Set<BlockPos> cells = new HashSet<>(), taken = new HashSet<>();
            for (int i = 0; i <= below; i++) {
                BlockPos cell = controller.below(i);
                cells.add(cell);
                if (!mc.level.getBlockState(cell).canBeReplaced())
                    taken.add(cell);
            }
            LevelPass.run(event, () -> PortPlacesClient.drawBoxes(cells, taken, event.getCamera().getPosition()));
            return;
        }
    }
}
