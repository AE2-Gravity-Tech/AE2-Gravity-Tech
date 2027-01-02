package com.lumina.bridge.legacy;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.network.Ordering;

import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.container.AEBaseContainer;
import appeng.container.ContainerOpenContext;
import appeng.container.implementations.ContainerCraftAmount;
import appeng.core.sync.GuiBridge;
import appeng.util.Platform;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

//? if >=1.8 {
import appeng.container.interfaces.IInventorySlotAware;
import appeng.helpers.WirelessTerminalGuiObject;
import appeng.parts.reporting.PartCraftingTerminal;
import appeng.parts.reporting.PartExpandedProcessingPatternTerminal;
import appeng.parts.reporting.PartPatternTerminal;
import appeng.parts.reporting.PartTerminal;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
//?} else {
/*import appeng.container.PrimaryGui;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
*///?}

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Asks {@link Ordering} when a player picks something to be made. AE2 opens its screen for the amount first and says for what it is right after, and there is no
 * event for that: so what is open is looked at each tick, and ours takes its place.
 */
public final class TerminalOrders {
    /** Looked at already, or AE2's by the player's wish. */
    private static final Set<Container> SEEN = Collections.newSetFromMap(new WeakHashMap<>());

    private TerminalOrders() {
    }

    static void start() {
        FMLCommonHandler.instance().bus().register(new TerminalOrders());
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof EntityPlayerMP player && !(player instanceof FakePlayer)
                && player.openContainer instanceof ContainerCraftAmount open && open.getItemToCraft() != null && SEEN.add(open))
            Ordering.open(new LegacyPlayer(player), Ae2Stacks.key(open.getItemToCraft()), amount(open), new From(player, open));
    }

    private static long amount(ContainerCraftAmount open) {
        //? if >=1.8 {
        return 1;
        //?} else {
        /*return Math.max(1, open.initialCraftAmount);
        *///?}
    }

    /** What AE2's screen knew: the one for the amount, or the terminal itself. */
    record From(EntityPlayerMP player, AEBaseContainer was) implements Ordering.Origin {
        @Override
        public @Nullable NetworkService network() {
            IGridNode node = was.getTarget() instanceof IActionHost host ? host.getActionableNode() : null;
            return node == null || node.getGrid() == null ? null : ((Ae2Engine) node.getGrid().getCache(Ae2Engine.class)).engine();
        }

        //? if >=1.8 {
        private void open(GuiBridge screen) {
            ContainerOpenContext at = was.getOpenContext();
            TileEntity tile = at == null ? null : at.getTile();
            if (tile != null)
                Platform.openGUI(player, tile, at.getSide(), screen);
            else if (was.getTarget() instanceof IInventorySlotAware carried)
                Platform.openGUI(player, carried.getInventorySlot(), screen, carried.isBaubleSlot());
        }

        /** As AE2's screen finds it, on the player's computer. */
        private @Nullable GuiBridge terminal() {
            Object target = was.getTarget();
            if (target instanceof WirelessTerminalGuiObject carried)
                return (GuiBridge) appeng.api.AEApi.instance().registries().wireless().getWirelessTerminalHandler(carried.getItemStack()).getGuiHandler(carried.getItemStack());
            return target instanceof PartExpandedProcessingPatternTerminal ? GuiBridge.GUI_EXPANDED_PROCESSING_PATTERN_TERMINAL : target instanceof PartPatternTerminal ? GuiBridge.GUI_PATTERN_TERMINAL
                    : target instanceof PartCraftingTerminal ? GuiBridge.GUI_CRAFTING_TERMINAL : target instanceof PartTerminal || target instanceof appeng.tile.storage.TileChest ? GuiBridge.GUI_ME : null;
        }

        @Override
        public void back(Player who) {
            GuiBridge terminal = was.getTarget() instanceof TerminalHost ? null : terminal();
            player.closeScreen();
            if (was.getTarget() instanceof TerminalHost ours)
                ours.show(player);
            else if (terminal != null)
                open(terminal);
        }

        @Override
        public void original(Player who) {
            if (!(was instanceof ContainerCraftAmount amount))
                return;
            player.closeScreen();
            open(GuiBridge.GUI_CRAFTING_AMOUNT);
            if (player.openContainer instanceof ContainerCraftAmount open) {
                SEEN.add(open);
                open.getCraftingItem().putStack(amount.getItemToCraft().asItemStackRepresentation());
                open.setItemToCraft(amount.getItemToCraft());
                open.detectAndSendChanges();
            }
        }
        //?} else {
        /*@Override
        public void back(Player who) {
            PrimaryGui terminal = was.getPrimaryGui() != null ? was.getPrimaryGui() : was.createPrimaryGui();
            player.closeScreen();
            if (terminal != null)
                terminal.open(player);
        }

        @Override
        public void original(Player who) {
            if (!(was instanceof ContainerCraftAmount amount))
                return;
            player.closeScreen();
            ContainerOpenContext at = was.getOpenContext();
            if (at == null)
                return;
            Platform.openGUI(player, at.getTile(), at.getSide(), GuiBridge.GUI_CRAFTING_AMOUNT, amount.getTargetSlotIndex());
            if (player.openContainer instanceof ContainerCraftAmount open) {
                SEEN.add(open);
                open.setPrimaryGui(was.getPrimaryGui());
                open.setItemToCraft(amount.getItemToCraft());
                open.setInitialCraftAmount(amount.initialCraftAmount);
                open.detectAndSendChanges();
            }
        }
        *///?}
    }
}
