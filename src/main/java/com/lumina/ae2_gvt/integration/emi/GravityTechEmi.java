package com.lumina.ae2_gvt.integration.emi;

import java.util.List;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.blocks.Blocks;
import com.lumina.ae2_gvt.client.FactoryRecipeLook;
import com.lumina.ae2_gvt.factory.FactoryCircuits;
import com.lumina.ae2_gvt.collider.GravitonCollider;
import com.lumina.ae2_gvt.elevator.MiningRecipes;
import com.lumina.ae2_gvt.elevator.SpaceElevator;
import com.lumina.ae2_gvt.recipes.ColliderRecipe;
import com.lumina.ae2_gvt.hole.GravityHole;
import com.lumina.ae2_gvt.integration.WorldInteraction;
import com.lumina.ae2_gvt.client.SequencePattern;
import com.lumina.ae2_gvt.integration.WorldScene;
import com.lumina.ae2_gvt.items.Items;
import com.lumina.ae2_gvt.graviton.Gravitons;
import com.lumina.lmb.compat.CircuitNumber;
import com.lumina.lmb.compat.CountedEmiSlot;
import com.lumina.lmb.compat.RecipeNumbers;
import com.lumina.ae2_gvt.recipes.BorrowedRecipes;
import com.lumina.ae2_gvt.recipes.FusionRecipe;
import com.lumina.ae2_gvt.recipes.GravityProcessingRecipe;
import com.lumina.ae2_gvt.recipes.Recipes;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * The 引力加工工廠's and 核融合發生器's recipes in EMI, laid out as in JEI (GravityFactoryJei, FusionJei): the
 * inputs, an arrow, the results and a line or two about them. The machine is the workstation.
 */
