package io.github.hungrywilds;

import io.github.hungrywilds.config.ConfigFile;
import io.github.hungrywilds.config.HungryWildsConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigTest {

    @TempDir
    Path folder;

    @Test
    void writesDefaultsThatCanBeReadBack() throws IOException {
        Path file = folder.resolve("config/hungrywilds.json5");
        ConfigFile.load(file);
        assertTrue(Files.readString(file).contains("// Minutes for a fully fed animal"));
        assertEquals(20.0, ConfigFile.load(file).minutesToStarve);
    }

    @Test
    void keepsEditsAndAddsMissingSettings() throws IOException {
        Path file = folder.resolve("hungrywilds.json5");
        Files.writeString(file, "{\n  // mine\n  \"huntPlayers\": false,\n  \"smellRange\": 12\n}");
        HungryWildsConfig config = ConfigFile.load(file);
        assertFalse(config.huntPlayers);
        assertEquals(12.0, config.smellRange);
        assertEquals(16.0, config.huntRange);
        assertTrue(Files.readString(file).contains("\"huntRange\""));
        assertFalse(ConfigFile.load(file).huntPlayers);
    }

    @Test
    void leavesABrokenFileAlone() throws IOException {
        Path file = folder.resolve("hungrywilds.json5");
        Files.writeString(file, "{ \"smellRange\": oops oops");
        assertThrows(IOException.class, () -> ConfigFile.load(file));
        assertEquals("{ \"smellRange\": oops oops", Files.readString(file));
    }

    @Test
    void animalsCanAlwaysStopBeingHungry() {
        HungryWildsConfig config = new HungryWildsConfig();
        config.hungryAt = 5;
        config.fullAt = 90;
        config.clamp();
        assertTrue(config.fullAt < config.hungryAt);
    }

    @Test
    void winterMakesAnimalsHungrierAndSearchFarther() {
        HungryWildsConfig config = new HungryWildsConfig();
        // 20 minutes from 0 to 100 is 100 / 1200 each second
        assertEquals(100.0 / 1200.0, config.hungerPerSecond(false), 1e-6);
        assertEquals(200.0 / 1200.0, config.hungerPerSecond(true), 1e-6);
        assertEquals(24.0, config.range(16.0, true));
    }
}
