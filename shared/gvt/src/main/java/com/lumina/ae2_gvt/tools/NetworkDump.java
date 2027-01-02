package com.lumina.ae2_gvt.tools;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.lumina.bridge.content.Typed;
import com.lumina.bridge.key.Key;
import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.model.StockSnapshot;
import com.lumina.twinstar.network.NetworkEngine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Writes what the engine itself works on, for the offline benchmark: one file for each network with a hub, the second network-2.json. {@code items}: names, by the engine's
 * number; {@code patterns}: {id, where, priority, subst, in: [[item, amount, kind, durability, [alternatives…]]…], out: [[item, amount, byproduct]…]}; {@code stock}:
 * [[item, amount]…]; {@code infinite}: [item…]. Amounts are strings, as they can be larger than a long.
 */
final class NetworkDump {
    private NetworkDump() {
    }

    static void run(Typed.Asker who, String rest) {
        List<NetworkEngine> all = NetworkEngine.withHub();
        if (all.isEmpty())
            who.fail(Tools.of("no_hub"));
        for (int n = 0; n < all.size(); n++) {
            Snapshot snap = all.get(n).snapshot();
            if (snap == null) {
                who.fail(Tools.of("dump.unbuilt", n + 1));
                continue;
            }
            Path path = Tools.file(rest, "network.json");
            if (n > 0) {        // network.json → network-2.json
                String name = path.getFileName().toString();
                int dot = name.lastIndexOf('.');
                path = path.resolveSibling(dot < 0 ? name + "-" + (n + 1) : name.substring(0, dot) + "-" + (n + 1) + name.substring(dot));
            }
            boolean current = all.get(n).isUpToDate();
            try {
                write(path, json(all.get(n), snap));
                who.say(Tools.of(current ? "dump.network" : "dump.network.old", snap.itemCount(), snap.version(), path.toAbsolutePath().toString()));
            } catch (IOException e) {
                who.fail(Tools.of("dump.failed", String.valueOf(e.getMessage())));
            }
        }
    }

    static void write(Path path, JsonObject json) throws IOException {
        if (path.toAbsolutePath().getParent() != null)
            Files.createDirectories(path.toAbsolutePath().getParent());
        Files.write(path, new GsonBuilder().create().toJson(json).getBytes(StandardCharsets.UTF_8));
    }

    static JsonArray row(Object... values) {
        JsonArray out = new JsonArray();
        for (Object each : values)
            out.add(each instanceof JsonArray list ? list : each instanceof Number n ? new JsonPrimitive(n) : each instanceof Boolean b ? new JsonPrimitive(b) : new JsonPrimitive(String.valueOf(each)));
        return out;
    }

    private static JsonObject json(NetworkEngine engine, Snapshot snap) {
        StockSnapshot stock = engine.stock();       // first of all: it gives numbers to things no pattern has
        JsonArray patterns = new JsonArray(), stocked = new JsonArray(), infinite = new JsonArray(), items = new JsonArray();
        for (int p = 0; p < snap.patternCount(); p++)
            if (snap.pattern(p) != null)
                patterns.add(pattern(snap.pattern(p)));
        for (int i = 0; i < stock.size(); i++) {
            if (stock.isInfinite(i))
                infinite.add(new JsonPrimitive(i));
            if (stock.stock(i).signum() > 0)
                stocked.add(row(i, stock.stock(i).bigValue().toString()));
        }
        for (int i = 0; i < stock.size(); i++) {
            Key key = engine.key(i);
            items.add(new JsonPrimitive(key == null ? "?" : Tools.name(key)));
        }
        JsonObject out = new JsonObject();
        out.addProperty("format", 2);
        out.addProperty("source", "network");
        out.addProperty("version", snap.version());
        out.add("items", items);
        out.add("patterns", patterns);
        out.add("stock", stocked);
        out.add("infinite", infinite);
        return out;
    }

    private static JsonObject pattern(Pattern p) {
        JsonObject json = new JsonObject();
        json.addProperty("id", p.id);
        json.addProperty("where", p.where.name());
        json.addProperty("priority", p.priority);
        json.addProperty("subst", p.allowSubst);
        JsonArray in = new JsonArray(), out = new JsonArray();
        for (int i = 0; i < p.inputCount(); i++) {
            JsonArray others = new JsonArray();
            for (int j = 0; j < p.alternativeCount(i); j++)
                others.add(new JsonPrimitive(p.alternative(i, j)));
            in.add(row(p.inputItem(i), p.inputAmount(i).bigValue().toString(), p.inputKind(i).name(), p.inputDurability(i), others));
        }
        for (int i = 0; i < p.outputCount(); i++)
            out.add(row(p.outputItem(i), p.outputAmount(i).bigValue().toString(), p.isByproduct(i)));
        json.add("in", in);
        json.add("out", out);
        return json;
    }
}
