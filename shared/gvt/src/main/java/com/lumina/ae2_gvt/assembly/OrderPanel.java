package com.lumina.ae2_gvt.assembly;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;
import com.lumina.bridge.screen.View.Button;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The screen of an {@link OrderMachine}, on the server: how it is doing, and the energy it takes. */
public final class OrderPanel implements Panel {
    static final String STATE = "state", BUSY = "busy", LINES = "lines", POWER = "power";

    private final OrderMachine machine;

    private OrderPanel(OrderMachine machine) {
        this.machine = machine;
    }

    /**
     * @param title   a lang key; {@code connect} too: how to connect an assembly to it
     * @param effects switches what it draws; null for one that draws nothing
     */
    public static ScreenSpec screen(String id, String title, String connect, @Nullable Button effects) {
        return new ScreenSpec(id, "ae2_gvt:textures/gui/graviton_collider.png", 176, 167, List.of(), 8, 85, machine -> new OrderPanel((OrderMachine) machine),
                () -> new OrderView(title, connect, effects));
    }

    @Override
    public ItemSlots slots(String name) {
        throw new IllegalArgumentException(name);
    }

    @Override
    public void show(Data out) {
        out.putInt(STATE, machine.state().ordinal()).putInt(BUSY, machine.busy()).putInt(LINES, machine.lines()).putLong(POWER, machine.used());
    }
}
