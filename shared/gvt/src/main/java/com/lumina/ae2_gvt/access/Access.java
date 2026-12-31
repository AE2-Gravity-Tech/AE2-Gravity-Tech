package com.lumina.ae2_gvt.access;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.ItemSpec;
import com.lumina.bridge.content.Items;
import com.lumina.bridge.content.PartSpec;
import com.lumina.bridge.content.Registrar;

/** What brings machines of other mods and of the game to the hub. */
public final class Access {
    public static Items items;

    private Access() {
    }

    public static void register(Registrar registrar) {
        registrar.block(BlockSpec.of("machine_access_block", GravityTech.ID, BlockSpec.Material.METAL, 2.2f, 11f).withMachine(MachineAccess::new));
        registrar.part(new PartSpec("machine_access_interface", GravityTech.ID, MachineAccess::new));
        registrar.screen(AccessPanel.SCREEN);
        registrar.item(new ItemSpec("machine_link_tool", GravityTech.ID, 1, new LinkTool()));
    }
}
