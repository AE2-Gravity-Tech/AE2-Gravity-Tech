package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.screen.View;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Switches what a machine draws round it, for this player only. */
public record EffectsButton(BooleanSupplier isOn, Consumer<Boolean> set) implements View.Button {
    private static final String TEXT = "gui.ae2_gvt.effects";

    /** A star; struck through while it is off. */
    private static final List<String> STAR = List.of("...#....", "...#....", "..###...", "#######.", "..###...", "...#....", "...#....", "........"),
            NO_STAR = List.of("...#...#", "...#..#.", "..##.#..", "####.##.", "...#.#..", "..#.#...", ".#..#...", "#.......");

    @Override
    public List<String> icon() {
        return isOn.getAsBoolean() ? STAR : NO_STAR;
    }

    @Override
    public List<Text> hint() {
        return List.of(Text.of(TEXT + (isOn.getAsBoolean() ? ".on" : ".off")), Text.of(TEXT + ".hint"));
    }

    @Override
    public void pressed() {
        set.accept(!isOn.getAsBoolean());
    }
}
