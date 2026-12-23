package com.maixr.ae2_gvt.lgate;

import com.lumina.ae2_gvt.items.Items;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Right-click with the gravity-wave detector in the other hand to install the L-Gate ruin finder. */
public final class LGateDetectorUpgradeItem extends Item {
    public static final String UPGRADE_KEY = "ae2_gvt_l_gate_upgrade";

    public LGateDetectorUpgradeItem(Properties properties) {
        super(properties);
    }

    public static boolean isUpgraded(ItemStack detector) {
        CustomData data = detector.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(UPGRADE_KEY);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack upgrade = player.getItemInHand(hand);
        ItemStack detector = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!detector.is(Items.GRAVITY_WAVE_DETECTOR.get())) {
            if (!level.isClientSide())
                player.displayClientMessage(Component.translatable("message.ae2_gvt.l_gate.upgrade_need_detector").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(upgrade);
        }
        if (isUpgraded(detector)) {
            if (!level.isClientSide())
                player.displayClientMessage(Component.translatable("message.ae2_gvt.l_gate.upgrade_already").withStyle(ChatFormatting.YELLOW), true);
            return InteractionResultHolder.fail(upgrade);
        }
        if (!level.isClientSide()) {
            CustomData.update(DataComponents.CUSTOM_DATA, detector, tag -> tag.putBoolean(UPGRADE_KEY, true));
            upgrade.shrink(1);
            player.displayClientMessage(Component.translatable("message.ae2_gvt.l_gate.upgrade_installed").withStyle(ChatFormatting.GREEN), true);
        }
        return InteractionResultHolder.success(upgrade);
    }
}
