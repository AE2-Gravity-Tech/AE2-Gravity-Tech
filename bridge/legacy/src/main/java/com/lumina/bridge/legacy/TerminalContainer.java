package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.network.NetworkPattern;

import appeng.container.implementations.ContainerPatternTerm;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
//? if >=1.8 {
import appeng.container.implementations.ContainerWirelessPatternTerminal;
//?} else {
/*import appeng.api.storage.ITerminalHost;
import appeng.api.storage.StorageName;
import appeng.api.storage.data.IAEStack;
import appeng.container.PrimaryGui;
import appeng.tile.inventory.IAEStackInventory;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
*///?}

/** AE2's pattern container with a {@link TerminalDesk}; on 1.12.2 on the server only, where AE2 has one for parts and one for items. */
final class TerminalContainer extends ContainerPatternTerm implements Talks {
    private final @Nullable TerminalDesk desk;

    //? if >=1.8 {
    TerminalContainer(InventoryPlayer inventory, TerminalPart part) {
        super(inventory, part);
        setCraftingMode(false);
        updateOrderOfOutputSlots();
        desk = new TerminalDesk(part, (EntityPlayerMP) inventory.player, this, patternSlotOUT::getStack, patternSlotOUT::putStack,
                products(part.getInventoryByName("output")));
    }

    static List<NetworkPattern.@Nullable Stack> stacks(ItemStack @Nullable [] slots) {
        List<NetworkPattern.@Nullable Stack> out = new ArrayList<>();
        if (slots != null)
            for (ItemStack stack : slots)
                out.add(Stacks.isEmpty(stack) ? null : new NetworkPattern.Stack(Stacks.key(stack), Stacks.count(stack)));
        return out;
    }

    private static TerminalDesk.Products products(net.minecraftforge.items.IItemHandler slots) {
        return new TerminalDesk.Products() {
            @Override
            public List<NetworkPattern.@Nullable Stack> get() {
                List<NetworkPattern.@Nullable Stack> out = new ArrayList<>();
                for (int i = 0; i < slots.getSlots(); i++) {
                    ItemStack stack = slots.getStackInSlot(i);
                    out.add(Stacks.isEmpty(stack) ? null : new NetworkPattern.Stack(Stacks.key(stack), Stacks.count(stack)));
                }
                return out;
            }

            @Override
            public void set(int place, NetworkPattern.@Nullable Stack to) {
                ((net.minecraftforge.items.IItemHandlerModifiable) slots).setStackInSlot(place, to == null ? ItemStack.EMPTY : Stacks.of(to.key(), (int) to.amount()));
            }
        };
    }

    /** For an item that is carried. */
    static final class Carried extends ContainerWirelessPatternTerminal implements Talks {
        private final TerminalDesk desk;

        Carried(InventoryPlayer inventory, TerminalItem.Host host) {
            super(inventory, host);
            super.setCraftingMode(false);
            updateOrderOfOutputSlots();
            desk = new TerminalDesk(host, (EntityPlayerMP) inventory.player, this, patternSlotOUT::getStack, patternSlotOUT::putStack,
                products(output));
        }

        @Override
        public void setCraftingMode(boolean crafting) {
            super.setCraftingMode(false);
        }

        @Override
        public void encode() {
            desk.write(stacks(getInputs()), stacks(getOutputs()), super::encode);
        }

        @Override
        public void detectAndSendChanges() {
            super.detectAndSendChanges();
            if (desk != null)
                desk.tick();
        }

        @Override
        public void act(EntityPlayerMP from, String what, int value) {
            desk.act(from, what, value);
        }
    }

    @Override
    public void encode() {
        desk.write(stacks(getInputs()), stacks(getOutputs()), super::encode);
    }
    //?} else {
    /*private final ITerminalHost host;

    TerminalContainer(InventoryPlayer inventory, ITerminalHost host) {
        super(inventory, host, false);
        this.host = host;
        IInventory patterns = getPatternTerminal().getInventoryByName("pattern");
        desk = inventory.player instanceof EntityPlayerMP player ? new TerminalDesk((TerminalHost) host, player, this, () -> patterns.getStackInSlot(1),
                stack -> patterns.setInventorySlotContents(1, stack), new TerminalDesk.Products() {
                    @Override
                    public List<NetworkPattern.@Nullable Stack> get() {
                        return stacks(getPatternTerminal().getAEInventoryByName(StorageName.CRAFTING_OUTPUT));
                    }

                    @Override
                    public void set(int place, NetworkPattern.@Nullable Stack to) {
                        IAEStack<?> item = to == null ? null : Ae2Stacks.item(to.key(), to.amount());
                        getPatternTerminal().getAEInventoryByName(StorageName.CRAFTING_OUTPUT).putAEStackInSlot(place,
                                to == null ? null : item != null ? item : Ae2Stacks.fluid(to.key(), to.amount()));
                    }
                }) : null;
    }

    private static List<NetworkPattern.@Nullable Stack> stacks(IAEStackInventory slots) {
        List<NetworkPattern.@Nullable Stack> out = new ArrayList<>();
        for (int i = 0; i < slots.getSizeInventory(); i++) {
            IAEStack<?> stack = slots.getAEStackInSlot(i);
            out.add(stack == null ? null : new NetworkPattern.Stack(Ae2Stacks.key(stack), stack.getStackSize()));
        }
        return out;
    }

    @Override
    public void encode() {
        List<NetworkPattern.@Nullable Stack> out = stacks(getPatternTerminal().getAEInventoryByName(StorageName.CRAFTING_OUTPUT));
        out.removeIf(java.util.Objects::isNull);
        desk.write(stacks(getPatternTerminal().getAEInventoryByName(StorageName.CRAFTING_INPUT)), out, super::encode);
    }

    // where AE2's screens for an order lead back to
    @Override
    public PrimaryGui createPrimaryGui() {
        return new PrimaryGui(null, super.createPrimaryGui().getIcon(), getOpenContext().getTile(), getOpenContext().getSide()) {
            @Override
            public void open(EntityPlayer player) {
                if (player instanceof EntityPlayerMP who)
                    ((TerminalHost) host).show(who);
            }
        };
    }
    *///?}

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (desk != null)
            desk.tick();
    }

    @Override
    public void act(EntityPlayerMP from, String what, int value) {
        if (desk != null)
            desk.act(from, what, value);
    }
}
