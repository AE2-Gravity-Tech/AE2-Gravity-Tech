package com.lumina.ae2_gvt.elevator;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A mining probe for the space elevator; its tooltip says what it is good for (the recipes, ae2_gvt:space_mining, decide). */
public class MiningProbeItem extends Item {
    private final String tooltip;

    public MiningProbeItem(Properties properties, String kind) {
        super(properties);
        this.tooltip = "tooltip.ae2_gvt.mining_probe." + kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(tooltip).withStyle(ChatFormatting.GRAY));
    }
}
