package com.lumina.bridge.modern;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.core.AEConfig;
import appeng.helpers.IPatternTerminalLogicHost;
import appeng.helpers.WirelessTerminalMenuHost;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.ISubMenu;
import appeng.parts.encoding.PatternEncodingLogic;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
//? if >=1.21 {
import appeng.menu.locator.ItemMenuHostLocator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;
//?} else {
/*import appeng.core.localization.PlayerMessages;
import net.minecraft.core.BlockPos;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/** A {@link TerminalSpec} to carry: AE2's wireless terminal with the patterns' slots and what is remembered kept in it. */
public final class TerminalItem extends WirelessTerminalItem {
    private static final String KEPT = ModId.ID, PATTERNS = "patterns", REST = "kept";
    private final TerminalSpec spec;

    TerminalItem(TerminalSpec spec, Properties properties) {
        super(() -> AEConfig.instance().getWirelessTerminalBattery().getAsDouble(), properties);
        this.spec = spec;
    }

    @Override
    public MenuType<?> getMenuType() {
        return Terminals.menu;
    }

    //? if >=1.21 {
    @Override
    public WirelessTerminalMenuHost<?> getMenuHost(Player player, ItemMenuHostLocator locator, @Nullable BlockHitResult hit) {
        return new Host(this, player, locator, (p, menu) -> openFromInventory(p, locator, true));
    }
    //?} else {
    /*@Override
    public Host getMenuHost(Player player, int slot, ItemStack stack, @Nullable BlockPos pos) {
        return new Host(spec, player, slot, stack, (p, menu) -> openFromInventory(p, slot, true));
    }
    *///?}

    /** Reads the patterns' slots out of one, and returns what else it remembers. */
    static Data load(ItemStack stack, PatternEncodingLogic logic, Player player) {
        //? if >=1.21 {
        CompoundTag saved = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        //?} else {
        /*CompoundTag saved = stack.getTag() == null ? new CompoundTag() : stack.getTag();
        *///?}
        Data kept;
        //? if >=26.1 {
        /*CompoundTag own = saved.getCompoundOrEmpty(KEPT);
        logic.readFromNBT(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, player.registryAccess(), own.getCompoundOrEmpty(PATTERNS)));
        kept = Nbt.fromNbt(own.getCompoundOrEmpty(REST));
        *///?} else {
        CompoundTag own = saved.getCompound(KEPT);
        //? if >=1.21 {
        logic.readFromNBT(own.getCompound(PATTERNS), player.registryAccess());
        //?} else {
        /*logic.readFromNBT(own.getCompound(PATTERNS));
        *///?}
        kept = Nbt.fromNbt(own.getCompound(REST));
        //?}
        return kept;
    }

    static void save(ItemStack stack, PatternEncodingLogic logic, Data kept, Player player) {
        CompoundTag own = new CompoundTag();
        //? if >=26.1 {
        /*var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, player.registryAccess());
        logic.writeToNBT(out);
        CompoundTag patterns = out.buildResult();
        *///?} else {
        CompoundTag patterns = new CompoundTag();
        //? if >=1.21 {
        logic.writeToNBT(patterns, player.registryAccess());
        //?} else {
        /*logic.writeToNBT(patterns);
        *///?}
        //?}
        own.put(PATTERNS, patterns);
        own.put(REST, Nbt.toNbt(kept));
        //? if >=1.21 {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(KEPT, own));
        //?} else {
        /*stack.getOrCreateTag().put(KEPT, own);
        *///?}
    }

    //? if >=1.21 {
    static final class Host extends WirelessTerminalMenuHost<TerminalItem> implements TerminalHost, IPatternTerminalLogicHost {
    //?} else {
    /*static final class Host extends WirelessTerminalMenuHost implements TerminalHost, IPatternTerminalLogicHost {
    *///?}
        private final TerminalSpec spec;
        private final PatternEncodingLogic logic = new PatternEncodingLogic(this);
        private Data kept;
        private boolean loading = true;

        //? if >=1.21 {
        Host(TerminalItem item, Player player, ItemMenuHostLocator locator, BiConsumer<Player, ISubMenu> back) {
            super(item, player, locator, back);
            spec = item.spec;
        //?} else {
        /*Host(TerminalSpec spec, Player player, int slot, ItemStack stack, BiConsumer<Player, ISubMenu> back) {
            super(player, slot, stack, back);
            this.spec = spec;
        *///?}
            kept = load(getItemStack(), logic, player);
            loading = false;
        }

        /** The server's is the one that counts. */
        @Override
        public void markForSave() {
            if (loading || isClientSide())
                return;
            save(getItemStack(), logic, kept, getPlayer());
        }

        @Override
        public TerminalSpec spec() {
            return spec;
        }

        @Override
        public Data kept() {
            return kept;
        }

        @Override
        public void keep(Data data) {
            kept = data;
            markForSave();
        }

        /** AE2's writes without a network, and takes its blank patterns from one. */
        @Override
        public @Nullable Component cutOff() {
            //? if >=1.21 {
            return getLinkStatus().connected() ? null : getLinkStatus().statusDescription();
            //?} else {
            /*return getActionableNode() == null ? PlayerMessages.DeviceNotLinked.text() : rangeCheck() ? null : PlayerMessages.OutOfRange.text();
            *///?}
        }

        @Override
        public boolean isNear(Player player) {
            return getItemStack().getItem() instanceof TerminalItem && cutOff() == null;
        }

        /** A creative player's needs no power to be opened, so it takes none for what it moves either. */
        @Override
        public double extractAEPower(double amount, Actionable mode, PowerMultiplier multiplier) {
            return getPlayer().isCreative() ? amount : super.extractAEPower(amount, mode, multiplier);
        }

        @Override
        public PatternEncodingLogic getLogic() {
            return logic;
        }

        @Override
        public Level getLevel() {
            return getPlayer().level();
        }
    }
}
