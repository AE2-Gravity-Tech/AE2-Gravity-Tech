package com.lumina.bridge.effect;

import com.lumina.bridge.Face;

/**
 * An effect as data.
 *
 * @param shader the mod's shader, listed in effects.txt: one text for all versions, content.gradle.kts puts each version's head on it
 * @param reach  how far from the block it goes to each side; it is drawn as long as any of that is in sight
 * @param up     how far above the block it goes
 * @param effect what it is made of
 * @param turns  whether it turns with the block's front; not for one that tells its shader a direction, which the shader takes by the world's axes
 */
public record EffectSpec(String shader, int reach, int up, Effect effect, boolean turns) {
    public EffectSpec(String shader, int reach, int up, Effect effect) {
        this(shader, reach, up, effect, true);
    }

    /**
     * One layer as it stands in the world.
     *
     * @param x  the eye, in blocks from the block's middle, by the world's axes; y and z too
     * @param to gets the world's axes too
     */
    public void draw(Effect.Layer layer, Face front, float seconds, boolean working, int shown, float x, float y, float z, Brush to) {
        switch (turns ? front : Face.SOUTH) {
            case WEST -> effect.draw(layer, new Effect.Frame(seconds, working, shown, z, y, -x), (cx, cy, cz, rgb, alpha, u, v, mode, value, nx, ny, nz) ->
                    to.corner(-cz, cy, cx, rgb, alpha, u, v, mode, value, -nz, ny, nx));
            case NORTH -> effect.draw(layer, new Effect.Frame(seconds, working, shown, -x, y, -z), (cx, cy, cz, rgb, alpha, u, v, mode, value, nx, ny, nz) ->
                    to.corner(-cx, cy, -cz, rgb, alpha, u, v, mode, value, -nx, ny, -nz));
            case EAST -> effect.draw(layer, new Effect.Frame(seconds, working, shown, -z, y, x), (cx, cy, cz, rgb, alpha, u, v, mode, value, nx, ny, nz) ->
                    to.corner(cz, cy, -cx, rgb, alpha, u, v, mode, value, nz, ny, -nx));
            default -> effect.draw(layer, new Effect.Frame(seconds, working, shown, x, y, z), to);
        }
    }
}
