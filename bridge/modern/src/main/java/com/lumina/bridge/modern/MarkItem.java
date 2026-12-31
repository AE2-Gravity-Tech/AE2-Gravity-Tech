package com.lumina.bridge.modern;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.lumina.bridge.data.Data;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** An item that only stands for another thing: {@link com.lumina.bridge.content.ItemSpec#drawnAs}. */
public final class MarkItem extends Item {
    private static final String ORIGIN = "origin";
    public static final List<MarkItem> ALL = new java.util.ArrayList<>();
    public final String drawnAs;

    MarkItem(String drawnAs, Properties properties) {
        super(properties);
        this.drawnAs = drawnAs;
    }

    ItemStack of(AEKey origin) {
        ItemStack stack = new ItemStack(this);
        ToolItem.write(stack, new Data().put(ORIGIN, ModernItems.tag(origin)));
        return stack;
    }

    /** Null when it does not say, or cannot now: names are asked for before there is a world, too. */
    static @Nullable AEKey origin(ItemStack mark) {
        Data data = ToolItem.read(mark);
        if (!data.contains(ORIGIN))
            return null;
        try {
            return ModernItems.key(data.getData(ORIGIN));
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        AEKey origin = origin(stack);
        return origin == null ? super.getName(stack) : origin.getDisplayName();
    }

    private Component own() {
        return Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY);
    }

    //? if >=26.1 {
    /*@Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
                                java.util.function.Consumer<Component> lines, TooltipFlag flag) {
        if (origin(stack) instanceof AEItemKey item)
            item.getItem().appendHoverText(item.toStack(1), context, display, lines, flag);
        lines.accept(own());
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity by, net.minecraft.world.entity.@Nullable EquipmentSlot slot) {
        if (by instanceof Player)
            stack.setCount(0);
    }
    *///?} else {
    //? if >=1.21 {
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
    //?} else {
    /*@Override
    public void appendHoverText(ItemStack stack, @Nullable Level context, List<Component> lines, TooltipFlag flag) {
    *///?}
        if (origin(stack) instanceof AEItemKey item)
            item.getItem().appendHoverText(item.toStack(1), context, lines, flag);
        lines.add(own());
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity by, int slot, boolean selected) {
        if (!level.isClientSide && by instanceof Player)
            stack.setCount(0);
    }
    //?}

    //? if <1.21 {
    /*@Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> to) {
        to.accept(com.lumina.bridge.modern.client.MarkPicture.of(this));
    }
    *///?}
}
