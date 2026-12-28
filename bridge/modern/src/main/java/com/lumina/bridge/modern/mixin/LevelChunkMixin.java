package com.lumina.bridge.modern.mixin;

import com.lumina.bridge.modern.ModernStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every change of a block in a loaded chunk goes through here: players, pistons, explosions, fluids and other mods alike. */
@Mixin(value = LevelChunk.class, remap = false)
public abstract class LevelChunkMixin {
    // at every return: some give null although the block did change. 1.20.1 has it by another name outside the development runs
    @Inject(method = {"setBlockState", "m_6978_"}, at = @At("RETURN"))
    //? if >=26.1 {
    /*private void lumina$changed(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
    *///?} else {
    private void lumina$changed(BlockPos pos, BlockState state, boolean moved, CallbackInfoReturnable<BlockState> cir) {
    //?}
        if (((LevelChunk) (Object) this).getLevel() instanceof ServerLevel level)
            ModernStructures.changed(level, pos, state);
    }
}
