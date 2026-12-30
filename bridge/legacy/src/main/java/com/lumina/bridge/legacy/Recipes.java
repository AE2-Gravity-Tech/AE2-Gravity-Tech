package com.lumina.bridge.legacy;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lumina.bridge.ModId;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;

import appeng.api.AEApi;
import appeng.api.definitions.IItemDefinition;
import appeng.api.features.IInscriberRecipeBuilder;
import appeng.api.features.InscriberProcessType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

/** The recipes that newer versions read as data, from the list the build makes of the same files. */
public final class Recipes {
    /** Of the crank, as for certus quartz. */
    private static final int TURNS = 4;

    private Recipes() {
    }

    private static List<JsonObject> all() {
        try (Reader in = new InputStreamReader(Recipes.class.getResourceAsStream("/" + ModId.ID + "/recipes.json"), StandardCharsets.UTF_8)) {
            List<JsonObject> out = new ArrayList<>();
            for (JsonElement each : new JsonParser().parse(in).getAsJsonArray())
                out.add(each.getAsJsonObject());
            return out;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** What newer versions' tags are. */
    static void tags() {
        try (Reader in = new InputStreamReader(Recipes.class.getResourceAsStream("/" + ModId.ID + "/tags.json"), StandardCharsets.UTF_8)) {
            for (Map.Entry<String, JsonElement> tag : new JsonParser().parse(in).getAsJsonObject().entrySet())
                for (JsonElement each : tag.getValue().getAsJsonArray())
                    OreDictionary.registerOre(tag.getKey(), stack(each.getAsString(), 1));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The mod's own kinds, by kind. */
    static Map<String, List<com.lumina.bridge.data.Data>> own() {
        try (Reader in = new InputStreamReader(Recipes.class.getResourceAsStream("/" + ModId.ID + "/gvt_recipe.json"), StandardCharsets.UTF_8)) {
            Map<String, List<com.lumina.bridge.data.Data>> out = new java.util.HashMap<>();
            for (JsonElement each : new JsonParser().parse(in).getAsJsonArray())
                out.computeIfAbsent(each.getAsJsonObject().get("kind").getAsString(), k -> new ArrayList<>()).add(com.lumina.bridge.data.Json.read(each.getAsJsonObject()));
            return out;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final Map<String, ItemStack> PARTS = new java.util.HashMap<>();

    /** Whether it is what a recipe calls so. */
    static boolean is(ItemStack stack, String name) {
        if (name.startsWith("ore:")) {
            for (int id : OreDictionary.getOreIDs(stack))
                if (OreDictionary.getOreName(id).equals(name.substring(4)))
                    return true;
            return false;
        }
        ItemStack is = PARTS.computeIfAbsent(name, n -> (ItemStack) part(n));
        return stack.getItem() == is.getItem() && (is.getItemDamage() == OreDictionary.WILDCARD_VALUE || is.getItemDamage() == stack.getItemDamage());
    }

    private static String type(JsonObject recipe) {
        return recipe.get("type").getAsString();
    }

    /** "ore:" a name of the ore dictionary, "ae2:" a method of one of AE2's lists, otherwise an item. */
    private static Object part(String name) {
        if (name.startsWith("ore:"))
            return name.substring(4);
        if (name.startsWith("ae2:"))
            return ae2(name.substring(4));
        return stack(name, 1);
    }

    private static ItemStack stack(String name, int count) {
        Key key = LegacyItems.INSTANCE.named(name);
        if (key == null)
            throw new IllegalStateException("a recipe needs " + name);
        return name.equals("minecraft:coal") ? coal() : key.handle(Keys.ItemHandle.class).toStack(count);
    }

    //? if >=1.8 {
    private static ItemStack coal() {
        return new ItemStack(net.minecraft.init.Items.COAL, 1, OreDictionary.WILDCARD_VALUE);
    }

    private static IRecipe shaped(ItemStack made, Object[] laid) {
        return new ShapedOreRecipe(null, made, laid);
    }

    private static IRecipe shapeless(ItemStack made, Object[] in) {
        return new ShapelessOreRecipe(null, made, in);
    }
    //?} else {
    /*private static ItemStack coal() {
        return new ItemStack(net.minecraft.init.Items.coal, 1, OreDictionary.WILDCARD_VALUE);
    }

    private static IRecipe shaped(ItemStack made, Object[] laid) {
        return new ShapedOreRecipe(made, laid);
    }

    private static IRecipe shapeless(ItemStack made, Object[] in) {
        return new ShapelessOreRecipe(made, in);
    }
    *///?}

    private static ItemStack ae2(String name) {
        String[] at = name.split("\\.");
        try {
            Object definitions = AEApi.instance().definitions();
            Object list = appeng.api.definitions.IDefinitions.class.getMethod(at[0]).invoke(definitions);
            for (Class<?> kind : list.getClass().getInterfaces())
                for (Method method : kind.getMethods())
                    if (method.getName().equals(at[1]) && method.getParameterCount() == 0)
                        return ((IItemDefinition) method.invoke(list)).maybeStack(1).get();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name, e);
        }
        throw new IllegalStateException("AE2 has no " + name);
    }

    /** For the crafting table, by name. */
    static void crafting(java.util.function.BiConsumer<String, IRecipe> to) {
        for (JsonObject recipe : all()) {
            ItemStack made = stack(recipe.get("result").getAsString(), recipe.get("count").getAsInt());
            if (type(recipe).endsWith("crafting_shaped")) {
                List<Object> laid = new ArrayList<>();
                for (JsonElement row : recipe.getAsJsonArray("pattern"))
                    laid.add(row.getAsString());
                for (Map.Entry<String, JsonElement> each : recipe.getAsJsonObject("key").entrySet()) {
                    laid.add(each.getKey().charAt(0));
                    laid.add(part(each.getValue().getAsString()));
                }
                to.accept(recipe.get("name").getAsString(), shaped(made, laid.toArray()));
            } else if (type(recipe).endsWith("crafting_shapeless")) {
                List<Object> in = new ArrayList<>();
                for (JsonElement each : (JsonArray) recipe.get("ingredients"))
                    in.add(part(each.getAsString()));
                to.accept(recipe.get("name").getAsString(), shapeless(made, in.toArray()));
            }
        }
    }

    /** AE2's inscriber; what it does here only with something on top or below, the grindstone does, as with AE2's own crystals. */
    static void inscriber() {
        for (JsonObject recipe : all()) {
            if (!type(recipe).endsWith("inscriber"))
                continue;
            JsonObject in = recipe.getAsJsonObject("ingredients");
            ItemStack made = stack(recipe.get("result").getAsString(), recipe.get("count").getAsInt());
            if (!in.has("top") && !in.has("bottom")) {
                for (ItemStack each : stacks(in.get("middle").getAsString()))
                    grind(each, made);
                continue;
            }
            IInscriberRecipeBuilder builder = AEApi.instance().registries().inscriber().builder()
                    .withInputs(stacks(in.get("middle").getAsString())).withOutput(made)
                    .withProcessType(process(recipe.get("mode").getAsString()));
            if (in.has("top"))
                builder.withTopOptional(stacks(in.get("top").getAsString()).get(0));
            if (in.has("bottom"))
                builder.withBottomOptional(stacks(in.get("bottom").getAsString()).get(0));
            AEApi.instance().registries().inscriber().addRecipe(builder.build());
        }
    }

    private static void grind(ItemStack in, ItemStack made) {
        //? if >=1.8 {
        AEApi.instance().registries().grinder().addRecipe(AEApi.instance().registries().grinder().builder().withInput(in).withOutput(made).withTurns(TURNS).build());
        //?} else {
        /*AEApi.instance().registries().grinder().addRecipe(in, made, TURNS);
        *///?}
    }

    /** AE2 writes it large in one version and small in the other. */
    private static InscriberProcessType process(String mode) {
        for (InscriberProcessType each : InscriberProcessType.values())
            if (each.name().equalsIgnoreCase(mode))
                return each;
        throw new IllegalStateException(mode);
    }

    private static List<ItemStack> stacks(String name) {
        Object part = part(name);
        return part instanceof String ore ? OreDictionary.getOres(ore) : Collections.singletonList((ItemStack) part);
    }
}
