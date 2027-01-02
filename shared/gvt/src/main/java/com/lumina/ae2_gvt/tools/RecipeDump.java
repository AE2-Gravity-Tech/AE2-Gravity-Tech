package com.lumina.ae2_gvt.tools;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Typed;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.recipe.Gather;
import com.lumina.bridge.recipe.Workshop;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Writes every recipe of a pack for the offline benchmark: those {@link PatternGen} makes patterns of, read the same way. {@code items}: names, by their number in the file;
 * each recipe has {@code in} = [count, [item, others…]] and {@code out} = [item, count]. One that comes back unchanged has "container" as a third; {@code rem}: what else
 * stays in the grid. Those of a viewer have their {@code category}, too.
 */
final class RecipeDump implements Gather.Receiver {
    private final Typed.Asker who;
    private final Path path;
    private final Map<Key, Integer> ids = new LinkedHashMap<>();
    private final JsonArray recipes = new JsonArray();
    private final ViewerRecipes viewed = new ViewerRecipes();
    private int same, fromViewer;

    private RecipeDump(Typed.Asker who, Path path) {
        this.who = who;
        this.path = path;
    }

    static void run(Typed.Asker who, String rest) {
        if (who.player() == null) {
            who.fail(Tools.of("viewer.player"));
            return;
        }
        RecipeDump dump = new RecipeDump(who, Tools.file(rest, "recipes.json"));
        for (Workshop.Table each : Tools.game.workshop().tables())
            dump.add(each);
        who.say(Tools.of("dump.begun", dump.recipes.size()));
        Gather.ask(who.player(), dump);
    }

    private int id(Key key) {
        return ids.computeIfAbsent(key, k -> ids.size());
    }

    private JsonArray options(List<Key> of) {
        JsonArray out = new JsonArray();
        for (Key each : of.subList(0, Math.min(Gather.MOST_OPTIONS, of.size())))
            out.add(new JsonPrimitive(id(each)));
        return out;
    }

    private void add(Workshop.Table r) {
        if (ViewerRecipes.isSame(r.grid(), r.made().key())) {
            same++;
            return;
        }
        Map<List<Key>, Integer> in = new LinkedHashMap<>();
        for (List<Key> slot : r.grid())
            if (!slot.isEmpty())
                in.merge(slot, 1, Integer::sum);
        Set<Key> back = new HashSet<>();
        JsonArray left = new JsonArray();
        for (Stack each : r.left())
            if (in.keySet().stream().anyMatch(slot -> slot.get(0).equals(each.key())))
                back.add(each.key());
            else
                left.add(NetworkDump.row(id(each.key()), each.amount()));
        JsonObject json = new JsonObject();
        json.addProperty("id", r.id());
        json.addProperty("type", r.type());
        JsonArray takes = new JsonArray(), makes = new JsonArray();
        in.forEach((slot, n) -> takes.add(back.contains(slot.get(0)) ? NetworkDump.row(n, options(slot), "container") : NetworkDump.row(n, options(slot))));
        makes.add(NetworkDump.row(id(r.made().key()), r.made().amount()));
        json.add("in", takes);
        json.add("out", makes);
        if (left.size() > 0)
            json.add("rem", left);
        recipes.add(json);
    }

    @Override
    public void recipes(List<Gather.Shown> some) {
        for (Gather.Shown r : some) {
            ViewerRecipes.Converted c = viewed.convert(r);
            if (c == null) {
                viewed.left(r.category(), 1);
                continue;
            }
            viewed.made(r.category());
            fromViewer++;
            JsonObject json = new JsonObject();
            if (c.id() != null)
                json.addProperty("id", c.id());
            json.addProperty("type", Tools.game.workshop().type(c.id()));
            json.addProperty("category", r.category());
            JsonArray takes = new JsonArray(), makes = new JsonArray();
            c.in().forEach((slot, n) -> takes.add(NetworkDump.row(n, options(slot))));
            c.out().forEach((key, n) -> makes.add(NetworkDump.row(id(key), n)));
            json.add("in", takes);
            json.add("out", makes);
            recipes.add(json);
        }
    }

    @Override
    public void done(Map<String, Integer> skipped) {
        skipped.forEach(viewed::left);
        JsonArray items = new JsonArray();
        ids.keySet().forEach(key -> items.add(new JsonPrimitive(Tools.name(key))));
        JsonObject out = new JsonObject();
        out.addProperty("format", 3);
        out.add("items", items);
        out.add("recipes", recipes);
        try {
            NetworkDump.write(path, out);
        } catch (IOException e) {
            who.fail(Tools.of("dump.failed", String.valueOf(e.getMessage())));
            return;
        }
        who.say(Tools.of("dump.recipes", recipes.size(), fromViewer, same, path.toAbsolutePath().toString()));
        viewed.summary().forEach(who::say);
    }

    @Override
    public void failed(Text why) {
        who.fail(Tools.of("viewer.failed", why));
    }
}
