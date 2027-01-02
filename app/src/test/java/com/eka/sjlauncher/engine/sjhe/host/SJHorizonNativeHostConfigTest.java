package com.eka.sjlauncher.engine.sjhe.host;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class SJHorizonNativeHostConfigTest {

    @Test
    public void createsOfflineConfigurationWithoutSession() throws IOException {
        File root = Files.createTempDirectory("sjhe-host-test").toFile();
        File engineHome = new File(root, "engine");
        File gameDirectory = new File(root, "game");
        if (!engineHome.mkdirs() || !gameDirectory.mkdirs()) {
            throw new IOException("Could not create test directories.");
        }

        SJHorizonNativeHostConfig config = SJHorizonNativeHostConfig.create(
                engineHome, gameDirectory, null, "vulkan", "PlayerOne");

        Map<String, String> environment = config.environment();
        assertEquals(engineHome.getAbsolutePath(),
                environment.get(SJHorizonNativeHostConfig.ENV_HOME));
        assertEquals(gameDirectory.getAbsolutePath(),
                environment.get(SJHorizonNativeHostConfig.ENV_GAME_DIR));
        assertEquals("vulkan",
                environment.get(SJHorizonNativeHostConfig.ENV_RENDERER));
        assertEquals("PlayerOne",
                environment.get(SJHorizonNativeHostConfig.ENV_PLAYER_NAME));
        assertNull(environment.get(SJHorizonNativeHostConfig.ENV_SESSION));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsMissingEngineDirectory() {
        File root = new File(System.getProperty("java.io.tmpdir"),
                "sjhe-missing-" + System.nanoTime());
        File gameDirectory = new File(root, "game");
        gameDirectory.mkdirs();

        SJHorizonNativeHostConfig.create(
                new File(root, "missing-engine"),
                gameDirectory,
                null,
                null,
                null
        );
    }
}
