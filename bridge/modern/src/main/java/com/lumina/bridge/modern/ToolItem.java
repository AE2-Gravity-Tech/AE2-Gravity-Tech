package com.lumina.bridge.modern;

import com.lumina.bridge.Positions;
import com.lumina.bridge.content.Tool;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
//? if >=1.21 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
//?}
//? if <26.1
import net.minecraft.world.InteractionResultHolder;

import java.util.List;

/** An item with a {@link Tool}. */
final class ToolItem extends Item {
    private final Tool tool;

    ToolItem(Tool tool, Properties properties) {
        super(properties);
        this.tool = tool;
    }

    private record Stack(ItemStack stack) implements Tool.Held {
        @Override
        public Data data() {
            //? if >=1.21 {
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            return data == null ? new Data() : Nbt.fromNbt(data.copyTag());
            //?} else {
            /*return stack.getTag() == null ? new Data() : Nbt.fromNbt(stack.getTag());
            *///?}
        }

        @Override
        public void remember(Data data) {
            //? if >=1.21 {
            CustomData.set(DataComponents.CUSTOM_DATA, stack, Nbt.toNbt(data));
            //?} else {
            /*stack.setTag(data.size() == 0 ? null : Nbt.toNbt(data));
            *///?}
        }
    }

    /** The player's computer always says yes: the server is asked before the block is, and decides. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext on) {
        if (!(on.getPlayer() instanceof ServerPlayer player) || !(on.getLevel() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;
        return tool.usedOn(new ModernPlayer(player), new Stack(stack), Worlds.of(level), Positions.of(on.getClickedPos()), Positions.of(on.getClickedFace()))
                ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    //? if >=26.1 {
    /*@Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer who)
            tool.usedInAir(new ModernPlayer(who), new Stack(player.getItemInHand(hand)));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
                                java.util.function.Consumer<Component> lines, TooltipFlag flag) {
        tool.hint(new Stack(stack).data()).forEach(line -> lines.accept(ModernPlayer.component(line)));
    }
    *///?} else {
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer who)
            tool.usedInAir(new ModernPlayer(who), new Stack(stack));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    //? if >=1.21 {
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
    //?} else {
    /*@Override
    public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> lines, TooltipFlag flag) {
    *///?}
        tool.hint(new Stack(stack).data()).forEach(line -> lines.add(ModernPlayer.component(line)));
    }
    //?}
}
