package com.universalutilitybelt.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public final class BeltClientConfig {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("universalutilitybelt.properties");
    private static final boolean[] AUTO_RETURN = new boolean[9];
    private BeltClientConfig() {}

    public static boolean autoReturn(int slot) {
        return slot < 0 || slot >= AUTO_RETURN.length || AUTO_RETURN[slot];
    }

    public static void setAutoReturn(int slot, boolean enabled) {
        if (slot < 0 || slot >= AUTO_RETURN.length) return;
        AUTO_RETURN[slot] = enabled;
        save();
    }

    public static void load() {
        Properties p = new Properties();
        for (int i = 0; i < AUTO_RETURN.length; i++) AUTO_RETURN[i] = true;
        if (Files.exists(FILE)) try (InputStream in = Files.newInputStream(FILE)) {
            p.load(in);
            for (int i = 0; i < AUTO_RETURN.length; i++)
                AUTO_RETURN[i] = Boolean.parseBoolean(p.getProperty("autoReturn." + i, "true"));
        } catch (IOException ignored) {}
    }

    public static void save() {
        Properties p = new Properties();
        for (int i = 0; i < AUTO_RETURN.length; i++)
            p.setProperty("autoReturn." + i, Boolean.toString(AUTO_RETURN[i]));
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream out = Files.newOutputStream(FILE)) {
                p.store(out, "Universal Utility Belt per-slot settings");
            }
        } catch (IOException ignored) {}
    }
}