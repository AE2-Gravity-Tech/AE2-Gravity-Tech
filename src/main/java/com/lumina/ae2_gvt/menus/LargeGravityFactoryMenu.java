package com.lumina.ae2_gvt.menus;

import com.lumina.ae2_gvt.factory.FactoryStatus;
import com.lumina.ae2_gvt.factory.LargeGravityFactoryBlockEntity;

import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

/** The large gravity factory's controller: its lines to look at, the parallel to set. */
public class LargeGravityFactoryMenu extends AEBaseMenu {
    private static final String SET_PARALLEL = "setParallel";

    private final LargeGravityFactoryBlockEntity factory;

    @GuiSync(10)
    public FactoryStatus status = FactoryStatus.IDLE;
    @GuiSync(11)
    public boolean formed;
    @GuiSync(12)
    public int parallelSteps;
    /** an assembly of the machine is on a running ME network */
    @GuiSync(13)
    public boolean connected;

    public LargeGravityFactoryMenu(MenuType<?> menuType, int id, Inventory playerInventory, LargeGravityFactoryBlockEntity factory) {
        super(menuType, id, playerInventory, factory);
        this.factory = factory;
        registerClientAction(SET_PARALLEL, Integer.class, factory::setParallelSteps);
        createPlayerInventorySlots(playerInventory);
    }

    /** Called on the client; shown at once, so quick clicks add up. */
    public void setParallelSteps(int steps) {
        parallelSteps = steps;
        sendClientAction(SET_PARALLEL, steps);
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide()) {
            status = factory.status();
            formed = factory.isFormed();
            connected = factory.isConnected();
            parallelSteps = factory.parallelSteps();
        }
        super.broadcastChanges();
    }
}
