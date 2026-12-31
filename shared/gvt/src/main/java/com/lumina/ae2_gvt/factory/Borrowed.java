package com.lumina.ae2_gvt.factory;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.bridge.Platform;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Other mods' recipes as the factories', as the files of the kind "factory_borrow" say: which kind they take over, where in its files the materials and
 * results are, and what a run costs. They are read as the other mod writes them, so nothing of it is touched and what data packs change is followed. One with
 * a part that cannot be read is left out whole, never run with a material missing; so are results of this mod, which have recipes of their own.
 */
final class Borrowed {
    /** A hundred ticks, the usual run, of a full buffer. */
    private static final double MOST_ENERGY = 1_000_000_000;
    private static final long FE_A_GRAVITON = 1000, USUAL_ENERGY = 2000;

    /** It cannot be done here. */
    private static final class Unreadable extends RuntimeException {
        Unreadable(String why) {
            super(why, null, false, false);
        }
    }

    private Borrowed() {
    }

    /** As the factories' own files are. */
    static List<Data> read(Platform platform) {
        List<Data> out = new ArrayList<>();
        Map<String, List<JsonObject>> kinds = new java.util.TreeMap<>();
        for (JsonObject kind : platform.files("factory_borrow"))
            kinds.computeIfAbsent(kind.get("from").getAsString(), k -> new ArrayList<>()).add(kind);
        kinds.forEach((from, ways) -> {
            for (JsonObject recipe : platform.others(from))
                for (JsonObject way : ways) {
                    if (!applies(way, recipe))
                        continue;
                    try {
                        Data made = convert(platform, way, recipe);
                        if (made != null)
                            out.add(made);
                    } catch (RuntimeException e) {
                        platform.warn("the gravity factories cannot do " + recipe.get("id") + ": " + e, null);
                    }
                    break;
                }
        });
        platform.log("the gravity factories borrow " + out.size() + " recipes");
        return out;
    }

    private static List<String> names(JsonObject of, String field) {
        List<String> out = new ArrayList<>();
        if (of.has(field))
            of.getAsJsonArray(field).forEach(each -> out.add(each.getAsString()));
        return out;
    }

    private static boolean applies(JsonObject way, JsonObject recipe) {
        if (way.has("when"))
            for (Map.Entry<String, JsonElement> wanted : way.getAsJsonObject("when").entrySet())
                if (find(recipe, wanted.getKey()).stream().noneMatch(e -> e.isJsonPrimitive() && e.getAsString().equals(wanted.getValue().getAsString())))
                    return false;
        return names(way, "has").stream().noneMatch(path -> find(recipe, path).isEmpty()) && names(way, "unless").stream().allMatch(path -> find(recipe, path).isEmpty());
    }

    /** What is at that path; a list on the way is searched in every element. */
    static List<JsonElement> find(JsonElement from, String path) {
        List<JsonElement> found = List.of(from);
        for (String name : path.split("\\.")) {
            List<JsonElement> next = new ArrayList<>();
            for (JsonElement at : found)
                for (JsonElement e : all(at))
                    if (e.isJsonObject() && e.getAsJsonObject().has(name) && !e.getAsJsonObject().get(name).isJsonNull())
                        next.add(e.getAsJsonObject().get(name));
            found = next;
        }
        return found;
    }

    private static List<JsonElement> all(JsonElement of) {
        if (!of.isJsonArray())
            return List.of(of);
        List<JsonElement> out = new ArrayList<>();
        of.getAsJsonArray().forEach(out::add);
        return out;
    }

    // ── one of them ──

