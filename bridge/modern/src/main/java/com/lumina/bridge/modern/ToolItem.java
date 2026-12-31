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
public final class ToolItem extends Item {
    private final Tool tool;

    /** Those whose picture points somewhere. */
    static final java.util.List<ToolItem> LINKED = new java.util.ArrayList<>();
    static final java.util.List<ToolItem> NEEDLES = new java.util.ArrayList<>();

    public static java.util.List<ToolItem> needles() {
        return NEEDLES;
    }

    ToolItem(Tool tool, Properties properties) {
        super(properties);
        this.tool = tool;
        if (tool.isNeedle())
            NEEDLES.add(this);
        if (tool.isLinked())
            LINKED.add(this);
    }

    private record Stack(ItemStack stack, Player by) implements Tool.Held {
        @Override
        public Data data() {
            return read(stack);
        }

        @Override
        public void remember(Data data) {
            write(stack, data);
        }

        @Override
        public boolean isLinked() {
            return WornItem.link(stack) != null;
        }

        @Override
        public com.lumina.bridge.network.@org.jetbrains.annotations.Nullable NetworkService service() {
            return WornItem.service(stack);
        }

        @Override
        public void useUp() {
            if (!by.getAbilities().instabuild)
                stack.shrink(1);
        }
    }

    /** The picture of one that points somewhere, for who holds it. On the player's computer. */
    public int picture(ItemStack stack, net.minecraft.world.entity.@org.jetbrains.annotations.Nullable Entity by) {
        net.minecraft.world.entity.Entity who = by != null ? by : com.lumina.bridge.modern.client.ClientEntry.player();
        if (who == null)
            return 0;
        //? if >=26.1 {
        /*String world = who.level().dimension().identifier().toString();
        *///?} else {
        String world = who.level().dimension().location().toString();
        //?}
        return com.lumina.bridge.look.Needle.picture(tool.pointsAt(read(stack), world), who.getX(), who.getZ(), who.getYRot());
    }

    /** What ours keep on a stack. */
    static Data read(ItemStack stack) {
        //? if >=1.21 {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new Data() : Nbt.fromNbt(data.copyTag());
        //?} else {
        /*return stack.getTag() == null ? new Data() : Nbt.fromNbt(stack.getTag());
        *///?}
    }

    static void write(ItemStack stack, Data data) {
        //? if >=1.21 {
        CustomData.set(DataComponents.CUSTOM_DATA, stack, Nbt.toNbt(data));
        //?} else {
        /*stack.setTag(data.size() == 0 ? null : Nbt.toNbt(data));
        *///?}
    }

    /** Who said that Ctrl is down, and when: the click comes right after. */
    private static final java.util.Map<java.util.UUID, Long> CTRL = new java.util.HashMap<>();
    private static final int SAME_CLICK_TICKS = 5, HELD_TICKS = 10;

    static void ctrl(ServerPlayer player) {
        CTRL.put(player.getUUID(), player.level().getGameTime());
    }

    private static boolean wasCtrl(ServerPlayer player) {
        Long at = CTRL.remove(player.getUUID());
        return at != null && Math.abs(player.level().getGameTime() - at) <= SAME_CLICK_TICKS;
    }

    /** The player's computer always says yes: the server is asked before the block is, and decides. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext on) {
        if (!(on.getPlayer() instanceof ServerPlayer player) || !(on.getLevel() instanceof ServerLevel level)) {
            if (com.lumina.bridge.modern.client.ClientEntry.isCtrlDown())
                ModernScreens.ctrl();
            return InteractionResult.SUCCESS;
        }
        boolean cable = level.getBlockEntity(on.getClickedPos()) instanceof appeng.api.parts.IPartHost;
        appeng.api.parts.SelectedPart hit = cable ? ((appeng.api.parts.IPartHost) level.getBlockEntity(on.getClickedPos())).selectPartWorld(on.getClickLocation()) : null;
        Tool.Click click = new Tool.Click(Positions.of(on.getClickedPos()), Positions.of(on.getClickedFace()), cable,
                hit == null || hit.part == null || hit.side == null ? null : Positions.of(hit.side), wasCtrl(player));
        return tool.usedOn(new ModernPlayer(player), new Stack(stack, player), Worlds.of(level), click) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    private void held(ItemStack stack, net.minecraft.world.entity.Entity by) {
        if (by instanceof ServerPlayer player && player.tickCount % HELD_TICKS == 0 && (player.getMainHandItem() == stack || player.getOffhandItem() == stack))
            tool.held(new ModernPlayer(player), new Stack(stack, player), Worlds.of((ServerLevel) player.level()), Positions.of(player.blockPosition()));
    }

    //? if >=26.1 {
    /*@Override
    public void inventoryTick(ItemStack stack, ServerLevel level, net.minecraft.world.entity.Entity by, net.minecraft.world.entity.@org.jetbrains.annotations.Nullable EquipmentSlot slot) {
        held(stack, by);
    }
    *///?} else {
    @Override
    public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity by, int slot, boolean selected) {
        held(stack, by);
    }
    //?}

    //? if >=26.1 {
    /*@Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer who)
            tool.usedInAir(new ModernPlayer(who), new Stack(player.getItemInHand(hand), player));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
                                java.util.function.Consumer<Component> lines, TooltipFlag flag) {
        tool.hint(read(stack)).forEach(line -> lines.accept(ModernPlayer.component(line)));
    }
    *///?} else {
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer who)
            tool.usedInAir(new ModernPlayer(who), new Stack(stack, player));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    //? if >=1.21 {
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
    //?} else {
    /*@Override
    public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> lines, TooltipFlag flag) {
    *///?}
        tool.hint(read(stack)).forEach(line -> lines.add(ModernPlayer.component(line)));
    }
    //?}
}
