package com.lumina.bridge.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Map;

/** Data files as {@link Data}. A list holds only objects. */
public final class Json {
    private Json() {
    }

    public static Data read(JsonObject in) {
        Data out = new Data();
        for (Map.Entry<String, JsonElement> each : in.entrySet()) {
            JsonElement value = each.getValue();
            String name = each.getKey();
            if (value.isJsonObject()) {
                out.put(name, read(value.getAsJsonObject()));
            } else if (value.isJsonArray()) {
                DataList list = new DataList();
                for (JsonElement one : value.getAsJsonArray())
                    if (one.isJsonObject())
                        list.add(read(one.getAsJsonObject()));
                out.put(name, list);
            } else if (value.isJsonPrimitive()) {
                if (value.getAsJsonPrimitive().isBoolean())
                    out.putBoolean(name, value.getAsBoolean());
                else if (value.getAsJsonPrimitive().isString())
                    out.putString(name, value.getAsString());
                else if (value.getAsDouble() == Math.rint(value.getAsDouble()))
                    out.putLong(name, value.getAsLong());
                else
                    out.putDouble(name, value.getAsDouble());
            }
        }
        return out;
    }
}