    private static @Nullable Data convert(Platform platform, JsonObject way, JsonObject recipe) {
        DataList in = new DataList(), kept = new DataList(), keys = new DataList(), out = new DataList();
        boolean alternatives = way.has("alternatives") && way.get("alternatives").getAsBoolean();
        // each field is one ingredient there, and a list in it a choice
        for (String field : names(way, "items"))
            for (JsonElement each : alternatives ? find(recipe, field) : entries(recipe, field))
                in.add(material(each, alternatives ? 1 : amount(each)));
        for (String field : names(way, "keep"))
            for (JsonElement each : alternatives ? find(recipe, field) : entries(recipe, field))
                kept.add(material(each, 1));
        for (String needed : names(way, "needs"))
            kept.add(new Data().putString("item", needed));
        for (String field : names(way, "fluids"))
            for (JsonElement each : entries(recipe, field))
                in.add(fluid(platform, each));
        if (way.has("extra_fluids"))
            for (JsonElement each : way.getAsJsonArray("extra_fluids")) {
                JsonObject extra = each.getAsJsonObject();
                if (extra.has("without") && !find(recipe, extra.get("without").getAsString()).isEmpty())
                    continue;
                long amount = number(recipe, extra, extra.has("amount") ? extra.get("amount").getAsLong() : 0);
                if (amount > 0)
                    in.add(new Data().putString("fluid", extra.get("fluid").getAsString()).putLong("count", amount));
            }
        if (way.has("network"))
            for (JsonElement each : way.getAsJsonArray("network")) {
                Data key = cost(platform, each.getAsJsonObject(), recipe);
                if (key != null)
                    keys.add(key);
            }
        for (String field : names(way, "outputs"))
            for (JsonElement each : entries(recipe, field))
                out.add(result(platform, each, false));
        for (String field : names(way, "fluid_outputs"))
            for (JsonElement each : entries(recipe, field))
                out.add(result(platform, each, true));
        if (in.size() == 0 || out.size() == 0)
            return null;
        for (Data each : out)
            if (each.getString("id").startsWith(GravityTech.ID + ":"))
                return null;
        double energy = way.has("energy") ? way.get("energy").getAsDouble() : USUAL_ENERGY;
        List<JsonElement> said = way.has("energy_field") ? find(recipe, way.get("energy_field").getAsString()) : List.of();
        if (!said.isEmpty())
            energy = said.get(0).getAsDouble() * (way.has("energy_scale") ? way.get("energy_scale").getAsDouble() : 1);
        if (energy > MOST_ENERGY)
            return null;    // left out, not run for less
        long each = way.has("fe_per_graviton") ? way.get("fe_per_graviton").getAsLong() : FE_A_GRAVITON, fe = Math.round(energy);
        long gravitons = way.has("gravitons") ? way.get("gravitons").getAsLong() : each <= 0 ? 0 : (fe + each - 1) / each;
        return new Data().putString("id", GravityTech.ID + ":/borrowed/" + recipe.get("id").getAsString().replace(':', '/')).put("ingredients", in).put("catalysts", kept)
                .put("keys", keys).put("results", out).putInt("time", way.has("time") ? way.get("time").getAsInt() : 100).putLong("energy", fe).putLong("gravitons", gravitons)
                .putLong("antigravitons", way.has("antigravitons") ? way.get("antigravitons").getAsLong() : 0);
    }

    /** The entries of a field, which is one or a list of them; empty ones are none. */
    private static List<JsonElement> entries(JsonObject recipe, String field) {
        List<JsonElement> out = new ArrayList<>();
        for (JsonElement value : find(recipe, field))
            for (JsonElement each : all(value))
                if (!each.isJsonObject() || !each.getAsJsonObject().entrySet().isEmpty())
                    out.add(each);
        return out;
    }

    private static long amount(JsonElement entry) {
        if (entry.isJsonObject())
            for (String name : new String[]{"#", "amount", "count"})
                if (entry.getAsJsonObject().has(name))
                    return entry.getAsJsonObject().get(name).getAsLong();
        return 1;
    }

    private static JsonElement body(JsonElement entry) {
        return entry.isJsonObject() && entry.getAsJsonObject().has("ingredient") ? entry.getAsJsonObject().get("ingredient") : entry;
    }

    /** Names of items, those of a group with a "#" before them. */
    private static void names(JsonElement ingredient, List<String> into) {
        if (ingredient.isJsonArray())
            ingredient.getAsJsonArray().forEach(each -> names(each, into));
        else if (ingredient.isJsonPrimitive())
            into.add(ingredient.getAsString());
        else {
            JsonObject in = ingredient.getAsJsonObject();
            boolean plain = !in.has("type") && !in.has("neoforge:ingredient_type") && !in.has("nbt") && !in.has("components");
            if (plain && in.has("item"))
                into.add(in.get("item").getAsString());
            else if (plain && in.has("tag"))
                into.add("#" + in.get("tag").getAsString());
            else if (plain && in.has("id"))
                into.add(in.get("id").getAsString());
            else
                throw new Unreadable("an ingredient " + in);
        }
    }

