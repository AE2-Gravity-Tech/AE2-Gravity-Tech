package com.lumina.bridge.content;

import com.lumina.bridge.effect.EffectSpec;
import com.lumina.bridge.look.Joined;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * A block as data: {@code BlockSpec.of(…)}, then what it has beyond that. Its item, its drop and its place in the creative tab come with it.
 *
 * @param id        its name in the mod
 * @param tab       the creative tab, by the end of its lang key ("ae2_gvt" for itemGroup.ae2_gvt); the first block in a tab is its picture
 * @param needsTool gives nothing when it is mined without a pickaxe
 * @param light     0 to 15
 * @param band      of a band along its axis: its look says whether one like it is before it, behind it, both or neither
 * @param formed    has a second look for when its structure is formed; that look is never in the world
 * @param joined    in a formed structure it is joined to all of the same around it, by this picture; null for one with a model of its own then, or none
 * @param over      it may stand in for a block of a formed structure: it looks as that one then, with this picture of textures/block on top; null for others
 * @param effect    what is drawn round it while its structure is formed; only for one with a machine. Null for nothing
 * @param machine   what stands in each placed one; null for plain blocks
 */
public record BlockSpec(String id, String tab, Material material, float hardness, float resistance, boolean needsTool, int light, Turn turn, boolean band,
                        boolean formed, @Nullable Joined joined, @Nullable String over, @Nullable EffectSpec effect,
                        @Nullable Function<Site, Machine> machine) {
    public enum Material {
        STONE, METAL, GLASS
    }

    /** Which ways it can stand: always the same, its front to the player, or along an axis as a log. */
    public enum Turn {
        NONE, FRONT, AXIS
    }

    public static BlockSpec of(String id, String tab, Material material, float hardness, float resistance) {
        return new BlockSpec(id, tab, material, hardness, resistance, false, 0, Turn.NONE, false, false, null, null, null, null);
    }

    public BlockSpec withTool() {
        return new BlockSpec(id, tab, material, hardness, resistance, true, light, turn, band, formed, joined, over, effect, machine);
    }

    public BlockSpec withLight(int light) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine);
    }

    public BlockSpec turned(Turn turn) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine);
    }

    /** Along an axis, too. */
    public BlockSpec asBand() {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, Turn.AXIS, true, formed, joined, over, effect, machine);
    }

    public BlockSpec withFormedLook() {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, true, joined, over, effect, machine);
    }

    public BlockSpec withJoinedLook(String picture, int variants) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, new Joined(picture, variants), over, effect, machine);
    }

    public BlockSpec standingIn(String over) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine);
    }

    public BlockSpec withEffect(EffectSpec effect) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine);
    }

    public BlockSpec withMachine(Function<Site, Machine> machine) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine);
    }
}
