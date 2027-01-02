package com.lumina.bridge.modern;

import appeng.api.stacks.AEItemKey;
import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.effect.Mark;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.ScreenSpec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

record ModernPlayer(ServerPlayer player) implements Player {
    @Override
    public UUID id() {
        return player.getUUID();
    }

    @Override
    public void tell(Text text) {
        player.sendSystemMessage(component(text));
    }

    @Override
    public boolean isCreative() {
        return player.isCreative();
    }

    private net.minecraft.server.level.ServerLevel level() {
        return (net.minecraft.server.level.ServerLevel) player.level();
    }

    @Override
    public boolean isHere(com.lumina.bridge.port.World world) {
        return !player.hasDisconnected() && !player.isRemoved() && Worlds.of(level()).equals(world);
    }

    @Override
    public com.lumina.bridge.Face looks() {
        return com.lumina.bridge.Positions.of(player.getDirection());
    }

    @Override
    public boolean build(com.lumina.bridge.Pos pos, com.lumina.bridge.content.Structures.Block block) {
        net.minecraft.core.BlockPos at = com.lumina.bridge.Positions.toMc(pos);
        if (!level().mayInteract(player, at))
            return false;
        //? if >=1.21 {
        var before = net.neoforged.neoforge.common.util.BlockSnapshot.create(level().dimension(), level(), at);
        //?} else {
        /*var before = net.minecraftforge.common.util.BlockSnapshot.create(level().dimension(), level(), at);
        *///?}
        if (!ModernStructures.INSTANCE.place(Worlds.of(level()), pos, block))
            return false;
        //? if >=1.21 {
        if (!net.neoforged.neoforge.event.EventHooks.onBlockPlace(player, before, net.minecraft.core.Direction.UP))
            return true;
        before.restore(net.minecraft.world.level.block.Block.UPDATE_ALL);
        //?} else {
        /*if (!net.minecraftforge.event.ForgeEventFactory.onBlockPlace(player, before, net.minecraft.core.Direction.UP))
            return true;
        before.restore(true, true);
        *///?}
        return false;
    }

    @Override
    public boolean mayTake(com.lumina.bridge.Pos pos) {
        net.minecraft.core.BlockPos at = com.lumina.bridge.Positions.toMc(pos);
        //? if >=1.21 {
        return level().mayInteract(player, at) && !net.neoforged.neoforge.common.CommonHooks.fireBlockBreak(level(), player.gameMode.getGameModeForPlayer(), player, at, level().getBlockState(at)).isCanceled();
        //?} else {
        /*return level().mayInteract(player, at) && net.minecraftforge.common.ForgeHooks.onBlockBreakEvent(level(), player.gameMode.getGameModeForPlayer(), player, at) >= 0;
        *///?}
    }

    @Override
    public void show(com.lumina.bridge.Pos at, com.lumina.bridge.data.Data what) {
        ModernScreens.send(player, new ModernLooks.Told(at, new com.lumina.bridge.data.Data().put(ModernLooks.SCENE, what)));
    }

    @Override
    public String world() {
        return Worlds.of((net.minecraft.server.level.ServerLevel) player.level()).name();
    }

    @Override
    public void hint(Text text) {
        hint(component(text));
    }

    void hint(Component text) {
        //? if >=26.1 {
        /*player.sendOverlayMessage(text);
        *///?} else {
        player.displayClientMessage(text, true);
        //?}
    }

    @Override
    public @Nullable Key inHand() {
        ItemStack stack = player.getMainHandItem();
        return stack.isEmpty() ? null : Keys.of(AEItemKey.of(stack));
    }

    @Override
    public @Nullable Key holding() {
        ItemStack stack = player.containerMenu.getCarried();
        return stack.isEmpty() ? null : Keys.of(AEItemKey.of(stack));
    }

    @Override
    public int holdingCount() {
        return player.containerMenu.getCarried().getCount();
    }

    @Override
    public void hold(Key key, int count) {
        player.containerMenu.setCarried(key.handle(AEItemKey.class).toStack(count));
    }

    @Override
    public void letGo(int count) {
        ItemStack held = player.containerMenu.getCarried().copy();
        held.shrink(count);
        player.containerMenu.setCarried(held);
    }

    @Override
    public int store(Key key, int count) {
        ItemStack stack = key.handle(AEItemKey.class).toStack(count);
        player.getInventory().add(stack);
        return count - stack.getCount();
    }

    @Override
    public int fetch(Key key, int count) {
        int got = 0;
        for (int i = 0; i < 36 && got < count; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty() || !Keys.of(AEItemKey.of(stack)).equals(key))
                continue;
            int n = Math.min(count - got, stack.getCount());
            player.getInventory().removeItem(i, n);
            got += n;
        }
        return got;
    }

    @Override
    public NetworkPattern.@Nullable Stack holdingInside() {
        GenericStack in = ContainerItemStrategies.getContainedStack(player.containerMenu.getCarried());
        return in == null ? null : new NetworkPattern.Stack(Keys.of(in.what()), in.amount());
    }

    @Override
    public void mark(String name, List<Mark> marks, int ticks) {
        ModernScreens.mark(player, name, marks, ticks);
    }

    @Override
    public void beside(com.lumina.bridge.data.Data data) {
        ModernScreens.beside(player, data);
    }

    @Override
    public com.lumina.bridge.Pos at() {
        return com.lumina.bridge.Positions.of(player.blockPosition());
    }

    @Override
    public boolean isSneaking() {
        return player.isShiftKeyDown();
    }

    @Override
    public void open(ScreenSpec screen, Site machine) {
        ModernScreens.open(player, screen, (Standing) machine);
    }

    @Override
    public void open(PageSpec page, Site machine) {
        if (player instanceof GuiFakePlayer)
            return;
        player.closeContainer();
        Standing at = (Standing) machine;
        PageLine.open(this, page, machine, () -> !player.hasDisconnected() && at.isNear(player), ModernScreens.toPlayer(player));
    }

    @Override
    public void open(PageSpec page, com.lumina.bridge.screen.Desk desk) {
        if (player instanceof GuiFakePlayer)
            return;
        player.closeContainer();
        PageLine.open(this, page, desk, () -> !player.hasDisconnected() && player.isAlive(), ModernScreens.toPlayer(player));
    }

    static Component component(Text text) {
        return Component.translatable(text.key(), text.with().stream()
                .map(o -> o instanceof Text t ? component(t) : o instanceof Key k ? k.handle(AEKey.class).getDisplayName() : String.valueOf(o)).toArray());
    }
}
