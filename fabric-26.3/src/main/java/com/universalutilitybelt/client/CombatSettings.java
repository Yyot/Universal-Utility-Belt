package com.universalutilitybelt.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.client.Minecraft;

/** Combat protection options, saved in their own file so every loader can share this class. */
public final class CombatSettings {
    public static boolean protection = true;
    public static boolean threatCheck = true;
    public static boolean sneakOverride = true;
    public static int holdTicks = 6;
    public static int lockTicks = 60;
    public static int threatRadius = 6;
    private static boolean loaded;

    private CombatSettings() {}

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("universalutilitybelt-combat.properties");
    }

    public static void load() {
        if (loaded) return;
        loaded = true;
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (var in = Files.newInputStream(file())) {
            p.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return;
        }
        protection = Boolean.parseBoolean(p.getProperty("protection", "true"));
        threatCheck = Boolean.parseBoolean(p.getProperty("threatCheck", "true"));
        sneakOverride = Boolean.parseBoolean(p.getProperty("sneakOverride", "true"));
        holdTicks = number(p, "holdTicks", 6, 1, 20);
        lockTicks = number(p, "lockTicks", 60, 0, 200);
        threatRadius = number(p, "threatRadius", 6, 1, 16);
    }

    private static int number(Properties p, String key, int fallback, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(p.getProperty(key, ""))));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("protection", Boolean.toString(protection));
        p.setProperty("threatCheck", Boolean.toString(threatCheck));
        p.setProperty("sneakOverride", Boolean.toString(sneakOverride));
        p.setProperty("holdTicks", Integer.toString(holdTicks));
        p.setProperty("lockTicks", Integer.toString(lockTicks));
        p.setProperty("threatRadius", Integer.toString(threatRadius));
        try {
            Files.createDirectories(file().getParent());
            try (var out = Files.newOutputStream(file())) {
                p.store(out, "Universal Utility Belt combat settings");
            }
        } catch (IOException e) {
            System.err.println("Could not save combat settings: " + e.getMessage());
        }
    }
}

