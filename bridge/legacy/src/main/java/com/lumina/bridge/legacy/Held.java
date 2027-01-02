package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.HeldBlock;
import com.lumina.bridge.content.Structures;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
//? if >=1.8
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

/** What the player's computer knows while a block is in the hand. */
record Held(World world, EntityPlayer by, InAir.Aim aim, String held) implements HeldBlock.Sight {
    static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        //? if >=1.8 {
        EntityPlayer player = mc.player;
        World world = mc.world;
        String held = player == null ? null : InAir.held(player.getHeldItemMainhand());
        if (player != null && held == null)
            held = InAir.held(player.getHeldItemOffhand());
        //?} else {
        /*EntityPlayer player = mc.thePlayer;
        World world = mc.theWorld;
        String held = player == null ? null : InAir.held(player.getCurrentEquippedItem());
        *///?}
        HeldBlock.Line.tick(held == null || world == null ? null : new Held(world, player, InAir.aim(player), held));
        if (player != null)
            com.lumina.bridge.recipe.Gather.clientTick(LegacyScreens::ask, LegacyItems.INSTANCE::write);
    }

    @Override
    public Pos goesTo() {
        return aim.side() < 0 || InAir.isFree(world, aim.at()) ? aim.at() : aim.at().relative(Face.values()[aim.side()], 1);
    }

    @Override
    public @Nullable Pos aimed() {
        return aim.side() < 0 ? null : aim.at();
    }

    @Override
    public Pos player() {
        //? if >=1.8 {
        return Pos.of((int) Math.floor(by.posX), (int) Math.floor(by.posY), (int) Math.floor(by.posZ));
        //?} else {
        /*return Pos.of((int) Math.floor(by.posX), (int) Math.floor(by.boundingBox.minY), (int) Math.floor(by.posZ));
        *///?}
    }

    @Override
    public Structures.@Nullable Block at(Pos pos) {
        if (pos.y() < 0 || pos.y() >= world.getHeight())
            return null;
        //? if >=1.8 {
        return LegacyStructures.seen(world.getBlockState(new BlockPos(pos.x(), pos.y(), pos.z())));
        //?} else {
        /*return LegacyStructures.seen(world.getBlock(pos.x(), pos.y(), pos.z()), world.getBlockMetadata(pos.x(), pos.y(), pos.z()));
        *///?}
    }

    @Override
    public boolean isFree(Pos pos) {
        return InAir.isFree(world, pos);
    }

    @Override
    public Collection<Pos> machines() {
        List<Pos> out = new ArrayList<>();
        for (Object each : world.loadedTileEntityList)
            if (each instanceof MachineTile tile && !tile.isInvalid())
                out.add(tile.pos());
        return out;
    }
}
