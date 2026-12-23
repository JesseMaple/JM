package com.main.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.main.model.Contact;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public class FileContactRepository implements ContactRepository {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path path;

    public FileContactRepository(String filepath) {
        this.path = Path.of(filepath);
    }

    @Override
    public List<Contact> findAll() {
        if (Files.notExists(path)) return new ArrayList<>();
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(r);
            if (root == null || !root.isJsonArray()) return new ArrayList<>();
            List<Contact> list = new ArrayList<>();
            for (JsonElement el : root.getAsJsonArray()) {
                if (!el.isJsonObject()) continue;
                JsonObject o = el.getAsJsonObject();
                String name = getString(o, "name");
                String gender = getString(o, "gender");
                List<String> numbers = getStrings(o, "numbers");
                List<String> addresses = getStrings(o, "addresses");
                List<String> emails = getStrings(o, "emails");
                List<String> tags = getStrings(o, "tags");

                // 兼容旧版 { "name": "...", "number": "..." } 的数据
                if (numbers.isEmpty()) {
                    String legacy = getString(o, "number");
                    if (!legacy.isEmpty()) numbers.add(legacy);
                }
                list.add(new Contact(name, gender, numbers, addresses, emails, tags));
            }
            return list;
        } catch (Exception e) {
            System.err.println("Failed to load contacts: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private static String getString(JsonObject o, String field) {
        if (!o.has(field) || o.get(field).isJsonNull()) return "";
        JsonElement el = o.get(field);
        return el.isJsonPrimitive() ? el.getAsString() : "";
    }

    private static List<String> getStrings(JsonObject o, String field) {
        List<String> out = new ArrayList<>();
        if (!o.has(field) || !o.get(field).isJsonArray()) return out;
        JsonArray arr = o.getAsJsonArray(field);
        for (JsonElement el : arr) {
            if (el != null && el.isJsonPrimitive()) {
                String s = el.getAsString();
                if (s != null && !s.isBlank()) out.add(s);
            }
        }
        return out;
    }

    @Override
    public void saveAll(List<Contact> contacts) {
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(contacts, w);
            }
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            System.err.println("Failed to save contacts: " + e.getMessage());
        }
    }
}
