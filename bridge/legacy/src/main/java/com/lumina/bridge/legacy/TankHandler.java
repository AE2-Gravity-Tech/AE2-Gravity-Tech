package com.lumina.bridge.legacy;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.FluidTanks;

import net.minecraftforge.fluids.FluidStack;
//? if >=1.8 {
import net.minecraftforge.fluids.capability.FluidTankProperties;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
//?} else {
/*import net.minecraftforge.fluids.FluidTankInfo;
*///?}

/** A machine's {@link FluidTanks} as pipes see them; for 1.7.10, where the block itself is asked, what it answers. */
//? if >=1.8 {
final class TankHandler implements IFluidHandler {
//?} else {
/*final class TankHandler {
*///?}
    private static final int LARGEST = 16_000;
    private final FluidTanks tanks;

    TankHandler(FluidTanks tanks) {
        this.tanks = tanks;
    }

    private static @Nullable FluidStack stack(@Nullable Key key, int amount) {
        return key == null || amount <= 0 ? null : key.handle(Keys.FluidHandle.class).toStack(amount);
    }

    //? if >=1.8 {
    @Override
    public IFluidTankProperties[] getTankProperties() {
        IFluidTankProperties[] out = new IFluidTankProperties[tanks.size()];
        for (int i = 0; i < out.length; i++)
            out[i] = new FluidTankProperties(stack(tanks.key(i), tanks.amount(i)), LARGEST);
        return out;
    }
    //?} else {
    /*FluidTankInfo[] info() {
        FluidTankInfo[] out = new FluidTankInfo[tanks.size()];
        for (int i = 0; i < out.length; i++)
            out[i] = new FluidTankInfo(stack(tanks.key(i), tanks.amount(i)), LARGEST);
        return out;
    }
    *///?}

    public int fill(@Nullable FluidStack stack, boolean really) {
        return stack == null || stack.amount <= 0 ? 0 : tanks.fill(Keys.of(stack), stack.amount, !really);
    }

    public @Nullable FluidStack drain(@Nullable FluidStack stack, boolean really) {
        return stack == null || stack.amount <= 0 ? null : stack(Keys.of(stack), tanks.drain(Keys.of(stack), stack.amount, !really));
    }

    public @Nullable FluidStack drain(int most, boolean really) {
        for (int i = 0; i < tanks.size(); i++) {
            Key key = tanks.key(i);
            if (key != null && tanks.amount(i) > 0)
                return stack(key, tanks.drain(key, most, !really));
        }
        return null;
    }
}
