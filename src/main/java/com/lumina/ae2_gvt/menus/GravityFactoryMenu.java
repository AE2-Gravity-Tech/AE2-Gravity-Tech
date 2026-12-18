package com.lumina.ae2_gvt.menus;

import appeng.menu.guisync.GuiSync;
import appeng.menu.slot.AppEngSlot;
import appeng.menu.slot.OutputSlot;
import com.lumina.ae2_gvt.blockentities.GravityFactoryBlockEntity;
import com.lumina.ae2_gvt.blocks.GravityFactory;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

public class GravityFactoryMenu extends OversizedSlotMenu {
    /** AE2's toolbox: the cards of a carried Network Tool, put into the machine from here. */
    private final appeng.menu.ToolboxMenu toolbox;
    private static final String SET_EJECT = "setEject";
    private static final String RETURN_INPUTS = "returnInputs";
    private final GravityFactoryBlockEntity factory;
    /** 0 … 1000 */
    @GuiSync(10)
    public int progress;
    @GuiSync(11)
    public long energy;
    @GuiSync(12)
    public long energyCapacity;
    @GuiSync(13)
    public long parallel = 1;
    @GuiSync(14)
    public boolean ejecting;

    public GravityFactoryMenu(MenuType<?> menuType, int id, Inventory playerInventory, GravityFactoryBlockEntity factory) {
        super(menuType, id, playerInventory, factory);
        this.factory = factory;
        registerClientAction(SET_EJECT, Boolean.class, this::setEjecting);
        registerClientAction(RETURN_INPUTS, this::returnInputs);
        setupUpgrades(factory.getUpgrades());
        var inputs = factory.getInputs().createMenuWrapper();
        for (int i = 0; i < inputs.size(); i++) {
            addOversizedSlot(new AppEngSlot(inputs, i), GravityFactory.INPUT_ROWS[i / GravityFactory.ROW_SLOTS], factory.getInputs(), i);
        }
        var outputs = factory.getOutputs().createMenuWrapper();
        for (int i = 0; i < outputs.size(); i++) {
            addOversizedSlot(new OutputSlot(outputs, i, null), GravityFactory.OUTPUT_ROWS[i / GravityFactory.ROW_SLOTS], factory.getOutputs(), i);
        }
        this.addSlot(new AppEngSlot(factory.getCatalyst(), 0), GravityFactory.CATALYST);

        toolbox = new appeng.menu.ToolboxMenu(this);
        this.createPlayerInventorySlots(playerInventory);
    }

    /** The auto-store button: the outputs go into the ME network. */
    public void setEjecting(boolean on) {
        if (isClientSide()) {
            ejecting = on;
            sendClientAction(SET_EJECT, on);
        } else {
            factory.setEjecting(on);
        }
    }

    /** The return button: the input slots' contents go back into the network. */
    public void returnInputs() {
        if (isClientSide())
            sendClientAction(RETURN_INPUTS);
        else
            factory.returnInputs();
    }

    public appeng.menu.ToolboxMenu getToolbox() {
        return toolbox;
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide()) {
            toolbox.tick();
            progress = factory.progressPermille();
            energy = factory.energyStored();
            energyCapacity = factory.energyCapacity();
            parallel = factory.parallel();
            ejecting = factory.isEjecting();
        }
        super.broadcastChanges();
    }
}
