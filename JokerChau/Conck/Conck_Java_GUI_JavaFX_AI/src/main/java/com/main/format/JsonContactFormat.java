package com.main.format;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.main.api.ContactFormat;
import com.main.model.Contact;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 内置 JSON 格式插件。 */
public class JsonContactFormat implements ContactFormat {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    @Override
    public String id() {
        return "json";
    }

    @Override
    public String displayName() {
        return "JSON";
    }

    @Override
    public List<String> extensions() {
        return List.of("json");
    }

    @Override
    public byte[] exportContacts(List<Contact> contacts) {
        return GSON.toJson(contacts).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public List<Contact> importContacts(byte[] content) {
        if (content == null) return null;
        return parse(new String(content, StandardCharsets.UTF_8));
    }

    private static List<Contact> parse(String text) {
        if (text == null || text.isBlank()) return null;
        JsonElement root;
        try {
            root = JsonParser.parseString(text);
        } catch (Exception e) {
            return null;
        }
        if (root == null || !root.isJsonArray()) return null;

        JsonArray array = root.getAsJsonArray();
        List<Contact> result = new ArrayList<>();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) return null;
            JsonObject obj = element.getAsJsonObject();

            if (!obj.has("name") || !obj.get("name").isJsonPrimitive()
                    || !obj.get("name").getAsJsonPrimitive().isString()) {
                return null;
            }
            String name = obj.get("name").getAsString().trim();
            if (name.isEmpty()) return null;

            String gender = "";
            if (obj.has("gender") && !obj.get("gender").isJsonNull()) {
                if (!obj.get("gender").isJsonPrimitive()
                        || !obj.get("gender").getAsJsonPrimitive().isString()) {
                    return null;
                }
                gender = obj.get("gender").getAsString().trim();
            }

            List<String> numbers = readStringArray(obj, "numbers");
            List<String> addresses = readStringArray(obj, "addresses");
            List<String> emails = readStringArray(obj, "emails");
            List<String> tags = readStringArray(obj, "tags");
            if (numbers == null || addresses == null || emails == null || tags == null) return null;

            // 兼容旧版 { "name": "...", "number": "..." } 格式
            if (numbers.isEmpty() && obj.has("number") && !obj.get("number").isJsonNull()) {
                if (!obj.get("number").isJsonPrimitive()
                        || !obj.get("number").getAsJsonPrimitive().isString()) {
                    return null;
                }
                String legacy = obj.get("number").getAsString().trim();
                if (!legacy.isEmpty()) numbers.add(legacy);
            }

            result.add(new Contact(name, gender, numbers, addresses, emails, tags));
        }
        return result;
    }

    private static List<String> readStringArray(JsonObject obj, String field) {
        List<String> list = new ArrayList<>();
        if (!obj.has(field) || obj.get(field).isJsonNull()) return list;
        JsonElement el = obj.get(field);
        if (!el.isJsonArray()) return null;
        for (JsonElement item : el.getAsJsonArray()) {
            if (item == null || !item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) return null;
            String value = item.getAsString().trim();
            if (!value.isEmpty()) list.add(value);
        }
        return list;
    }
}
