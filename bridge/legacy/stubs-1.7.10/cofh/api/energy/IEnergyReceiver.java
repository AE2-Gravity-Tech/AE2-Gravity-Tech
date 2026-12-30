package cofh.api.energy;

import net.minecraftforge.common.util.ForgeDirection;

/** Only for the compiler: our class loses it at run time when no mod brings it. */
public interface IEnergyReceiver extends IEnergyConnection {
    int receiveEnergy(ForgeDirection from, int maxReceive, boolean simulate);

    int getEnergyStored(ForgeDirection from);

    int getMaxEnergyStored(ForgeDirection from);
}
