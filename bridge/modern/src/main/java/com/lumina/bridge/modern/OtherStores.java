package com.lumina.bridge.modern;

import appeng.api.behaviors.ExternalStorageStrategy;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.parts.automation.StackWorldBehaviors;
import com.lumina.bridge.Positions;
import com.lumina.bridge.port.Energy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** How AE2's storage buses, and the engine with them, reach what a block holds that is neither item nor fluid. */
final class OtherStores {
    private OtherStores() {
    }

    /** What a machine takes from cables is the FE in the network. Before other mods ask. */
    static void start() {
        for (Matter matter : Matter.all())
            if (matter.isEnergy() && matter.key() == matter)
                StackWorldBehaviors.registerExternalStorageStrategy(matter.getType(), (level, pos, side) -> new Machine(matter, level, pos, side));
    }

    /** Once every mod has said how its own kinds are reached: the others through the machine's own store of anything, where it has one. */
    static void fillUp() {
        for (AEKeyType type : AEKeyTypes.getAll())
            if (type != AEKeyType.items() && type != AEKeyType.fluids())
                try {
                    StackWorldBehaviors.registerExternalStorageStrategy(type, Generic::new);
                } catch (IllegalArgumentException known) {
                    // it has a way already, and AE2 takes only one
                }
    }

    private record Generic(ServerLevel level, BlockPos pos, Direction side) implements ExternalStorageStrategy {
        @Override
        public @Nullable MEStorage createWrapper(boolean extractableOnly, Runnable callback) {
            if (extractableOnly)
                return null;
            //? if >=1.21 {
            return level.getCapability(appeng.api.AECapabilities.GENERIC_INTERNAL_INV, pos, side) instanceof MEStorage storage ? storage : null;
            //?} else {
            /*var entity = level.getBlockEntity(pos);
            return entity != null && entity.getCapability(appeng.capabilities.Capabilities.GENERIC_INTERNAL_INV, side).orElse(null) instanceof MEStorage storage ? storage : null;
            *///?}
        }
    }

    private record Machine(Matter what, ServerLevel level, BlockPos pos, Direction side) implements ExternalStorageStrategy {
        @Override
        public @Nullable MEStorage createWrapper(boolean extractableOnly, Runnable callback) {
            Energy energy = Worlds.of(level).storage().energy(Positions.of(pos), Positions.of(side));
            return energy == null ? null : new Fe(what, energy, extractableOnly);
        }
    }

    private record Fe(Matter what, Energy energy, boolean extractableOnly) implements MEStorage {
        @Override
        public long insert(AEKey key, long amount, Actionable mode, IActionSource source) {
            return key != what || !energy.takes() ? 0 : energy.insert(amount, mode == Actionable.SIMULATE);
        }

        @Override
        public long extract(AEKey key, long amount, Actionable mode, IActionSource source) {
            return key != what || !energy.gives() ? 0 : energy.extract(amount, mode == Actionable.SIMULATE);
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            if ((!extractableOnly || energy.gives()) && energy.stored() > 0)
                out.add(what, energy.stored());
        }

        @Override
        public Component getDescription() {
            return what.getDisplayName();
        }
    }
}
