package com.catadmirer.infuse.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import com.catadmirer.infuse.Infuse;

/** Copies bundled default files into the mod config folder. */
public final class Resources {
    private Resources() {
    }

    public static Path copyIfMissing(Path folder, String resource) {
        Path target = folder.resolve(resource);
        if (Files.exists(target)) return target;

        try (InputStream in = Resources.class.getResourceAsStream("/" + resource)) {
            if (in == null) {
                Infuse.LOGGER.warn("Bundled resource {} is missing", resource);
                return target;
            }

            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Infuse.LOGGER.warn("Could not write default resource {}", resource, e);
        }

        return target;
    }

    public static void copyOverwriting(Path folder, String resource) {
        Path target = folder.resolve(resource);

        try (InputStream in = Resources.class.getResourceAsStream("/" + resource)) {
            if (in == null) {
                Infuse.LOGGER.warn("Bundled resource {} is missing", resource);
                return;
            }

            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Infuse.LOGGER.warn("Could not write resource {}", resource, e);
        }
    }
}
