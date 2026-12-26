package de.oliver.fancyholograms.api.data;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Lightweight hierarchical YAML section wrapper supporting dot-separated paths
 * (compatible with Bukkit/Paper ConfigurationSection semantics).
 */
public final class YamlSection {

    private final Map<String, Object> data;

    public YamlSection() {
        this.data = new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public YamlSection(@Nullable Map<String, Object> backing) {
        this.data = backing != null ? backing : new LinkedHashMap<>();
    }

    public @NotNull Map<String, Object> raw() {
        return data;
    }

    public @NotNull Set<String> getKeys() {
        return data.keySet();
    }

    public boolean contains(@NotNull String path) {
        return get(path) != null;
    }

    @SuppressWarnings("unchecked")
    public @Nullable Object get(@NotNull String path) {
        if (data.containsKey(path)) {
            return data.get(path);
        }
        String[] parts = path.split("\\.");
        Map<String, Object> current = data;
        for (int i = 0; i < parts.length - 1; i++) {
            Object next = current.get(parts[i]);
            if (!(next instanceof Map<?, ?> map)) {
                return null;
            }
            current = (Map<String, Object>) map;
        }
        return current.get(parts[parts.length - 1]);
    }

    @SuppressWarnings("unchecked")
    public void set(@NotNull String path, @Nullable Object value) {
        String[] parts = path.split("\\.");
        Map<String, Object> current = data;
        for (int i = 0; i < parts.length - 1; i++) {
            Object next = current.get(parts[i]);
            if (next instanceof Map<?, ?> map) {
                current = (Map<String, Object>) map;
            } else {
                if (value == null) {
                    return;
                }
                Map<String, Object> created = new LinkedHashMap<>();
                current.put(parts[i], created);
                current = created;
            }
        }
        String leaf = parts[parts.length - 1];
        if (value == null) {
            current.remove(leaf);
        } else {
            current.put(leaf, value);
        }
    }

    @SuppressWarnings("unchecked")
    public @Nullable YamlSection getSection(@NotNull String path) {
        Object val = get(path);
        if (val instanceof Map<?, ?> map) {
            return new YamlSection((Map<String, Object>) map);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public @NotNull YamlSection getOrCreateSection(@NotNull String path) {
        Object val = get(path);
        if (val instanceof Map<?, ?> map) {
            return new YamlSection((Map<String, Object>) map);
        }
        Map<String, Object> created = new LinkedHashMap<>();
        set(path, created);
        return new YamlSection(created);
    }

    public boolean isSection(@NotNull String path) {
        return get(path) instanceof Map<?, ?>;
    }

    public @Nullable String getString(@NotNull String path) {
        return getString(path, null);
    }

    public @Nullable String getString(@NotNull String path, @Nullable String def) {
        Object val = get(path);
        return val != null ? String.valueOf(val) : def;
    }

    public int getInt(@NotNull String path, int def) {
        Object val = get(path);
        if (val instanceof Number num) {
            return num.intValue();
        }
        if (val instanceof String str) {
            try {
                return Integer.parseInt(str.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return def;
    }

    public double getDouble(@NotNull String path, double def) {
        Object val = get(path);
        if (val instanceof Number num) {
            return num.doubleValue();
        }
        if (val instanceof String str) {
            try {
                return Double.parseDouble(str.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return def;
    }

    public boolean getBoolean(@NotNull String path, boolean def) {
        Object val = get(path);
        if (val instanceof Boolean bool) {
            return bool;
        }
        if (val instanceof String str) {
            if (str.equalsIgnoreCase("true")) return true;
            if (str.equalsIgnoreCase("false")) return false;
        }
        return def;
    }

    public @NotNull List<String> getStringList(@NotNull String path) {
        Object val = get(path);
        if (val instanceof List<?> list) {
            List<String> result = new ArrayList<>(list.size());
            for (Object item : list) {
                result.add(item != null ? String.valueOf(item) : "");
            }
            return result;
        }
        return new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public @NotNull List<Map<String, Object>> getMapList(@NotNull String path) {
        Object val = get(path);
        if (val instanceof List<?> list) {
            List<Map<String, Object>> result = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    result.add((Map<String, Object>) map);
                }
            }
            return result;
        }
        return Collections.emptyList();
    }
}
