package com.catadmirer.infuse.text;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.yaml.snakeyaml.Yaml;

/** Loads locale files from {@code config/infuse/lang}, falling back to the bundled defaults. */
public final class MessageTranslator {
    public static final List<String> SUPPORTED_LOCALES = List.of("en_US", "es", "ru", "tr");

    private final Path folder;
    private String cachedLocale;
    private java.util.Map<String, Object> cached;

    public MessageTranslator(Path folder) {
        this.folder = folder;
    }

    /** Copies the bundled locale files into the config folder if they are missing. */
    public void loadAll() {
        for (String locale : SUPPORTED_LOCALES) {
            copyIfMissing("lang/base/" + locale + ".yml");
        }
    }

    public String translate(String locale, String key) {
        java.util.Map<String, Object> translations = translations(locale);
        Object value = translations.get(key.toLowerCase());

        if (value == null) {
            return key.toLowerCase();
        }

        if (value instanceof List<?> list) {
            return String.join("\n", list.stream().map(String::valueOf).toList());
        }

        return String.valueOf(value);
    }

    private java.util.Map<String, Object> translations(String locale) {
        String resolved = SUPPORTED_LOCALES.contains(locale) ? locale : "en_US";

        if (resolved.equals(cachedLocale) && cached != null) {
            return cached;
        }

        Yaml yaml = new Yaml();
        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();

        // Custom overrides first, then the bundled defaults for anything missing
        readInto(yaml, folder.resolve("lang/" + resolved + ".yml"), result);
        readInto(yaml, folder.resolve("lang/base/" + resolved + ".yml"), result);
        readInto(yaml, bundledPath("/lang/base/en_US.yml"), result);

        cachedLocale = resolved;
        cached = result;
        return result;
    }

    public void invalidate() {
        cachedLocale = null;
        cached = null;
    }

    private Path bundledPath(String resource) {
        return folder.resolve(".bundled" + resource);
    }

    private void readInto(Yaml yaml, Path path, java.util.Map<String, Object> target) {
        if (!Files.isRegularFile(path)) return;

        try (InputStream in = Files.newInputStream(path)) {
            Object loaded = yaml.load(in);
            if (loaded instanceof java.util.Map<?, ?> map) {
                for (var entry : map.entrySet()) {
                    // Older values win so that custom files override defaults
                    target.putIfAbsent(String.valueOf(entry.getKey()).toLowerCase(), entry.getValue());
                }
            }
        } catch (IOException | RuntimeException e) {
            com.catadmirer.infuse.Infuse.LOGGER.warn("Could not read locale file {}", path, e);
        }
    }

    private void copyIfMissing(String resource) {
        Path target = folder.resolve(resource);
        if (Files.exists(target)) return;

        try (InputStream in = MessageTranslator.class.getResourceAsStream("/" + resource)) {
            if (in == null) {
                com.catadmirer.infuse.Infuse.LOGGER.warn("Bundled resource {} is missing", resource);
                return;
            }

            Files.createDirectories(target.getParent());
            Files.copy(in, target);
        } catch (IOException e) {
            com.catadmirer.infuse.Infuse.LOGGER.warn("Could not write default resource {}", resource, e);
        }
    }

    /** Convenience used by the message format to render a plain string. */
    public static Component render(String miniMessage) {
        return MiniMessage.deserialize(miniMessage);
    }

    static String readResource(String resource) {
        try (InputStream in = MessageTranslator.class.getResourceAsStream(resource)) {
            if (in == null) return null;
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }
}
