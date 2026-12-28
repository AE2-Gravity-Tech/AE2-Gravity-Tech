package com.lumina.bridge.modern;

import appeng.api.stacks.AEKey;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

record ModernPlayer(ServerPlayer player) implements Player {
    @Override
    public UUID id() {
        return player.getUUID();
    }

    @Override
    public boolean isSneaking() {
        return player.isShiftKeyDown();
    }

    @Override
    public void tell(Text text) {
        player.sendSystemMessage(component(text));
    }

    static Component component(Text text) {
        return Component.translatable(text.key(), text.with().stream()
                .map(o -> o instanceof Text t ? component(t) : o instanceof Key k ? k.handle(AEKey.class).getDisplayName() : String.valueOf(o)).toArray());
    }
}
