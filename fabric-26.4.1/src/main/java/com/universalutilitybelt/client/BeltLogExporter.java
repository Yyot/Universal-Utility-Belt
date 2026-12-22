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
    private static volatile String status = "No export created";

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
            Path modrinth = findModrinthDirectory();
            if (modrinth != null) {
                Path appLogs = modrinth.resolve("logs");
                addRecentLogs(zip, appLogs, "modrinth-app/logs", 10, included);
                addRecentLogs(zip, modrinth, "modrinth-app/root-logs", 10, included, appLogs);
            }
            addDebugLog(zip, included);

            String info = "Universal Utility Belt diagnostic export\n"
                    + "Created: " + LocalDateTime.now() + "\n"
                    + "Minecraft game directory: " + gameDir + "\n"
                    + "Modrinth App log directory: " + findModrinthDirectory() + "\n"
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

    private static Path findModrinthDirectory() {
        String local = System.getenv("LOCALAPPDATA");
        String roaming = System.getenv("APPDATA");
        Path home = Path.of(System.getProperty("user.home"));
        List<Path> candidates = List.of(
                local == null ? home.resolve("AppData/Local/Modrinth App") : Path.of(local, "Modrinth App"),
                roaming == null ? home.resolve("AppData/Roaming/Modrinth App") : Path.of(roaming, "Modrinth App"),
                home.resolve(".local/share/Modrinth App"),
                home.resolve(".local/share/ModrinthApp"),
                home.resolve("Library/Application Support/Modrinth App"),
                home.resolve("Library/Application Support/com.modrinth.theseus"));
        return candidates.stream().filter(Files::isDirectory).findFirst().orElse(null);
    }

    private static void addRecentLogs(ZipOutputStream zip, Path directory, String prefix,
                                      int limit, AtomicInteger included) throws IOException {
        addRecentLogs(zip, directory, prefix, limit, included, null);
    }

    private static void addRecentLogs(ZipOutputStream zip, Path directory, String prefix,
                                      int limit, AtomicInteger included, Path excludedDirectory) throws IOException {
        if (!Files.isDirectory(directory)) return;
        Path excluded = excludedDirectory == null ? null : excludedDirectory.toAbsolutePath().normalize();
        try (var paths = Files.walk(directory, 3)) {
            List<Path> files = paths.filter(Files::isRegularFile)
                    .filter(path -> excluded == null || !path.toAbsolutePath().normalize().startsWith(excluded))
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

    private static void addDebugLog(ZipOutputStream zip, AtomicInteger included) throws IOException {
        StringBuilder text = new StringBuilder("Universal Utility Belt in-memory diagnostics\n");
        for (BeltDebugLog.Entry entry : BeltDebugLog.snapshot()) {
            text.append(BeltDebugLog.format(entry)).append('\n');
        }
        zip.putNextEntry(new ZipEntry("universal-utility-belt/debug-log.txt"));
        zip.write(text.toString().getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
        included.incrementAndGet();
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
