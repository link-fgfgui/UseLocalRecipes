package com.example.uselocalrecipes.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.uselocalrecipes.testsupport.TestPlatformHelper;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UseLocalRecipesConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void createsDefaultConfigFileWhenMissing() throws Exception {
        TestPlatformHelper.setConfigDir(tempDir);
        UseLocalRecipesConfig config = UseLocalRecipesConfig.load();

        assertTrue(config.enabled);
        assertEquals(60, config.syncDelayTicks);
        assertTrue(config.preferServerTypes);
        assertTrue(config.warnAboutLocalRecipes);
        assertFalse(config.logFailedRecipes);
        assertTrue(config.clientSideTransfer);

        Path configFile = tempDir.resolve("uselocalrecipes.json");
        assertTrue(Files.isRegularFile(configFile));
        assertFalse(Files.exists(tempDir.resolve("uselocalrecipes.json.tmp")));

        JsonObject written = JsonParser.parseString(Files.readString(configFile, StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(6, written.size());
        assertTrue(written.get("enabled").getAsBoolean());
        assertEquals(60, written.get("syncDelayTicks").getAsInt());
        assertTrue(written.get("preferServerTypes").getAsBoolean());
        assertTrue(written.get("warnAboutLocalRecipes").getAsBoolean());
        assertFalse(written.get("logFailedRecipes").getAsBoolean());
        assertTrue(written.get("clientSideTransfer").getAsBoolean());
    }

    @Test
    void backfillsMissingKeyAndPreservesExistingValues() throws Exception {
        TestPlatformHelper.setConfigDir(tempDir);
        Path configFile = tempDir.resolve("uselocalrecipes.json");
        Files.writeString(configFile, """
                {
                  "enabled": false,
                  "syncDelayTicks": 120,
                  "preferServerTypes": false,
                  "warnAboutLocalRecipes": false,
                  "logFailedRecipes": true
                }
                """, StandardCharsets.UTF_8);

        UseLocalRecipesConfig config = UseLocalRecipesConfig.load();

        assertFalse(config.enabled);
        assertEquals(120, config.syncDelayTicks);
        assertFalse(config.preferServerTypes);
        assertFalse(config.warnAboutLocalRecipes);
        assertTrue(config.logFailedRecipes);
        assertTrue(config.clientSideTransfer);
        assertFalse(Files.exists(tempDir.resolve("uselocalrecipes.json.tmp")));

        JsonObject rewritten = JsonParser.parseString(Files.readString(configFile, StandardCharsets.UTF_8)).getAsJsonObject();
        assertTrue(rewritten.has("clientSideTransfer"));
        assertTrue(rewritten.get("clientSideTransfer").getAsBoolean());
        assertFalse(rewritten.get("enabled").getAsBoolean());
        assertEquals(120, rewritten.get("syncDelayTicks").getAsInt());
    }

    @Test
    void malformedJsonFallsBackToDefaultsWithoutOverwritingCorruptedFile() throws Exception {
        TestPlatformHelper.setConfigDir(tempDir);
        Path configFile = tempDir.resolve("uselocalrecipes.json");
        String corrupted = "{ \"enabled\": true, \"broken\": [";
        Files.writeString(configFile, corrupted, StandardCharsets.UTF_8);

        UseLocalRecipesConfig config = UseLocalRecipesConfig.load();

        assertTrue(config.enabled);
        assertEquals(60, config.syncDelayTicks);
        assertTrue(config.preferServerTypes);
        assertTrue(config.warnAboutLocalRecipes);
        assertFalse(config.logFailedRecipes);
        assertTrue(config.clientSideTransfer);
        // Corrupted user file is preserved rather than silently overwritten.
        assertEquals(corrupted, Files.readString(configFile, StandardCharsets.UTF_8));
    }

    @Test
    void negativeSyncDelayTicksIsClampedToZero() throws Exception {
        TestPlatformHelper.setConfigDir(tempDir);
        Path configFile = tempDir.resolve("uselocalrecipes.json");
        Files.writeString(configFile, """
                {
                  "enabled": true,
                  "syncDelayTicks": -5,
                  "preferServerTypes": true,
                  "warnAboutLocalRecipes": true,
                  "logFailedRecipes": false,
                  "clientSideTransfer": true
                }
                """, StandardCharsets.UTF_8);

        UseLocalRecipesConfig config = UseLocalRecipesConfig.load();

        assertEquals(0, config.syncDelayTicks);
    }
}