@EmiEntrypoint
public class GravityTechEmi implements EmiPlugin {
    private static final EmiRecipeCategory FACTORY = new EmiRecipeCategory(id("gravity_processing"), EmiStack.of(Blocks.GRAVITY_FACTORY.get()));
    private static final EmiRecipeCategory FUSION = new EmiRecipeCategory(id("fusion"), EmiStack.of(Blocks.FUSION_CONTROLLER.get()));
    private static final EmiRecipeCategory COLLIDER = new EmiRecipeCategory(id("graviton_collider"), EmiStack.of(GravitonCollider.CONTROLLER.get()));
    private static final EmiRecipeCategory MINING = new EmiRecipeCategory(id("space_mining"), EmiStack.of(SpaceElevator.ITEM.get()));
    private static final EmiRecipeCategory WORLD = new EmiRecipeCategory(id("world_interaction"), EmiStack.of(GravityHole.BLACK_HOLE_ITEM.get()));
    private static final int SLOT = 18;

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, path);
    }

    @Override
    public void register(EmiRegistry registry) {
        try {
            appeng.api.integrations.emi.EmiStackConverters.register(new KeyConverter(
                    Class.forName("com.moakiee.ae2lt.me.key.LightningKey", false, GravityTechEmi.class.getClassLoader())));
        } catch (ClassNotFoundException e) {
            // AE2 Lightning Tech is not here: no lightning to show
        }
        appeng.api.integrations.emi.EmiStackConverters.register(new KeyConverter(com.lumina.ae2_gvt.graviton.GravitonKey.class));
        // the dispatch marker is no real item: nobody looks it up
        registry.removeEmiStacks(EmiStack.of(com.lumina.ae2_gvt.items.Items.DISPATCH_MARKER.get()));
        registry.addCategory(FACTORY);
        registry.addCategory(FUSION);
        registry.addCategory(COLLIDER);
        registry.addCategory(MINING);
        registry.addCategory(WORLD);
        registry.addRecipeDecorator(GravityTechEmi::decorate);
        WorldInteraction.all(registry.getRecipeManager()).forEach(w -> registry.addRecipe(new World(w)));
        registry.addWorkstation(FACTORY, EmiStack.of(Blocks.GRAVITY_FACTORY.get()));
        registry.addWorkstation(FACTORY, EmiStack.of(Items.CHAOS_MATTER.get()));
        registry.addWorkstation(FUSION, EmiStack.of(Blocks.FUSION_CONTROLLER.get()));
        registry.addWorkstation(COLLIDER, EmiStack.of(GravitonCollider.CONTROLLER.get()));
        registry.addWorkstation(MINING, EmiStack.of(SpaceElevator.ITEM.get()));
        List<RecipeHolder<GravityProcessingRecipe>> factory = new java.util.ArrayList<>(
                registry.getRecipeManager().getAllRecipesFor(Recipes.GRAVITY_PROCESSING.get()));
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level != null)
            factory.addAll(BorrowedRecipes.build(level));
        java.util.Set<Class<?>> converted = new java.util.HashSet<>();
        for (RecipeHolder<GravityProcessingRecipe> r : factory) {
            GravityProcessingRecipe v = r.value();
            // each kind of key a recipe costs can go back into a pattern from its slot (lightning is registered above)
            for (GenericStack cost : v.networkCosts()) {
                Class<?> type = cost.what().getClass();
                if (FactoryRecipeLook.inSlot(cost) && !type.getName().equals("com.moakiee.ae2lt.me.key.LightningKey")
                        && converted.add(type))
                    appeng.api.integrations.emi.EmiStackConverters.register(new KeyConverter(type));
            }
            List<EmiIngredient> in = new java.util.ArrayList<>(ingredients(v.ingredients()));
            for (var fluid : v.fluidIngredients())
                in.add(EmiIngredient.of(java.util.Arrays.stream(fluid.getFluids())
                        .map(s -> EmiStack.of(s.getFluid(), fluid.amount())).toList(), fluid.amount()));
            registry.addRecipe(new FactoryRecipe(r.id(), v, in));
        }
        for (RecipeHolder<FusionRecipe> r : registry.getRecipeManager().getAllRecipesFor(Recipes.FUSION.get())) {
            FusionRecipe v = r.value();
            List<EmiIngredient> in = new java.util.ArrayList<>(ingredients(v.ingredients()));
            java.util.Map<Integer, Component> tips = new java.util.HashMap<>();
            for (GenericStack key : v.keys()) {
                // the key itself, drawn as AE2 draws it (as lightning is): [+] then writes the graviton, not a stand-in item
                in.add(new KeyEmiStack(key.what(), key.amount()));
            }
            registry.addRecipe(new Recipe(FUSION, r.id(), 3, in, v.results(), List.of(Component.translatable("gui.ae2_gvt.fusion.jei.info",
                    RecipeNumbers.compact(v.temperature()), String.format("%.1f", v.time() / 20.0), String.format("%.1f", v.power())))).withTips(tips));
        }
        for (RecipeHolder<ColliderRecipe> r : registry.getRecipeManager().getAllRecipesFor(Recipes.COLLIDER.get())) {
            ColliderRecipe v = r.value();
            registry.addRecipe(new Recipe(COLLIDER, r.id(), 3, ingredients(v.ingredients()), List.of(), List.of(Component.translatable(
                    "gui.ae2_gvt.collider.jei.info", RecipeNumbers.compact(v.energy()), String.format("%.1f", v.time() / 20.0)))).withResults(v.results()));
        }
        for (MiningRecipes.Entry entry : MiningRecipes.list(registry.getRecipeManager())) {
            var v = entry.recipe();
            // no file has these: EMI wants such ids to begin with a slash
            registry.addRecipe(new Recipe(MINING, ResourceLocation.fromNamespaceAndPath(entry.id().getNamespace(), "/" + entry.id().getPath()), 3,
                    List.of(EmiStack.of(v.probe(), v.probes()), EmiStack.of(entry.find().rock(), v.rocks())), entry.outputs().stream().map(out -> ((AEItemKey) out.what()).toStack((int) out.amount())).toList(),
                    List.of(Component.translatable("gui.ae2_gvt.collider.jei.info", RecipeNumbers.compact(v.energy()), String.format("%.1f", entry.time() / 20.0))))
                    .withCircuit(entry.circuit()).withChance(v.breakChance(), "gui.ae2_gvt.space_elevator.jei.breaks"));
        }
    }

    private static List<EmiIngredient> ingredients(List<SizedIngredient> sized) {
        return sized.stream().map(s -> EmiIngredient.of(s.ingredient(), s.count())).toList();
    }

    private static final class Recipe extends BasicEmiRecipe {
        private static final int RESULT_COLUMNS = 3;
        private final int columns, rows;
        private final List<Component> lines;
        private int circuit;
        private double chance;
        private final java.util.Map<Integer, Component> tips = new java.util.HashMap<>();

        Recipe(EmiRecipeCategory category, ResourceLocation id, int columns, List<EmiIngredient> in, List<ItemStack> results, List<Component> lines) {
            super(category, id, columns * SLOT + 30 + RESULT_COLUMNS * SLOT, 3 * SLOT + lines.size() * 10 + 2);
            this.columns = columns;
            this.rows = 3;
            this.lines = lines;
            inputs.addAll(in);
            results.forEach(s -> outputs.add(EmiStack.of(s, s.getCount())));
        }

        /** Results that are no items: as the keys themselves, so that [+] writes those into the pattern. */
        Recipe withResults(List<GenericStack> results) {
            results.forEach(s -> outputs.add(new KeyEmiStack(s.what(), s.amount())));
            return this;
        }

        /** In the place after the inputs. */
        Recipe withCircuit(int number) {
            circuit = number;
            return this;
        }

        /** On the first input, which it may use up; {@code tip} says so. */
        Recipe withChance(double of, String tip) {
            chance = of;
            if (of > 0)
                tips.put(0, Component.translatable(tip, RecipeNumbers.percent(of)));
            return this;
        }

        /** What the slots of some inputs say besides what they hold (by input index). */
        Recipe withTips(java.util.Map<Integer, Component> by) {
            tips.putAll(by);
            return this;
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            for (int i = 0; i < inputs.size(); i++) {
                var slot = widgets.add(new CountedEmiSlot(inputs.get(i), (i % columns) * SLOT, (i / columns) * SLOT));
                if (tips.containsKey(i))
                    slot.appendTooltip(tips.get(i));
            }
            if (chance > 0)
                widgets.addDrawable(1, 1, 16, 16, (g, mouseX, mouseY, delta) -> RecipeNumbers.drawChance(g, chance, 0, 0));
            if (circuit > 0) {
                int x = (inputs.size() % columns) * SLOT + 1, y = (inputs.size() / columns) * SLOT + 1;
                widgets.addDrawable(x, y, 16, 16, (g, mouseX, mouseY, delta) -> CircuitNumber.draw(g, 0, 0, circuit));
                widgets.addTooltipText(CircuitNumber.tooltip(circuit), x, y, 16, 16);
            }
            int arrow = columns * SLOT + 3;
            widgets.addTexture(EmiTexture.EMPTY_ARROW, arrow, (rows * SLOT - 17) / 2);
            for (int i = 0; i < outputs.size(); i++)
                widgets.add(new CountedEmiSlot(outputs.get(i), arrow + 27 + (i % RESULT_COLUMNS) * SLOT, (i / RESULT_COLUMNS) * SLOT)).recipeContext(this);
            for (int i = 0; i < lines.size(); i++) {
                Component line = lines.get(i);
                widgets.addDrawable(0, rows * SLOT + 2 + i * 10, getDisplayWidth(), 10,
                        (g, mouseX, mouseY, delta) -> RecipeNumbers.drawLine(g, line, 0, 0, getDisplayWidth(), 0xFF404040));
            }
        }
    }

    /** A factory recipe drawn as the factory's GUI ({@link FactoryRecipeLook}). */
    private static final class FactoryRecipe extends BasicEmiRecipe {
        private final ResourceLocation holderId;
        private final GravityProcessingRecipe recipe;
        private final int materials;    // inputs that are materials: the costs follow them, drawn after what is kept
        private final List<EmiIngredient> kept;

        FactoryRecipe(ResourceLocation id, GravityProcessingRecipe recipe, List<EmiIngredient> in) {
            super(FACTORY, id, FactoryRecipeLook.WIDTH, FactoryRecipeLook.HEIGHT);
            this.holderId = id;
            this.recipe = recipe;
            this.kept = recipe.catalysts().stream().map(c -> EmiIngredient.of(c)).toList();
            inputs.addAll(in);
            materials = in.size();
            // lightning, data streams and the like are inputs too, so EMI's [+] writes them into the pattern
            for (var cost : recipe.networkCosts())
                if (FactoryRecipeLook.inSlot(cost))
                    inputs.add(new KeyEmiStack(cost.what(), cost.amount()));
            recipe.results().forEach(s -> outputs.add(EmiStack.of(s, s.getCount())));
            recipe.fluidResults().forEach(f -> outputs.add(EmiStack.of(f.getFluid(), f.getAmount())));
            catalysts.addAll(kept);
            // paid from the network and shown as text: U on them still finds the recipe
            if (recipe.gravitons() > 0)
                catalysts.add(EmiStack.of(Gravitons.GRAVITON.get()));
            if (recipe.antigravitons() > 0)
                catalysts.add(EmiStack.of(Gravitons.ANTIGRAVITON.get()));
        }

        private static int x(int left, int i) {
            return left + (i % FactoryRecipeLook.COLUMNS) * FactoryRecipeLook.SLOT - 1;
        }

        private static int y(int i) {
            return FactoryRecipeLook.SLOT_Y + (i / FactoryRecipeLook.COLUMNS) * FactoryRecipeLook.SLOT - 1;
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int circuit = FactoryCircuits.of(holderId);
            widgets.addDrawable(0, 0, FactoryRecipeLook.WIDTH, FactoryRecipeLook.HEIGHT,
                    (g, mouseX, mouseY, delta) -> FactoryRecipeLook.draw(g, recipe, circuit, FactoryRecipeLook::inSlot, false));
            if (circuit > 0)
                widgets.addTooltipText(CircuitNumber.tooltip(circuit), FactoryRecipeLook.CIRCUIT_X, FactoryRecipeLook.CIRCUIT_Y, 16, 16);
            if (!recipe.networkCosts().isEmpty())
                widgets.addTooltipText(FactoryRecipeLook.networkTooltip(recipe), FactoryRecipeLook.INPUT_X,
                        FactoryRecipeLook.LINE_Y - 1, FactoryRecipeLook.WIDTH - 2 * FactoryRecipeLook.INPUT_X, 11);
            // items, then fluids, then what is kept, in the input slots
            int at = 0;
            for (EmiIngredient in : inputs.subList(0, materials)) {
                if (at >= FactoryRecipeLook.SLOTS)
                    break;
                widgets.add(new CountedEmiSlot(in, x(FactoryRecipeLook.INPUT_X, at), y(at))).drawBack(false);
                at++;
            }
            for (EmiIngredient keep : kept) {
                if (at >= FactoryRecipeLook.SLOTS)
                    break;
                int left = x(FactoryRecipeLook.INPUT_X, at) + 1, top = y(at) + 1;
                widgets.add(new CountedEmiSlot(keep, left - 1, top - 1)).drawBack(false)
                        .appendTooltip(Component.translatable("gui.ae2_gvt.factory.jei.kept"));
                widgets.addDrawable(left, top, 16, 16, (g, mouseX, mouseY, delta) -> FactoryRecipeLook.drawKept(g, 0, 0));
                at++;
            }
            // lightning and the like go in the slots too, as the factory takes them from there: a pattern then carries them
            for (var cost : recipe.networkCosts()) {
                if (!FactoryRecipeLook.inSlot(cost) || at >= FactoryRecipeLook.SLOTS)
                    continue;
                widgets.add(new CountedEmiSlot(new KeyEmiStack(cost.what(), cost.amount()), x(FactoryRecipeLook.INPUT_X, at), y(at)))
                        .drawBack(false);
                at++;
            }
            for (int i = 0; i < outputs.size() && i < FactoryRecipeLook.SLOTS; i++)
                widgets.add(new CountedEmiSlot(outputs.get(i), x(FactoryRecipeLook.OUTPUT_X, i), y(i)))
                        .drawBack(false).recipeContext(this);
        }
    }

    /**
     * A button in the corner of every recipe that makes a sequence pattern of it ({@link SequencePattern}): every material in the
     * place the recipe has it, one item each, with the GUI slot of that place. Greyed while the pattern terminal is not open.
     */
    private static void decorate(dev.emi.emi.api.recipe.EmiRecipe recipe, WidgetHolder widgets) {
        if (recipe.getInputs().isEmpty() || recipe.getOutputs().isEmpty()) {
            return;
        }
        int x = recipe.getDisplayWidth() - 13, y = recipe.getDisplayHeight() - 13;
        widgets.addButton(x, y, 12, 12, 0, 0, SequencePattern.TEXTURE, () -> SequencePattern.terminal() != null,
                (mouseX, mouseY, button) -> fillSequence(recipe));
        widgets.addTooltipText(List.of(SequencePattern.tooltip()), x, y, 12, 12);
    }

    private static void fillSequence(dev.emi.emi.api.recipe.EmiRecipe recipe) {
        List<GenericStack> inputs = new java.util.ArrayList<>();
        for (dev.emi.emi.api.stack.EmiIngredient in : recipe.getInputs()) {
            inputs.add(in.isEmpty() ? null : stackOf(in.getEmiStacks().get(0)));
        }
        while (!inputs.isEmpty() && inputs.get(inputs.size() - 1) == null) {
            inputs.remove(inputs.size() - 1);
        }
        List<GenericStack> outputs = new java.util.ArrayList<>();
        for (EmiStack out : recipe.getOutputs()) {
            GenericStack s = stackOf(out);
            if (s != null) {
                outputs.add(s);
            }
        }
        ItemStack machine = ItemStack.EMPTY;
        for (dev.emi.emi.api.stack.EmiIngredient station : dev.emi.emi.api.EmiApi.getRecipeManager().getWorkstations(recipe.getCategory())) {
            if (!station.isEmpty() && !station.getEmiStacks().get(0).getItemStack().isEmpty()) {
                machine = station.getEmiStacks().get(0).getItemStack().copyWithCount(1);
                break;
            }
        }
        SequencePattern.open(new SequencePattern.Request(inputs, outputs, machine));
    }

    private static @org.jetbrains.annotations.Nullable GenericStack stackOf(EmiStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack instanceof KeyEmiStack key) {
            return new GenericStack(key.key(), key.getAmount());
        }
        if (stack.getKey() instanceof net.minecraft.world.level.material.Fluid fluid) {
            return new GenericStack(appeng.api.stacks.AEFluidKey.of(new net.neoforged.neoforge.fluids.FluidStack(
                    fluid.builtInRegistryHolder(), 1, stack.getComponentChanges())), stack.getAmount());
        }
        return com.lumina.ae2_gvt.client.ViewerKeys.real(GenericStack.fromItemStack(stack.getItemStack()));
    }

    /** What happens in the world ({@link WorldInteraction}), pictured as in JEI (WorldScene). */
    private static final class World extends BasicEmiRecipe {
        private final WorldInteraction w;
        private final WorldScene.Layout layout;

        World(WorldInteraction w) {
            super(WORLD, w.id(), WorldScene.WIDTH, WorldScene.HEIGHT);
            this.w = w;
            this.layout = WorldScene.of(w);
            w.inputs().forEach(s -> inputs.add(EmiStack.of(s, s.getCount())));
            w.conditions().forEach(s -> catalysts.add(EmiStack.of(s)));
            w.outputs().forEach(s -> outputs.add(EmiStack.of(s, s.getCount())));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addDrawable(0, 0, WorldScene.WIDTH, WorldScene.HEIGHT, (g, mouseX, mouseY, delta) -> WorldScene.draw(g, layout));
            for (WorldScene.Slot s : layout.slots()) {
                switch (s.part()) {
                    case INPUT -> widgets.add(new CountedEmiSlot(inputs.get(s.index()), s.x(), s.y()));
                    case CONDITION -> widgets.add(new CountedEmiSlot(catalysts.get(s.index()), s.x(), s.y()));
                    case OUTPUT -> widgets.add(new CountedEmiSlot(outputs.get(s.index()), s.x(), s.y())).recipeContext(this);
                }
            }
            for (WorldScene.Icon i : layout.icons())
                if (i.tip() != null)
                    widgets.addTooltipText(List.of(i.tip()), i.x(), i.y(), i.sprite().w, i.sprite().h);
            if (layout.ring() != null)
                widgets.addTooltipText(List.of(layout.ring().tip()), layout.ring().x(), layout.ring().y(), layout.ring().w(), layout.ring().h());
        }
    }
}
