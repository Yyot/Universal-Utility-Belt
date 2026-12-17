package com.universalutilitybelt.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Client preferences shared in behavior with the Fabric implementation. */
public final class NeoForgeClientConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = Path.of("config", "universalutilitybelt-client.json");
    private static boolean autoReturn = true;
    private static boolean loaded;

    private NeoForgeClientConfig() {}

    public static boolean autoReturn() {
        load();
        return autoReturn;
    }

    public static void setAutoReturn(boolean enabled) {
        load();
        autoReturn = enabled;
        save();
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        if (!Files.exists(FILE)) return;
        try {
            Preferences preferences = GSON.fromJson(Files.readString(FILE), Preferences.class);
            if (preferences != null) autoReturn = preferences.autoReturn;
        } catch (Exception ignored) {
            autoReturn = true;
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(new Preferences(autoReturn)));
        } catch (IOException exception) {
            System.err.println("[Universal Utility Belt] Could not save client settings: " + exception.getMessage());
        }
    }

    private static final class Preferences {
        private final boolean autoReturn;
        private Preferences(boolean autoReturn) { this.autoReturn = autoReturn; }
    }
}
