package com.lumina.ae2_gvt.client.screen;

import com.lumina.ae2_gvt.blockentities.FusionControllerBlockEntity;
import com.lumina.ae2_gvt.blocks.Blocks;
import com.lumina.ae2_gvt.menus.FusionControllerMenu;

import appeng.client.gui.AESubScreen;
import appeng.client.gui.Icon;
import appeng.client.gui.NumberEntryType;
import appeng.client.gui.widgets.NumberEntryWidget;
import appeng.client.gui.widgets.TabButton;

/**
 * The fusion controller's target temperature, on a page of its own as AE2 has its priority: back tab,
 * AE2's number entry. The controller keeps it as the energy it burns each tick to hold it. Positions: assets/ae2/screens/fusion_cap.json.
 */
public class FusionCapScreen extends AESubScreen<FusionControllerMenu, FusionControllerScreen> {
    private final NumberEntryWidget cap;

    public FusionCapScreen(FusionControllerScreen parent) {
        super(parent, "/screens/fusion_cap.json");
        widgets.add("back", new TabButton(Icon.ARROW_LEFT, Blocks.FUSION_CONTROLLER.get().getName(), btn -> returnToParent()));
        cap = widgets.addNumberEntryWidget("cap", NumberEntryType.UNITLESS);
        ((AmountEntry) cap).ae2_gvt$enableAmounts();
        cap.setTextFieldStyle(style.getWidget("capInput"));
        cap.setMinValue((long) FusionControllerBlockEntity.AMBIENT);
        cap.setMaxValue(temperatureOf(FusionControllerBlockEntity.MAX_CAP));
        cap.setLongValue(temperatureOf(getMenu().energyCap));
        cap.setOnChange(() -> cap.getLongValue().ifPresent(k -> getMenu().setEnergyCap(energyFor(k))));
        cap.setOnConfirm(this::returnToParent);
    }

    private static long temperatureOf(long fePerTick) {
        return Math.round(FusionControllerBlockEntity.AMBIENT + fePerTick * FusionControllerBlockEntity.KELVIN_PER_FE);
    }

    private static long energyFor(long kelvin) {
        return Math.round((kelvin - FusionControllerBlockEntity.AMBIENT) / FusionControllerBlockEntity.KELVIN_PER_FE);
    }
}
