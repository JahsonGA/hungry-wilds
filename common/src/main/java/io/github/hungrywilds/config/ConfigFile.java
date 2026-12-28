package io.github.hungrywilds.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads and writes the settings as JSON with comments, which works the same on every mod loader. */
public final class ConfigFile {

    private static final Gson GSON = new GsonBuilder().create();

    private ConfigFile() {
    }

    /**
     * Loads the file, then writes it back so that settings added by an update show up in it.
     * A file that can't be read is left untouched, so a typo never wipes someone's settings.
     */
    public static HungryWildsConfig load(Path file) throws IOException {
        HungryWildsConfig config = new HungryWildsConfig();
        if (Files.exists(file)) {
            try {
                // Gson accepts // comments when reading from a string
                HungryWildsConfig read = GSON.fromJson(Files.readString(file), HungryWildsConfig.class);
                if (read != null) {
                    config = read;
                }
            } catch (RuntimeException e) {
                // Gson reports a bad number, a bad value and bad syntax with three unrelated exceptions
                throw new IOException("Could not read " + file + ": " + e.getMessage(), e);
            }
        }
        config.clamp();
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, write(config));
        return config;
    }

    static String write(HungryWildsConfig config) {
        StringBuilder out = new StringBuilder("{\n");
        boolean first = true;
        for (Field field : HungryWildsConfig.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) {
                continue;
            }
            if (!first) {
                out.append(",\n\n");
            }
            first = false;
            HungryWildsConfig.Comment comment = field.getAnnotation(HungryWildsConfig.Comment.class);
            if (comment != null) {
                out.append("  // ").append(comment.value()).append('\n');
            }
            try {
                out.append("  \"").append(field.getName()).append("\": ").append(GSON.toJson(field.get(config)));
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e); // Every setting is public
            }
        }
        return out.append("\n}\n").toString();
    }
}
