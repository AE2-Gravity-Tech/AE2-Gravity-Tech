package com.lumina.ae2_gvt.menus;

import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;
import com.lumina.ae2_gvt.blockentities.FusionControllerBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

/** The fusion controller's GUI: its temperature and what it works on to show; the energy-input cap to set. */
public class FusionControllerMenu extends AEBaseMenu {
    /** AE2's toolbox: the cards of a carried Network Tool, put into the machine from here. */
    private final appeng.menu.ToolboxMenu toolbox;

    private static final String SET_CAP = "setEnergyCap";

    private final FusionControllerBlockEntity controller;

    @GuiSync(10)
    public long temperature;
    @GuiSync(11)
    public long equilibrium;
    @GuiSync(12)
    public long energyCap;
    @GuiSync(13)
    public FusionStatus status = FusionStatus.NONE;

    public FusionControllerMenu(MenuType<?> menuType, int id, Inventory playerInventory, FusionControllerBlockEntity controller) {
        super(menuType, id, playerInventory, controller);
        this.controller = controller;
        registerClientAction(SET_CAP, Long.class, this::setEnergyCap);
        setupUpgrades(controller.getUpgrades());
        energyCap = controller.energyCap();
        toolbox = new appeng.menu.ToolboxMenu(this);
        createPlayerInventorySlots(playerInventory);
    }

    public void setEnergyCap(long cap) {
        if (isClientSide()) {
            energyCap = cap;
            sendClientAction(SET_CAP, cap);
        } else {
            controller.setEnergyCap(cap);
        }
    }

    public appeng.menu.ToolboxMenu getToolbox() {
        return toolbox;
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide()) {
            toolbox.tick();
            temperature = Math.round(controller.temperature());
            equilibrium = Math.round(controller.equilibrium());
            energyCap = controller.energyCap();
            status = controller.status();
        }
        super.broadcastChanges();
    }
}
