package cofh.api.energy;

import net.minecraftforge.common.util.ForgeDirection;

/** Only for the compiler: our class loses it at run time when no mod brings it. */
public interface IEnergyConnection {
    boolean canConnectEnergy(ForgeDirection from);
}
