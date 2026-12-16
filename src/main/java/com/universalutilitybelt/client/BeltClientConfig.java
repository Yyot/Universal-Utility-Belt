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
 public static boolean autoReturn = true;
 private BeltClientConfig() {}
 public static void load() {
  Properties p = new Properties();
  if (Files.exists(FILE)) try (InputStream in = Files.newInputStream(FILE)) {
   p.load(in); autoReturn = Boolean.parseBoolean(p.getProperty("autoReturn", "true"));
  } catch (IOException e) { autoReturn = true; }
 }
 public static void save() {
  Properties p = new Properties(); p.setProperty("autoReturn", Boolean.toString(autoReturn));
  try { Files.createDirectories(FILE.getParent()); try (OutputStream out = Files.newOutputStream(FILE)) { p.store(out, "Universal Utility Belt settings"); } }
  catch (IOException ignored) {}
 }
}