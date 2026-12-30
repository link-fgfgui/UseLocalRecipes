package com.example.uselocalrecipes.testsupport;

import com.example.uselocalrecipes.platform.services.IPlatformHelper;
import java.nio.file.Path;

public final class TestPlatformHelper implements IPlatformHelper {

    private static volatile Path configDir = Path.of(System.getProperty("java.io.tmpdir"), "uselocalrecipes-test-config");

    public static void setConfigDir(Path dir) {
        configDir = dir;
    }

    @Override
    public String getPlatformName() {
        return "Test";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return false;
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return true;
    }

    @Override
    public Path getConfigDir() {
        return configDir;
    }
}
