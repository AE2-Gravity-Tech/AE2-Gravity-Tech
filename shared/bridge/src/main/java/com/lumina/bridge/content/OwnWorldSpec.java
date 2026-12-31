package com.lumina.bridge.content;

import com.lumina.bridge.effect.SceneSpec;

import java.util.function.Consumer;

/**
 * A world beside the game's own, always night, where nothing lives by itself. Newer games have the rest from data/…/dimension and dimension_type, by the
 * same name.
 *
 * @param height from 0 up to that
 * @param number games before 1.13 know worlds by numbers
 * @param sky    drawn before all else in each frame, with {@link com.lumina.bridge.effect.Pass.Way#SKY} only
 * @param land   given the seed, what makes each chunk; it is asked by many threads
 */
public record OwnWorldSpec(String id, int height, int number, SceneSpec sky, Land land) {
    public interface Land {
        Consumer<Ground> of(long seed);
    }
}
