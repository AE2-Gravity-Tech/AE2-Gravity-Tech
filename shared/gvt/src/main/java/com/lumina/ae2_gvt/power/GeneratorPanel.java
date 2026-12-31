package com.lumina.ae2_gvt.power;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.screen.Panel;
import com.lumina.bridge.screen.ScreenSpec;

import java.util.List;

/** The screens of the generators, on the server: one with a slot for dust, one without. */
final class GeneratorPanel implements Panel {
    static final String FUEL = "fuel", KIND = "kind", OUTPUT = "output", BURN = "burn", HOLES = "holes", TAKE = "take";

    static final ScreenSpec CRYSTAL = screen("crystal_generator", "generator_crystal", List.of(new ScreenSpec.Slots(FUEL, 80, 33, 1, 1))),
            PLAIN = screen("plain_generator", "generator_plain", List.of());

    private final Generator generator;

    private GeneratorPanel(Generator generator) {
        this.generator = generator;
    }

    private static ScreenSpec screen(String id, String picture, List<ScreenSpec.Slots> slots) {
        return new ScreenSpec(id, "ae2_gvt:textures/gui/" + picture + ".png", 176, 168, slots, 8, 84, machine -> new GeneratorPanel((Generator) machine), GeneratorView::new);
    }

    @Override
    public ItemSlots slots(String name) {
        return generator.fuel;
    }

    @Override
    public void show(Data out) {
        out.putInt(KIND, generator.kind.ordinal()).putLong(OUTPUT, generator.output()).putInt(BURN, generator.burnTicks()).putInt(HOLES, generator.holes()).putInt(TAKE, generator.take());
    }

    @Override
    public void act(Player player, String what, int value) {
        if (what.equals(TAKE) && generator.kind == Generator.Kind.GRAVITON)
            generator.take(value);
    }

    @Override
    public int quickMove(Key key, int count) {
        return generator.kind == Generator.Kind.CRYSTAL ? generator.fuel.insert(key, count, false) : 0;
    }
}