    private static Data material(JsonElement entry, long amount) {
        List<String> names = new ArrayList<>();
        names(body(entry), names);
        if (names.isEmpty())
            throw new Unreadable("nothing in " + entry);
        return new Data().putString("item", String.join("|", names)).putLong("count", Math.max(1, amount));
    }

    private static Data fluid(Platform platform, JsonElement entry) {
        JsonElement body = body(entry);
        String name = null;
        if (body.isJsonPrimitive())
            name = body.getAsString();
        else if (body.isJsonObject())
            for (String field : new String[]{"fluid", "id", "FluidName", "tag"})
                if (name == null && body.getAsJsonObject().has(field) && body.getAsJsonObject().get(field).isJsonPrimitive())
                    name = (field.equals("tag") ? "#" : "") + body.getAsJsonObject().get(field).getAsString();
        if (name == null || platform.items().fluids(name).isEmpty())
            throw new Unreadable("a fluid " + entry);
        return new Data().putString("fluid", name).putLong("count", entry.isJsonObject() && entry.getAsJsonObject().has("Amount") ? entry.getAsJsonObject().get("Amount").getAsLong() : amount(entry));
    }

    private static Data result(Platform platform, JsonElement entry, boolean fluid) {
        if (!entry.isJsonObject())
            return new Data().putString("id", entry.getAsString()).putInt("count", 1);
        JsonObject in = entry.getAsJsonObject();
        if (in.has("components") || in.has("nbt") || in.has("tag") && in.get("tag").isJsonObject())
            throw new Unreadable("a result " + in);
        String kind = in.has("#t") ? in.get("#t").getAsString() : in.has("#c") ? in.get("#c").getAsString() : fluid ? "ae2:f" : "ae2:i";
        String id = null;
        for (String field : new String[]{"id", "item", "fluid", "FluidName"})
            if (id == null && in.has(field))
                id = in.get(field).getAsString();
        if (id == null && in.has("tag")) {      // the first of them by name, so that every look gives the same
            id = platform.items().all("#" + in.get("tag").getAsString()).stream().map(Key::id).sorted().findFirst().orElse(null);
        }
        if (id == null || !kind.equals("ae2:i") && !kind.equals("ae2:f"))
            throw new Unreadable("a result " + in);
        return new Data().putString("id", id).putLong("count", Math.max(1, in.has("Amount") ? in.get("Amount").getAsLong() : amount(in))).putBoolean("fluid", kind.equals("ae2:f"));
    }

    /** What is used up besides gravitons, as AE2 writes it; "{path}" in it is that field of the recipe, "{path:value}" falls back to the value. */
    private static @Nullable Data cost(Platform platform, JsonObject cost, JsonObject recipe) {
        Data key = new Data();
        for (Map.Entry<String, JsonElement> part : cost.getAsJsonObject("key").entrySet()) {
            String value = part.getValue().getAsString();
            if (value.startsWith("{") && value.endsWith("}")) {
                String[] field = value.substring(1, value.length() - 1).split(":", 2);
                List<JsonElement> found = find(recipe, field[0]);
                if (found.isEmpty() && field.length < 2)
                    return null;    // it costs none
                value = found.isEmpty() ? field[1] : found.get(0).getAsString();
            }
            key.putString(part.getKey(), value);
        }
        long amount = number(recipe, cost, cost.has("amount") ? cost.get("amount").getAsLong() : 1);
        if (amount <= 0)
            return null;
        if (platform.items().read(key) == null)
            throw new Unreadable("a cost " + key);
        return new Data().put("key", key).putLong("#", amount);
    }

    private static long number(JsonObject recipe, JsonObject of, long without) {
        List<JsonElement> found = of.has("amount_field") ? find(recipe, of.get("amount_field").getAsString()) : List.of();
        return found.isEmpty() ? without : found.get(0).getAsLong();
    }
}
