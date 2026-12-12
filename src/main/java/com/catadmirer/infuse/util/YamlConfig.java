package com.catadmirer.infuse.util;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

/**
 * Small YAML document wrapper offering the accessor surface the original plugin used from
 * Bukkit's {@code FileConfiguration}, so the shipped config.yml/recipes.yml/locale files keep
 * working unchanged.
 */
public class YamlConfig {
    private final Path file;
    private Map<String, Object> root = new LinkedHashMap<>();

    public YamlConfig(Path file) {
        this.file = file;
    }

    public Path file() {
        return file;
    }

    public boolean load() {
        if (!Files.isRegularFile(file)) {
            return false;
        }

        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Object loaded = new Yaml().load(reader);
            root = asMap(loaded);
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    public void save() {
        try {
            Files.createDirectories(file.getParent());

            DumperOptions options = new DumperOptions();
            options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
            options.setAllowUnicode(true);
            options.setIndent(2);

            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                new Yaml(options).dump(root, writer);
            }
        } catch (IOException e) {
            com.catadmirer.infuse.Infuse.LOGGER.warn("Could not save {}", file, e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object loaded) {
        if (loaded instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((k, v) -> result.put(String.valueOf(k), v));
            return result;
        }

        return new LinkedHashMap<>();
    }

    public boolean contains(String path) {
        return get(path) != null;
    }

    public Object get(String path) {
        // Flat keys take precedence, matching how the resource files are written
        if (root.containsKey(path)) {
            return root.get(path);
        }

        Object current = root;
        for (String part : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) return null;
            current = map.get(part);
            if (current == null) return null;
        }

        return current;
    }

    @SuppressWarnings("unchecked")
    public void set(String path, Object value) {
        String[] parts = path.split("\\.");

        if (value == null) {
            // Flat key first
            root.remove(path);

            // Then the nested location (player data is stored as uuid -> {slot: key})
            Map<String, Object> current = root;
            for (int i = 0; i < parts.length - 1; i++) {
                Object next = current.get(parts[i]);
                if (!(next instanceof Map<?, ?>)) return;
                current = (Map<String, Object>) next;
            }

            current.remove(parts[parts.length - 1]);

            // Drop sections that became empty so no stale player entries remain
            pruneEmpty(root);
            return;
        }

        if (parts.length == 1) {
            root.put(path, value);
            return;
        }

        Map<String, Object> current = root;
        for (int i = 0; i < parts.length - 1; i++) {
            Object next = current.get(parts[i]);
            if (!(next instanceof Map<?, ?>)) {
                Map<String, Object> created = new LinkedHashMap<>();
                current.put(parts[i], created);
                current = created;
            } else {
                current = (Map<String, Object>) next;
            }
        }

        current.put(parts[parts.length - 1], value);
    }

    /** Removes nested sections that no longer hold any value. */
    @SuppressWarnings("unchecked")
    private static void pruneEmpty(Map<String, Object> map) {
        java.util.Iterator<Map.Entry<String, Object>> iterator = map.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<String, Object> entry = iterator.next();

            if (entry.getValue() instanceof Map<?, ?> nested) {
                pruneEmpty((Map<String, Object>) nested);

                if (nested.isEmpty()) {
                    iterator.remove();
                }
            }
        }
    }

    public String getString(String path, String fallback) {
        Object value = get(path);
        return value == null ? fallback : String.valueOf(value);
    }

    public String getString(String path) {
        return getString(path, null);
    }

    public int getInt(String path, int fallback) {
        Object value = get(path);
        return value instanceof Number number ? number.intValue() : fallback;
    }

    public long getLong(String path, long fallback) {
        Object value = get(path);
        return value instanceof Number number ? number.longValue() : fallback;
    }

    public double getDouble(String path, double fallback) {
        Object value = get(path);
        return value instanceof Number number ? number.doubleValue() : fallback;
    }

    public boolean getBoolean(String path, boolean fallback) {
        Object value = get(path);
        return value instanceof Boolean bool ? bool : fallback;
    }

    public List<String> getStringList(String path) {
        Object value = get(path);

        if (value instanceof List<?> list) {
            List<String> result = new ArrayList<>(list.size());
            list.forEach(entry -> result.add(String.valueOf(entry)));
            return result;
        }

        if (value instanceof String string) {
            return List.of(string);
        }

        return List.of();
    }

    public List<Integer> getIntegerList(String path) {
        Object value = get(path);

        if (value instanceof List<?> list) {
            List<Integer> result = new ArrayList<>(list.size());
            for (Object entry : list) {
                result.add(entry instanceof Number number ? number.intValue() : 0);
            }
            return result;
        }

        return List.of();
    }

    public Map<String, Object> getSection(String path) {
        Object value = get(path);

        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach((k, v) -> result.put(String.valueOf(k), v));
        return result;
    }
}
