package com.lumina.ae2_gvt.menus;

import com.lumina.lmb.assembly.MachineStatus;
import com.lumina.ae2_gvt.structure.GravityMachineBlockEntity;

import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

/** The controller of a machine that works on the orders of its assemblies: only to look at. */
public class OrderMachineMenu extends AEBaseMenu {
    private final GravityMachineBlockEntity machine;

    @GuiSync(10)
    public MachineStatus status = MachineStatus.NONE;

    public OrderMachineMenu(MenuType<?> menuType, int id, Inventory playerInventory, GravityMachineBlockEntity machine) {
        super(menuType, id, playerInventory, machine);
        this.machine = machine;
        createPlayerInventorySlots(playerInventory);
    }

    /** The translation key of how to connect an assembly. */
    public String connectHint() {
        return machine.connectHint();
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide())
            status = machine.status();
        super.broadcastChanges();
    }
}
