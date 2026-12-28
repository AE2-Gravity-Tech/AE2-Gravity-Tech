package com.lumina.bridge.content;

import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * A block as data. Its item, its drop and its place in the creative tab come with it.
 *
 * @param id      its name in the mod
 * @param tab     the creative tab, by the end of its lang key ("ae2_gvt" for itemGroup.ae2_gvt); the first block in a tab is its picture
 * @param light   0 to 15
 * @param formed  has a second look for when its structure is formed; that look is never in the world
 * @param machine what stands in each placed one; null for plain blocks
 */
public record BlockSpec(String id, String tab, Material material, float hardness, float resistance, int light, Turn turn, boolean formed,
                        @Nullable Function<Site, Machine> machine) {
    public enum Material {
        STONE, METAL, GLASS
    }

    /** Which ways it can stand: always the same, or its front to the player. */
    public enum Turn {
        NONE, FRONT
    }
}
