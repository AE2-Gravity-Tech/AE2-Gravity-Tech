package com.lumina.bridge.content;

import com.lumina.bridge.effect.EffectSpec;
import com.lumina.bridge.look.Joined;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * A block as data: {@code BlockSpec.of(…)}, then what it has beyond that. Its item, its drop and its place in the creative tab come with it.
 *
 * @param id        its name in the mod
 * @param tab       the creative tab, by the end of its lang key ("ae2_gvt" for itemGroup.ae2_gvt); the first block in a tab is its picture. Null for one
 *                  that has no item
 * @param needsTool gives nothing when it is mined without a pickaxe
 * @param light     0 to 15
 * @param band      of a band along its axis: its look says whether one like it is before it, behind it, both or neither
 * @param formed    has a second look for when its structure is formed; that look is never in the world
 * @param joined    in a formed structure it is joined to all of the same around it, by this picture; null for one with a model of its own then, or none
 * @param over      it may stand in for a block of a formed structure: it looks as that one then, with this picture of textures/block on top; null for others
 * @param effect    what is drawn round it while its structure is formed; only for one with a machine. Null for nothing
 * @param machine   what stands in each placed one; null for plain blocks
 * @param nature    its shape, what it gives, whether it grows
 */
public record BlockSpec(String id, @Nullable String tab, Material material, float hardness, float resistance, boolean needsTool, int light, Turn turn, boolean band,
                        boolean formed, @Nullable Joined joined, @Nullable String over, @Nullable EffectSpec effect,
                        @Nullable Function<Site, Machine> machine, Nature nature) {
    public enum Material {
        STONE, METAL, GLASS,
        /** as stone, with the sound of amethyst where the game has it */
        CRYSTAL
    }

    /** Which ways it can stand: always the same, its front to the player, or along an axis as a log. FACING: its front to the player, up and down too. */
    public enum Turn {
        NONE, FRONT, AXIS, FACING
    }

    public static BlockSpec of(String id, @Nullable String tab, Material material, float hardness, float resistance) {
        return new BlockSpec(id, tab, material, hardness, resistance, false, 0, Turn.NONE, false, false, null, null, null, null, Nature.PLAIN);
    }

    /** Nobody has it: it is only what another block becomes. */
    public BlockSpec inNoTab() {
        return new BlockSpec(id, null, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine, nature);
    }

    public BlockSpec withTool() {
        return new BlockSpec(id, tab, material, hardness, resistance, true, light, turn, band, formed, joined, over, effect, machine, nature);
    }

    public BlockSpec withLight(int light) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine, nature);
    }

    public BlockSpec turned(Turn turn) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine, nature);
    }

    /** Along an axis, too. */
    public BlockSpec asBand() {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, Turn.AXIS, true, formed, joined, over, effect, machine, nature);
    }

    public BlockSpec withFormedLook() {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, true, joined, over, effect, machine, nature);
    }

    public BlockSpec withJoinedLook(String picture, int variants) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, new Joined(picture, variants), over, effect, machine, nature);
    }

    public BlockSpec standingIn(String over) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine, nature);
    }

    public BlockSpec withEffect(EffectSpec effect) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine, nature);
    }

    public BlockSpec withMachine(Function<Site, Machine> machine) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine, nature);
    }

    /** Joined to all of the same around it in every place, not only in a formed structure; to these others too, by their full names. */
    public BlockSpec alwaysJoined(String picture, String... others) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed,
                new Joined(picture, 1, true, java.util.Arrays.asList(others)), over, effect, machine, nature);
    }

    private BlockSpec with(Nature nature) {
        return new BlockSpec(id, tab, material, hardness, resistance, needsTool, light, turn, band, formed, joined, over, effect, machine, nature);
    }

    /** What stands behind it is seen, and two of the same have no faces between them. */
    public BlockSpec seeThrough() {
        return with(new Nature(nature.shape, nature.height, nature.margin, true, nature.loot, nature.growth, nature.blown, nature.fuse, nature.works, nature.tower));
    }

    public BlockSpec shaped(Shape shape) {
        return with(new Nature(shape, nature.height, nature.margin, nature.clear, nature.loot, nature.growth, nature.blown, nature.fuse, nature.works, nature.tower));
    }

    /** A crystal on a side of another block: so many sixteenths high, and so far in from that block's edges. */
    public BlockSpec asBud(int height, int margin) {
        return with(new Nature(Shape.BUD, height, margin, true, nature.loot, nature.growth, nature.blown, nature.fuse, nature.works, nature.tower));
    }

    public BlockSpec giving(Loot loot) {
        return with(new Nature(nature.shape, nature.height, nature.margin, nature.clear, loot, nature.growth, nature.blown, nature.fuse, nature.works, nature.tower));
    }

    /** Its item is not given by itself: {@link Machine#broken} does. */
    public BlockSpec keeping() {
        return giving(Loot.NONE);
    }

    public BlockSpec growing(Growth growth) {
        return with(new Nature(nature.shape, nature.height, nature.margin, nature.clear, nature.loot, growth, nature.blown, nature.fuse, nature.works, nature.tower));
    }

    /** Nothing of it is drawn; so far in from its place's edges it is solid, but others may stand on all its sides as on a whole block. Cannot be mined nor pushed. */
    public BlockSpec asCore(int margin) {
        return with(new Nature(Shape.CORE, 16 - 2 * margin, margin, true, nature.loot, nature.growth, nature.blown, nature.fuse, nature.works, nature.tower));
    }

    /** Nothing of it is drawn but its effect, it stands in nobody's way, and it can neither be pointed at nor broken. With no tab it has no item either. */
    public BlockSpec asGhost() {
        return with(new Nature(Shape.GHOST, 0, 0, true, nature.loot, nature.growth, nature.blown, nature.fuse, nature.works, nature.tower));
    }

    /** Has a second look for while its machine says that it works: {@link Site#working}. */
    public BlockSpec withWorkingLook() {
        return with(new Nature(nature.shape, nature.height, nature.margin, nature.clear, nature.loot, nature.growth, nature.blown, nature.fuse, true, nature.tower));
    }

    /**
     * Several blocks high, placed and broken as one; the machine is in the lowest. Its looks tell the parts by "part", from 0 up.
     *
     * @param margins of each part, from below: so many sixteenths in from the edges its sides are
     */
    public BlockSpec asTower(Integer... margins) {
        return with(new Nature(nature.shape, nature.height, nature.margin, nature.clear, nature.loot, nature.growth, nature.blown, nature.fuse, nature.works, java.util.List.of(margins)));
    }

    /** What an explosion that takes it sets off. */
    public BlockSpec whenBlown(Blown blown) {
        return with(new Nature(nature.shape, nature.height, nature.margin, nature.clear, nature.loot, nature.growth, blown, nature.fuse, nature.works, nature.tower));
    }

    /** Lit as TNT is, and burns as long; then this happens and no explosion. */
    public BlockSpec withFuse(Blown fuse) {
        return with(new Nature(nature.shape, nature.height, nature.margin, nature.clear, nature.loot, nature.growth, nature.blown, fuse, nature.works, nature.tower));
    }

    /** Something that happens at a place, once. */
    public interface Blown {
        void blown(com.lumina.bridge.port.World world, com.lumina.bridge.Pos pos);
    }

    public enum Shape {
        CUBE, STAIRS, SLAB, BUD, CORE, GHOST
    }

    /**
     * @param height of a {@link Shape#BUD}, as {@code margin}
     * @param clear  see {@link #seeThrough}
     * @param loot   null: it gives itself
     * @param growth null: nothing happens to it by itself
     * @param blown  see {@link #whenBlown}
     * @param fuse   see {@link #withFuse}
     * @param works  see {@link #withWorkingLook}
     * @param tower  see {@link #asTower}; empty for one that is a single block
     */
    public record Nature(Shape shape, int height, int margin, boolean clear, @Nullable Loot loot, @Nullable Growth growth,
                         @Nullable Blown blown, @Nullable Blown fuse, boolean works, java.util.List<Integer> tower) {
        static final Nature PLAIN = new Nature(Shape.CUBE, 0, 0, false, null, null, null, null, false, java.util.List.of());
    }

    /**
     * What it gives when it is broken.
     *
     * @param item    another item, by its full name
     * @param silk    itself for a tool with silk touch
     * @param fortune up to one more for each level of that
     */
    public record Loot(String item, boolean silk, boolean fortune) {
        /** Nothing by itself. */
        public static final Loot NONE = new Loot("", false, false);
    }

    /** What happens now and then, as a crop grows. */
    public interface Growth {
        /** @param below a number from 0 up to that, without it */
        void grow(com.lumina.bridge.port.World world, com.lumina.bridge.Pos pos, java.util.function.IntUnaryOperator below);
    }
}
