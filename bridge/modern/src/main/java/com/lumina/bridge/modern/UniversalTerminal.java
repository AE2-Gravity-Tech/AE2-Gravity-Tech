package com.lumina.bridge.modern;

//? if <26.1 {
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.core.localization.PlayerMessages;
import appeng.helpers.IPatternTerminalLogicHost;
import appeng.menu.ISubMenu;
import appeng.menu.SlotSemantic;
import appeng.menu.slot.RestrictedInputSlot;
import appeng.parts.encoding.PatternEncodingLogic;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.data.Data;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
//? if >=1.21 {
import appeng.menu.locator.ItemMenuHostLocator;
import de.mari_023.ae2wtlib.api.gui.AE2wtlibSlotSemantics;
import de.mari_023.ae2wtlib.api.gui.Icon;
import de.mari_023.ae2wtlib.api.registration.AddTerminalEvent;
import de.mari_023.ae2wtlib.api.terminal.ItemWT;
import de.mari_023.ae2wtlib.api.terminal.ItemWUT;
import de.mari_023.ae2wtlib.api.terminal.WTMenuHost;
//?} else {
/*import appeng.menu.locator.MenuLocator;
import de.mari_023.ae2wtlib.AE2wtlibSlotSemantics;
import de.mari_023.ae2wtlib.terminal.ItemWT;
import de.mari_023.ae2wtlib.terminal.WTMenuHost;
import de.mari_023.ae2wtlib.wut.WUTHandler;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/**
 * A {@link TerminalSpec} to carry where AE2 Wireless Terminals is there: made as one of that mod's own, so it takes its cards and
 * goes into its universal terminal. Only {@link Terminals} asks for this class, and only then; it must not take it for more than
 * AE2's item, or Java looks for that mod's classes where there are none.
 */
public final class UniversalTerminal extends ItemWT {
    private static final String NAME = "twin_star_pattern";
    /** There is one; what is opened from a universal terminal has another item, which does not know it. */
    private static TerminalSpec spec;

    private UniversalTerminal() {
    }

    static appeng.items.tools.powered.WirelessTerminalItem make(TerminalSpec of) {
        spec = of;
        return new UniversalTerminal();
    }

    //? if >=1.21 {
    /** That mod asks while the registries are filled, for the menu too, before it is one of the game's. */
    static void start(java.util.function.Supplier<appeng.items.tools.powered.WirelessTerminalItem> item) {
        AddTerminalEvent.register(event -> event.builder(NAME, Host::new, Terminals.makeMenu(), (ItemWT) item.get(), Icon.PATTERN_ENCODING)
                .translationKey("item." + ModId.ID + "." + spec.id()).upgradeCount(4).addTerminal());
    }

    @Override
    public MenuType<?> getMenuType(ItemMenuHostLocator locator, Player player) {
        return Terminals.menu;
    }

    @Override
    public boolean open(Player player, ItemMenuHostLocator locator, boolean back) {
        ItemStack stack = locator.locateItem(player);
        // a universal terminal already counts as this one: refused, it could neither be opened nor switched any more, so there it
        // opens without a network, as that mod's own do
        return (player.level().isClientSide() || stack.isEmpty() || stack.getItem() instanceof ItemWUT
                || isReady(player, stack, getMenuHost(player, locator, null) instanceof Host host ? host : null)) && super.open(player, locator, back);
    }
    //?} else {
    /*// once the item is there, and that mod's own are
    static void started(appeng.items.tools.powered.WirelessTerminalItem made) {
        ItemWT item = (ItemWT) made;
        WUTHandler.addTerminal(NAME, item::tryOpen, Host::new, Terminals.menu, item, "item." + ModId.ID + "." + spec.id());
    }

    @Override
    public MenuType<?> getMenuType() {
        return Terminals.menu;
    }

    @Override
    public MenuType<?> getMenuType(ItemStack stack) {
        return Terminals.menu;
    }

    @Override
    public boolean open(Player player, ItemStack stack, MenuLocator locator, boolean back) {
        return (player.level().isClientSide() || stack.isEmpty() || isReady(player, stack, getMenuHost(player, locator, stack) instanceof Host host ? host : null))
                && super.open(player, stack, locator, back);
    }
    *///?}

    /** That mod's open without a network, too, and show nothing. */
    private boolean isReady(Player player, ItemStack stack, @Nullable Host host) {
        Component why = !player.isCreative() && getAECurrentPower(stack) <= 0 ? PlayerMessages.DeviceNotPowered.text() : host == null ? null : host.look();
        if (why != null)
            player.displayClientMessage(why, true);
        return why == null;
    }

    public static final class Host extends WTMenuHost implements TerminalHost, IPatternTerminalLogicHost {
        private final PatternEncodingLogic logic = new PatternEncodingLogic(this);
        private final long opened;
        private Data kept;
        private boolean loading = true;

        //? if >=1.21 {
        public Host(ItemWT item, Player player, ItemMenuHostLocator locator, BiConsumer<Player, ISubMenu> back) {
            super(item, player, locator, back);
        //?} else {
        /*public Host(Player player, Integer slot, ItemStack stack, BiConsumer<Player, ISubMenu> back) {
            super(player, slot, stack, back);
            readFromNbt();      // the singularity: that mod leaves it to each terminal
        *///?}
            opened = player.level().getGameTime();
            kept = TerminalItem.load(getItemStack(), logic, player);
            loading = false;
        }

        @Override
        public void markForSave() {
            if (!loading && !isClientSide())
                TerminalItem.save(getItemStack(), logic, kept, getPlayer());
        }

        /** Looks anew whether there is a network. */
        @Nullable Component look() {
            //? if >=1.21 {
            updateConnectedAccessPoint();
            updateLinkStatus();
            //?}
            return cutOff();
        }

        @Override
        public @Nullable Component cutOff() {
            //? if >=1.21 {
            return getLinkStatus().connected() ? null : getLinkStatus().statusDescription();
            //?} else {
            /*return getActionableNode() == null ? PlayerMessages.DeviceNotLinked.text() : rangeCheck() ? null : PlayerMessages.OutOfRange.text();
            *///?}
        }

        /** Just opened it has not looked yet. */
        @Override
        public boolean isNear(Player player) {
            return getItemStack().getItem() instanceof ItemWT && (cutOff() == null || player.level().getGameTime() - opened < 20);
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

        @Override
        public double extractAEPower(double amount, Actionable mode, PowerMultiplier multiplier) {
            return getPlayer().isCreative() ? amount : super.extractAEPower(amount, mode, multiplier);
        }

        /** What a quantum bridge card works with. */
        @Override
        public void addSlots(BiConsumer<Slot, SlotSemantic> to) {
            to.accept(new RestrictedInputSlot(RestrictedInputSlot.PlacableItemType.QE_SINGULARITY, getSubInventory(INV_SINGULARITY), 0), AE2wtlibSlotSemantics.SINGULARITY);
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
//?}
