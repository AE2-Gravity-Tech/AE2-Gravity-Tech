package com.lumina.bridge.modern.client;

import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.HeldBlock;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.modern.InAir;
import com.lumina.bridge.modern.ModernLooks;
import com.lumina.bridge.modern.ModernStructures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/** What the player's computer knows while a block is in the hand. */
record Held(ClientLevel level, LocalPlayer by, InteractionHand hand, String held) implements HeldBlock.Sight {
    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Held found = null;
        if (mc.level != null && mc.player != null && !mc.player.isSpectator())
            for (InteractionHand hand : InteractionHand.values()) {
                String held = InAir.held(mc.player.getItemInHand(hand));
                if (found == null && held != null)
                    found = new Held(mc.level, mc.player, hand, held);
            }
        HeldBlock.Line.tick(found);
        if (mc.player != null)
            com.lumina.bridge.recipe.Gather.clientTick(com.lumina.bridge.modern.ScreenSide::ask, com.lumina.bridge.modern.ScreenSide.items()::write);
    }

    @Override
    public Pos goesTo() {
        return Positions.of(InAir.context(by, hand).getClickedPos());
    }

    @Override
    public @Nullable Pos aimed() {
        return Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? Positions.of(hit.getBlockPos()) : null;
    }

    @Override
    public Pos player() {
        return Positions.of(by.blockPosition());
    }

    @Override
    public Structures.@Nullable Block at(Pos pos) {
        BlockPos at = Positions.toMc(pos);
        return level.isLoaded(at) ? ModernStructures.seen(level.getBlockState(at)) : null;
    }

    @Override
    public boolean isFree(Pos pos) {
        return level.getBlockState(Positions.toMc(pos)).canBeReplaced();
    }

    @Override
    public Collection<Pos> machines() {
        return ModernLooks.seen(level);
    }
}
