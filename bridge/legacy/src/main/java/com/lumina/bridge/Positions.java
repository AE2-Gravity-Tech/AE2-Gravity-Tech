package com.lumina.bridge;

//? if >=1.8 {
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
//?} else {
/*import net.minecraftforge.common.util.ForgeDirection;
*///?}
import net.minecraft.world.World;

/** The older versions' side of {@link Pos} and {@link Face}. A dimension has a number there: {@link Place} gets that as text. */
public final class Positions {
    private Positions() {
    }

    //? if >=1.8 {
    // not BlockPos.toLong: these versions pack it in another order
    public static Pos of(BlockPos pos) {
        return Pos.of(pos.getX(), pos.getY(), pos.getZ());
    }

    public static BlockPos toMc(Pos pos) {
        return new BlockPos(pos.x(), pos.y(), pos.z());
    }

    public static Face of(EnumFacing d) {
        return Face.values()[d.ordinal()];
    }

    public static EnumFacing toMc(Face f) {
        return EnumFacing.values()[f.ordinal()];
    }
    //?} else {
    /*public static Face of(ForgeDirection d) {
        return Face.values()[d.ordinal()];
    }

    public static ForgeDirection toMc(Face f) {
        return ForgeDirection.values()[f.ordinal()];
    }
    *///?}

    public static Place place(World world, Pos pos) {
        //? if >=1.8 {
        return new Place(com.lumina.bridge.legacy.LegacyLand.name(world.provider.getDimension()), pos);
        //?} else {
        /*return new Place(com.lumina.bridge.legacy.LegacyLand.name(world.provider.dimensionId), pos);
        *///?}
    }
}
