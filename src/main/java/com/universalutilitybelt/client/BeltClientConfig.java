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
    private static boolean beltEnabled = true;
    private static boolean beltToolUse = true;
    private static boolean spyglass = true;
    private static boolean dirtRightClickShovel = false;
    private static boolean protectGrowingCrops = false;
    private static boolean permanentToolSlotEnabled = false;
    private static int permanentToolSlot = 8;
    private static int spyglassDelayTicks = 8;
    private static boolean beltHudEnabled = false;
    private static boolean beltHudDragEnabled = false;
    private static int beltHudX = -1;
    private static int beltHudY = -1;
    private BeltClientConfig() {}

    public static boolean autoReturn(int slot) {
        return slot < 0 || slot >= AUTO_RETURN.length || AUTO_RETURN[slot];
    }

    public static void setAutoReturn(int slot, boolean enabled) {
        if (slot < 0 || slot >= AUTO_RETURN.length) return;
        AUTO_RETURN[slot] = enabled;
        save();
    }

    public static boolean beltEnabled() { return beltEnabled; }
    public static boolean beltToolUse() { return beltToolUse; }
    public static boolean spyglass() { return spyglass; }
    public static boolean dirtRightClickShovel() { return dirtRightClickShovel; }
    public static boolean protectGrowingCrops() { return protectGrowingCrops; }
    public static int spyglassDelayTicks() { return spyglassDelayTicks; }
    public static boolean permanentToolSlotEnabled() { return permanentToolSlotEnabled; }
    public static int permanentToolSlot() { return permanentToolSlot; }
    public static boolean beltHudEnabled() { return beltHudEnabled; }
    public static boolean beltHudDragEnabled() { return beltHudDragEnabled; }
    public static int beltHudX() { return beltHudX; }
    public static int beltHudY() { return beltHudY; }
    public static void setBeltHudPosition(int x, int y) { beltHudX = Math.max(0, x); beltHudY = Math.max(0, y); save(); }
    public static void setBeltHudPositionDuringDrag(int x, int y) { beltHudX = Math.max(0, x); beltHudY = Math.max(0, y); }

    public static void setBeltEnabled(boolean enabled) { beltEnabled = enabled; save(); }
    public static void setBeltToolUse(boolean enabled) { beltToolUse = enabled; save(); }
    public static void setSpyglass(boolean enabled) { spyglass = enabled; save(); }
    public static void setDirtRightClickShovel(boolean enabled) { dirtRightClickShovel = enabled; save(); }
    public static void setProtectGrowingCrops(boolean enabled) { protectGrowingCrops = enabled; save(); }
    public static void setPermanentToolSlotEnabled(boolean enabled) { permanentToolSlotEnabled = enabled; save(); }
    public static void setPermanentToolSlot(int slot) { permanentToolSlot = Math.max(0, Math.min(8, slot)); save(); }
    public static void setSpyglassDelayTicks(int ticks) { spyglassDelayTicks = Math.max(0, Math.min(40, ticks)); save(); }
    public static void setBeltHudEnabled(boolean enabled) { beltHudEnabled = enabled; save(); }
    public static void setBeltHudDragEnabled(boolean enabled) { beltHudDragEnabled = enabled; save(); }

    public static void load() {
        Properties p = new Properties();
        for (int i = 0; i < AUTO_RETURN.length; i++) AUTO_RETURN[i] = true;
        beltEnabled = true;
        beltToolUse = true;
        spyglass = true;
        dirtRightClickShovel = false;
        protectGrowingCrops = false;
        permanentToolSlotEnabled = false;
        permanentToolSlot = 8;
        spyglassDelayTicks = 8;
        beltHudEnabled = false;
        beltHudDragEnabled = false;
        beltHudX = -1;
        beltHudY = -1;
        if (Files.exists(FILE)) try (InputStream in = Files.newInputStream(FILE)) {
            p.load(in);
            for (int i = 0; i < AUTO_RETURN.length; i++)
                AUTO_RETURN[i] = Boolean.parseBoolean(p.getProperty("autoReturn." + i, "true"));
            beltEnabled = Boolean.parseBoolean(p.getProperty("beltEnabled", "true"));
            beltToolUse = Boolean.parseBoolean(p.getProperty("beltToolUse", "true"));
            spyglass = Boolean.parseBoolean(p.getProperty("spyglass", "true"));
            dirtRightClickShovel = Boolean.parseBoolean(p.getProperty("dirtRightClickShovel", "false"));
            protectGrowingCrops = Boolean.parseBoolean(p.getProperty("protectGrowingCrops", "false"));
            permanentToolSlotEnabled = Boolean.parseBoolean(p.getProperty("permanentToolSlotEnabled", "false"));
            try { permanentToolSlot = Math.max(0, Math.min(8, Integer.parseInt(p.getProperty("permanentToolSlot", "8")))); }
            catch (NumberFormatException ignored) { permanentToolSlot = 8; }
            try { spyglassDelayTicks = Math.max(0, Math.min(40, Integer.parseInt(p.getProperty("spyglassDelayTicks", "8")))); }
            catch (NumberFormatException ignored) { spyglassDelayTicks = 8; }
            beltHudEnabled = Boolean.parseBoolean(p.getProperty("beltHudEnabled", "false"));
            beltHudDragEnabled = Boolean.parseBoolean(p.getProperty("beltHudDragEnabled", "false"));
            try { beltHudX = Integer.parseInt(p.getProperty("beltHudX", "-1")); } catch (NumberFormatException ignored) { beltHudX = -1; }
            try { beltHudY = Integer.parseInt(p.getProperty("beltHudY", "-1")); } catch (NumberFormatException ignored) { beltHudY = -1; }
        } catch (IOException ignored) {}
    }

    public static void save() {
        Properties p = new Properties();
        for (int i = 0; i < AUTO_RETURN.length; i++)
            p.setProperty("autoReturn." + i, Boolean.toString(AUTO_RETURN[i]));
        p.setProperty("beltEnabled", Boolean.toString(beltEnabled));
        p.setProperty("beltToolUse", Boolean.toString(beltToolUse));
        p.setProperty("spyglass", Boolean.toString(spyglass));
        p.setProperty("dirtRightClickShovel", Boolean.toString(dirtRightClickShovel));
        p.setProperty("protectGrowingCrops", Boolean.toString(protectGrowingCrops));
        p.setProperty("permanentToolSlotEnabled", Boolean.toString(permanentToolSlotEnabled));
        p.setProperty("permanentToolSlot", Integer.toString(permanentToolSlot));
        p.setProperty("spyglassDelayTicks", Integer.toString(spyglassDelayTicks));
        p.setProperty("beltHudEnabled", Boolean.toString(beltHudEnabled));
        p.setProperty("beltHudDragEnabled", Boolean.toString(beltHudDragEnabled));
        p.setProperty("beltHudX", Integer.toString(beltHudX));
        p.setProperty("beltHudY", Integer.toString(beltHudY));
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream out = Files.newOutputStream(FILE)) {
                p.store(out, "Universal Utility Belt per-slot settings");
            }
        } catch (IOException ignored) {}
    }
}