package com.universalutilitybelt.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.neoforged.fml.loading.FMLPaths;

/** Persistent NeoForge client preferences, matching Fabric defaults and ranges. */
public final class NeoForgeClientConfig {
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("universalutilitybelt.properties");
    private static final boolean[] AUTO_RETURN = new boolean[9];
    private static boolean beltEnabled = true;
    private static boolean beltToolUse = true;
    private static boolean spyglass = true;
    private static boolean dirtRightClickShovel;
    private static boolean protectGrowingCrops;
    private static boolean visualScreenTracking;
    private static boolean permanentToolSlotEnabled;
    private static int permanentToolSlot = 8;
    private static int spyglassDelayTicks = 8;
    private static boolean loaded;

    private NeoForgeClientConfig() {}

    private static void load() {
        if (loaded) return;
        loaded = true;
        for (int i = 0; i < 9; i++) AUTO_RETURN[i] = true;
        if (!Files.exists(FILE)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(FILE)) {
            p.load(in);
            for (int i = 0; i < 9; i++) AUTO_RETURN[i] = Boolean.parseBoolean(p.getProperty("autoReturn." + i, "true"));
            beltEnabled = Boolean.parseBoolean(p.getProperty("beltEnabled", "true"));
            beltToolUse = Boolean.parseBoolean(p.getProperty("beltToolUse", "true"));
            spyglass = Boolean.parseBoolean(p.getProperty("spyglass", "true"));
            dirtRightClickShovel = Boolean.parseBoolean(p.getProperty("dirtRightClickShovel", "false"));
            protectGrowingCrops = Boolean.parseBoolean(p.getProperty("protectGrowingCrops", "false"));
            visualScreenTracking = Boolean.parseBoolean(p.getProperty("visualScreenTracking", "false"));
            permanentToolSlotEnabled = Boolean.parseBoolean(p.getProperty("permanentToolSlotEnabled", "false"));
            permanentToolSlot = clamp(parseInt(p.getProperty("permanentToolSlot"), 8), 0, 8);
            spyglassDelayTicks = clamp(parseInt(p.getProperty("spyglassDelayTicks"), 8), 0, 40);
        } catch (IOException ignored) { }
    }

    private static int parseInt(String value, int fallback) {
        try { return Integer.parseInt(value); } catch (RuntimeException ignored) { return fallback; }
    }
    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }

    private static void save() {
        load();
        Properties p = new Properties();
        for (int i = 0; i < 9; i++) p.setProperty("autoReturn." + i, Boolean.toString(AUTO_RETURN[i]));
        p.setProperty("beltEnabled", Boolean.toString(beltEnabled));
        p.setProperty("beltToolUse", Boolean.toString(beltToolUse));
        p.setProperty("spyglass", Boolean.toString(spyglass));
        p.setProperty("dirtRightClickShovel", Boolean.toString(dirtRightClickShovel));
        p.setProperty("protectGrowingCrops", Boolean.toString(protectGrowingCrops));
        p.setProperty("visualScreenTracking", Boolean.toString(visualScreenTracking));
        p.setProperty("permanentToolSlotEnabled", Boolean.toString(permanentToolSlotEnabled));
        p.setProperty("permanentToolSlot", Integer.toString(permanentToolSlot));
        p.setProperty("spyglassDelayTicks", Integer.toString(spyglassDelayTicks));
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream out = Files.newOutputStream(FILE)) { p.store(out, "Universal Utility Belt settings"); }
        } catch (IOException e) {
            System.err.println("[Universal Utility Belt] Could not save settings: " + e.getMessage());
        }
    }

    public static boolean autoReturn(int slot) { load(); return slot < 0 || slot >= 9 || AUTO_RETURN[slot]; }
    public static void setAutoReturn(int slot, boolean value) { load(); if (slot >= 0 && slot < 9) { AUTO_RETURN[slot] = value; save(); } }
    public static boolean beltEnabled() { load(); return beltEnabled; }
    public static boolean beltToolUse() { load(); return beltToolUse; }
    public static boolean spyglass() { load(); return spyglass; }
    public static boolean dirtRightClickShovel() { load(); return dirtRightClickShovel; }
    public static boolean protectGrowingCrops() { load(); return protectGrowingCrops; }
    public static boolean visualScreenTracking() { load(); return visualScreenTracking; }
    public static boolean permanentToolSlotEnabled() { load(); return permanentToolSlotEnabled; }
    public static int permanentToolSlot() { load(); return permanentToolSlot; }
    public static int spyglassDelayTicks() { load(); return spyglassDelayTicks; }
    public static void setBeltEnabled(boolean v) { load(); beltEnabled=v; save(); }
    public static void setBeltToolUse(boolean v) { load(); beltToolUse=v; save(); }
    public static void setSpyglass(boolean v) { load(); spyglass=v; save(); }
    public static void setDirtRightClickShovel(boolean v) { load(); dirtRightClickShovel=v; save(); }
    public static void setProtectGrowingCrops(boolean v) { load(); protectGrowingCrops=v; save(); }
    public static void setVisualScreenTracking(boolean v) { load(); visualScreenTracking=v; save(); }
    public static void setPermanentToolSlotEnabled(boolean v) { load(); permanentToolSlotEnabled=v; save(); }
    public static void setPermanentToolSlot(int v) { load(); permanentToolSlot=clamp(v,0,8); save(); }
    public static void setSpyglassDelayTicks(int v) { load(); spyglassDelayTicks=clamp(v,0,40); save(); }
}