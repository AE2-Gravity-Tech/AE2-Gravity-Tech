package com.lumina.ae2_gvt.recipe;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.elevator.Mining;
import com.lumina.ae2_gvt.factory.Amounts;
import com.lumina.ae2_gvt.factory.FactoryRecipe;
import com.lumina.ae2_gvt.factory.FactoryRecipes;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.fusion.Fusions;
import com.lumina.ae2_gvt.graviton.Collider;
import com.lumina.ae2_gvt.hole.HoleRecipes;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.recipe.RecipePage;
import com.lumina.bridge.recipe.RecipePage.Line;
import com.lumina.bridge.recipe.RecipePage.Role;
import com.lumina.bridge.recipe.RecipePage.Shown;
import com.lumina.bridge.recipe.RecipePage.Slot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** What the mod's machines do, and what happens in the world, for recipe viewers. */
public final class RecipePages {
    private static final int SLOT = 18, GAP = 6, ARROW = 24, LINE = 10;
    private static final String ID = GravityTech.ID + ":", SAYS = "gui.ae2_gvt.";

    private RecipePages() {
    }

    public static void register(Registrar registrar) {
        registrar.recipes(page("gravity_processing", Text.of("block.ae2_gvt.gravity_processing_factory"), "gravity_processing_factory", List.of("gravity_processing_factory", "large_gravity_factory"), 4, 3, 3, 1,
                () -> each(FactoryRecipes.all(), r -> of(r, List.of(costs(r)), FactoryRecipes.circuit(r.id()), 4, 3, 3))));
        registrar.recipes(page("fusion", Text.of("block.ae2_gvt.fusion_controller"), "fusion_controller", List.of("fusion_controller"), 4, 3, 3, 1,
                () -> each(Fusions.all(), r -> of(r.makes(), List.of(Text.of(SAYS + "fusion.jei.info", Amounts.brief(r.temperature()), seconds(r.makes().time()), String.format(Locale.ROOT, "%.1f", r.power()))), 0, 4, 3, 3))));
        registrar.recipes(page("graviton_collider", Text.of("multiblock.ae2_gvt.graviton_collider"), "graviton_collider", List.of("graviton_collider"), 3, 3, 1, 1,
                () -> each(Collider.all(), r -> of(r, List.of(Text.of(SAYS + "collider.jei.info", Amounts.brief(r.energy()), seconds(r.time()))), 0, 3, 3, 1))));
        registrar.recipes(page("space_mining", Text.of("multiblock.ae2_gvt.space_elevator"), "space_elevator", List.of("space_elevator"), 3, 2, 1, 1, () -> each(Mining.known(), RecipePages::mining)));
        registrar.recipes(page("world_interaction", Text.of(SAYS + "world.title"), "black_hole", List.of(), 4, 3, 2, 2, RecipePages::world));
    }

    private interface To<T> {
        Shown shown(T of);
    }

    private static <T> List<Shown> each(List<T> all, To<T> to) {
        List<Shown> out = new ArrayList<>();
        for (T each : all) {
            Shown shown = to.shown(each);
            if (shown != null)
                out.add(shown);
        }
        return out;
    }

    private static RecipePage page(String id, Text title, String icon, List<String> stations, int in, int out, int rows, int lines, Supplier<List<Shown>> recipes) {
        List<String> full = new ArrayList<>();
        stations.forEach(each -> full.add(ID + each));
        return new RecipePage(id, title, ID + icon, full, (in + out) * SLOT + 2 * GAP + ARROW, rows * SLOT + 3 + lines * LINE, recipes);
    }

    private static String seconds(int ticks) {
        return String.format(Locale.ROOT, "%.1f", ticks / 20.0);
    }

    // ── recipes of machines ──

    private static Text costs(FactoryRecipe r) {
        Text first = Text.of(SAYS + "factory.jei.info", seconds(r.time()), Amounts.brief(r.energy()));
        if (r.gravitons() > 0)
            first = Text.of("%s・%s %s", first, Text.of("item.ae2_gvt.graviton"), Amounts.brief(r.gravitons()));
        if (r.antigravitons() > 0)
            first = Text.of("%s・%s %s", first, Text.of("item.ae2_gvt.antigraviton"), Amounts.brief(r.antigravitons()));
        return first;
    }

    private static List<Stack> options(FactoryRecipe.Part part) {
        List<Stack> out = new ArrayList<>();
        part.options().forEach(key -> out.add(new Stack(key, part.count())));
        return out;
    }

    private static Shown of(FactoryRecipe r, List<Text> lines, int circuit, int in, int out, int rows) {
        Rows left = new Rows(in, rows, 0);
        for (FactoryRecipe.Part part : r.inputs())
            left.add(Role.IN, options(part), List.of());
        for (FactoryRecipe.Part part : r.catalysts())
            left.add(Role.KEPT, options(part), List.of(Text.of(SAYS + "factory.jei.kept")));
        return shown(r.id(), left, r.outputs(), lines, circuit, in, out, rows);
    }

