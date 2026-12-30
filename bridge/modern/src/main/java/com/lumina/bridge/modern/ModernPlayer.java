package com.lumina.bridge.modern;

import appeng.api.stacks.AEKey;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.ScreenSpec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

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
        //? if >=26.1 {
        /*player.sendOverlayMessage(component(text));
        *///?} else {
        player.displayClientMessage(component(text), true);
        //?}
    }

    @Override
    public boolean isSneaking() {
        return player.isShiftKeyDown();
    }

    @Override
    public void open(ScreenSpec screen, Site machine) {
        ModernScreens.open(player, screen, (MachineEntity) machine);
    }

    static Component component(Text text) {
        return Component.translatable(text.key(), text.with().stream()
                .map(o -> o instanceof Text t ? component(t) : o instanceof Key k ? k.handle(AEKey.class).getDisplayName() : String.valueOf(o)).toArray());
    }
}
