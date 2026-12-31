package com.lumina.bridge.content;

/**
 * A piece of armour that does not wear out, as data. Its picture is textures/item of its own name; on the body it looks as geo/item/(model).geo.json says, with the moving
 * picture textures/item/(model).png and what glows of it in (model)_glowmask.png.
 *
 * @param defence   half shirts
 * @param toughness as the game counts it, where it does
 * @param steady    the part of a push that does not move the wearer
 */
public record ArmorSpec(String id, String tab, Wear.Piece piece, String model, int defence, float toughness, float steady, Wear wear) {
}
