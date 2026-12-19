package com.lumina.ae2_gvt.storage;

import appeng.api.behaviors.ExternalStorageStrategy;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.storage.MEStorage;
import appeng.capabilities.Capabilities;
import appeng.parts.automation.StackWorldBehaviors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * How a machine's inputs of a key type nobody else made a way into (AE2 Lightning Tech's lightning has none) are reached:
 * through the machine's generic internal inventory, when that is a storage (the gravity factory's inputs are). Only
 * for putting in; whatever a mod registered for its own key type is left as it is.
 */
public final class GenericInventoryStrategy {
    private GenericInventoryStrategy() {
    }

    /** After every mod registered its key types and strategies (load complete), so that only the missing ones are filled. */
    public static void registerMissing() {
        for (AEKeyType type : AEKeyTypes.getAll())
            if (type != AEKeyType.items() && type != AEKeyType.fluids()) {
                try {
                    StackWorldBehaviors.registerExternalStorageStrategy(type, Strategy::new);
                } catch (IllegalArgumentException alreadyThere) {
                    // AE2 refuses a second strategy for a type: the one its mod made stays
                }
            }
    }

    private record Strategy(ServerLevel level, BlockPos pos, Direction side) implements ExternalStorageStrategy {
        @Override
        public MEStorage createWrapper(boolean extractableOnly, Runnable callback) {
            var entity = extractableOnly ? null : level.getBlockEntity(pos);
            if (entity == null)
                return null;
            return entity.getCapability(Capabilities.GENERIC_INTERNAL_INV, side).orElse(null) instanceof MEStorage storage
                    ? storage : null;
        }
    }
}
