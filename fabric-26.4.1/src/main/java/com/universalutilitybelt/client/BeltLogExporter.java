package com.universalutilitybelt.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Creates a user-reviewed diagnostic bundle; it never uploads or sends files. */
public final class BeltLogExporter {
    private static final Path MODRINTH_APP = findModrinthAppDirectory();
    private static volatile String status = "No export created";

    private static Path findModrinthAppDirectory() {
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            Path candidate = Path.of(localAppData, "Modrinth App");
            if (Files.isDirectory(candidate)) return candidate;
        }

        Path home = Path.of(System.getProperty("user.home"));
        Path[] candidates = {
                home.resolve(Path.of("AppData", "Local", "Modrinth App")),
                home.resolve(Path.of("Library", "Application Support", "Modrinth App")),
                home.resolve(Path.of(".local", "share", "Modrinth App")),
                home.resolve(Path.of(".config", "Modrinth App"))
        };
        for (Path candidate : candidates) {
            if (Files.isDirectory(candidate)) return candidate;
        }
        return null;
    }

    private BeltLogExporter() {}

    public static String status() { return status; }

    public static Path export() throws IOException {
        Path gameDir = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
        Path desktop = Path.of(System.getProperty("user.home"), "Desktop");
        if (!Files.isDirectory(desktop)) desktop = Path.of(System.getProperty("user.home"));
        Files.createDirectories(desktop);

        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path archive = desktop.resolve("UniversalUtilityBelt-Logs-" + stamp + ".zip");
        AtomicInteger included = new AtomicInteger();

        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            addFile(zip, gameDir.resolve("logs/latest.log"), "minecraft/logs/latest.log", included);
            addFile(zip, gameDir.resolve("logs/debug.log"), "minecraft/logs/debug.log", included);
            addRecentLogs(zip, gameDir.resolve("crash-reports"), "minecraft/crash-reports", 5, included);
            if (MODRINTH_APP != null) {
                addRecentLogs(zip, MODRINTH_APP.resolve("logs"), "modrinth-app/logs", 10, included);
                addRecentLogs(zip, MODRINTH_APP, "modrinth-app/root-logs", 10, included);
            }

            String info = "Universal Utility Belt diagnostic export\n"
                    + "Created: " + LocalDateTime.now() + "\n"
                    + "Minecraft game directory: " + gameDir + "\n"
                    + "Modrinth App log directory: " + (MODRINTH_APP == null ? "not found" : MODRINTH_APP) + "\n"
                    + "Minecraft version: " + net.minecraft.SharedConstants.getCurrentVersion().name() + "\n"
                    + "Java version: " + System.getProperty("java.version") + "\n"
                    + "Files included: " + included.get() + "\n"
                    + "\nThis archive was created locally. It has not been uploaded or sent.\n";
            zip.putNextEntry(new ZipEntry("diagnostic-info.txt"));
            zip.write(info.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        } catch (IOException e) {
            Files.deleteIfExists(archive);
            status = "Export failed: " + e.getMessage();
            throw e;
        }

        status = "Saved " + archive.getFileName() + " (" + included.get() + " log files)";
        return archive;
    }

    private static void addRecentLogs(ZipOutputStream zip, Path directory, String prefix,
                                      int limit, AtomicInteger included) throws IOException {
        if (!Files.isDirectory(directory)) return;
        try (var paths = Files.walk(directory, 3)) {
            List<Path> files = paths.filter(Files::isRegularFile)
                    .filter(BeltLogExporter::isTextLog)
                    .sorted(Comparator.comparingLong(BeltLogExporter::modified)
                            .reversed())
                    .limit(limit)
                    .toList();
            for (Path file : files) {
                String relative = directory.relativize(file).toString().replace('\\', '/');
                addFile(zip, file, prefix + "/" + relative, included);
            }
        }
    }

    private static boolean isTextLog(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".log") || name.endsWith(".txt");
    }

    private static long modified(Path path) {
        try { return Files.getLastModifiedTime(path).toMillis(); }
        catch (IOException ignored) { return 0L; }
    }

    private static void addFile(ZipOutputStream zip, Path source, String entry,
                                AtomicInteger included) throws IOException {
        if (!Files.isRegularFile(source) || Files.size(source) > 20L * 1024 * 1024) return;
        zip.putNextEntry(new ZipEntry(entry));
        Files.copy(source, zip);
        zip.closeEntry();
        included.incrementAndGet();
    }
}