    private static Shown shown(String id, Rows left, List<Stack> made, List<Text> lines, int circuit, int in, int out, int rows) {
        if (left.empty)     // something of it is not in this game
            return null;
        Rows right = new Rows(out, rows, in * SLOT + 2 * GAP + ARROW);
        made.forEach(stack -> right.add(Role.OUT, List.of(stack), List.of()));
        List<Slot> all = new ArrayList<>(left.slots);
        all.addAll(right.slots);
        List<Line> words = new ArrayList<>();
        int wide = (in + out) * SLOT + 2 * GAP + ARROW;
        for (int i = 0; i < lines.size(); i++)
            words.add(new Line(lines.get(i), 0, rows * SLOT + 3 + i * LINE, wide));
        // the last place of the materials is a circuit's
        return new Shown(id, all, words, in * SLOT + GAP, rows * SLOT / 2 - 8, circuit, (in - 1) * SLOT, (rows - 1) * SLOT);
    }

    /** Things in rows, from the upper left on. */
    private static final class Rows {
        private final int columns, rows, left;
        private final List<Slot> slots = new ArrayList<>();
        private boolean empty;

        Rows(int columns, int rows, int left) {
            this.columns = columns;
            this.rows = rows;
            this.left = left;
        }

        void add(Role role, List<Stack> options, List<Text> hint) {
            empty |= options.isEmpty();
            int at = slots.size();
            if (at < columns * rows)
                slots.add(new Slot(role, left + at % columns * SLOT, at / columns * SLOT, options, hint));
        }
    }

    private static Shown mining(Mining.Known r) {
        Rows left = new Rows(3, 1, 0);
        left.add(Role.IN, List.of(r.probe()), List.of(Text.of(SAYS + "space_elevator.jei.breaks", Math.round(r.breaks() * 100) + "%")));
        left.add(Role.IN, List.of(r.rock()), List.of());
        return shown(r.id(), left, r.made(), List.of(Text.of(SAYS + "collider.jei.info", Amounts.brief(r.energy()), seconds(r.time()))), r.circuit(), 3, 2, 1);
    }

    // ── what happens in the world ──

    private static Stack stack(String id, long count) {
        Key key = Hub.items.named(id);
        return key == null ? null : new Stack(key, count);
    }

    private static void world(List<Shown> to, String id, List<List<Stack>> in, List<Stack> there, List<Stack> made, Text words) {
        Rows left = new Rows(4, 2, 0);
        in.forEach(options -> left.add(Role.IN, options, List.of()));
        there.forEach(each -> left.add(Role.KEPT, each == null ? List.of() : List.of(each), List.of()));
        List<Stack> out = new ArrayList<>(made);
        out.removeIf(java.util.Objects::isNull);
        Shown shown = shown("world/" + id, left, out, List.of(words), 0, 4, 3, 2);
        if (shown != null)
            to.add(shown);
    }

    private static List<List<Stack>> just(Stack... each) {
        List<List<Stack>> out = new ArrayList<>();
        for (Stack stack : each)
            out.add(stack == null ? List.of() : List.of(stack));
        return out;
    }

    private static Text words(String scene) {
        return Text.of(SAYS + "world." + scene);
    }

    private static List<Shown> world() {
        List<Shown> out = new ArrayList<>();
        Stack black = stack(ID + "black_hole", 1), white = stack(ID + "white_hole", 1), blast = stack("minecraft:tnt", 1), collector = stack(ID + "graviton_collector", 1), chaos = stack(ID + "chaos_matter", 1);
        for (HoleRecipes.Shown each : HoleRecipes.shown())
            if (each.blast())
                world(out, each.id(), each.in(), Collections.singletonList(blast), each.out(), words("scene.blast"));
            else
                world(out, each.id(), each.in(), Collections.singletonList(each.white() ? white : black), each.out(), words("scene.drop"));
        Stack fluix = stack("ae2:fluix_block", 1);
        world(out, "black_hole_blown", just(black), List.of(blast, collector), java.util.Arrays.asList(chaos, new Stack(Gravitons.graviton(), Settings.HOLE_BLAST_GRAVITONS.whole())), words("scene.blown"));
        world(out, "white_hole_blown", just(white), List.of(blast, collector), java.util.Arrays.asList(chaos, new Stack(Gravitons.antigraviton(), Settings.HOLE_BLAST_GRAVITONS.whole())), words("scene.blown"));
        world(out, "black_hole_growth", just(black), List.of(), growth("gravity", Gravitons.graviton()), words("scene.growth"));
        world(out, "white_hole_growth", just(white), List.of(), growth("antigravity", Gravitons.antigraviton()), words("scene.growth"));
        world(out, "paradox_seed", just(stack(ID + "paradox_crystal_seed", 1), fluix), java.util.Arrays.asList(black, white), Collections.singletonList(stack(ID + "almost_flawless_budding_paradox", 1)), words("scene.seed"));
        world(out, "budding_paradox", just(stack(ID + "almost_flawless_budding_paradox", 1)), List.of(), growth("paradox", null), words("scene.budding"));
        return out;
    }

    private static List<Stack> growth(String of, Key lets) {
        List<Stack> out = new ArrayList<>();
        for (String size : List.of("small_%s_bud", "medium_%s_bud", "large_%s_bud", "%s_cluster"))
            out.add(stack(ID + String.format(Locale.ROOT, size, of), 1));
        out.add(lets != null ? new Stack(lets, Settings.HOLE_STAGE_GRAVITONS.whole()) : stack("ae2:fluix_block", 1));
        return out;
    }
}
