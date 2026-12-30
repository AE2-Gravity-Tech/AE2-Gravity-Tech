package com.lumina.bridge.modern;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.ScreenSpec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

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
    public @Nullable Key holding() {
        ItemStack stack = player.containerMenu.getCarried();
        return stack.isEmpty() ? null : Keys.of(AEItemKey.of(stack));
    }

    @Override
    public boolean isSneaking() {
        return player.isShiftKeyDown();
    }

    @Override
    public void open(ScreenSpec screen, Site machine) {
        ModernScreens.open(player, screen, (MachineEntity) machine);
    }

    @Override
    public void open(PageSpec page, Site machine) {
        if (player instanceof GuiFakePlayer)
            return;
        player.closeContainer();
        MachineEntity at = (MachineEntity) machine;
        PageLine.open(this, page, machine, () -> !player.hasDisconnected() && !at.isRemoved() && at.getLevel() == player.level()
                && at.getBlockPos().distToCenterSqr(player.position()) <= 64, ModernScreens.toPlayer(player));
    }

    static Component component(Text text) {
        return Component.translatable(text.key(), text.with().stream()
                .map(o -> o instanceof Text t ? component(t) : o instanceof Key k ? k.handle(AEKey.class).getDisplayName() : String.valueOf(o)).toArray());
    }
}
