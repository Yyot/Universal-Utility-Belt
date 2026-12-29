package com.universalutilitybelt.client;

import net.minecraft.SharedConstants;
import net.neoforged.fml.loading.FMLPaths;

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

/** Creates a local, user-reviewed diagnostic archive. It never uploads or sends files. */
public final class NeoForgeBeltLogExporter {
    private static volatile String status = "No export created";

    private NeoForgeBeltLogExporter() {}

    public static String status() { return status; }

    public static Path export() throws IOException {
        Path gameDir = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
        Path home = Path.of(System.getProperty("user.home")).toAbsolutePath().normalize();
        Path desktop = home.resolve("Desktop");
        if (!Files.isDirectory(desktop)) desktop = home;
        Files.createDirectories(desktop);

        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path archive = desktop.resolve("UniversalUtilityBelt-Logs-" + stamp + ".zip");
        AtomicInteger included = new AtomicInteger();

        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            addFile(zip, gameDir.resolve("logs/latest.log"), "minecraft/logs/latest.log", included);
            addFile(zip, gameDir.resolve("logs/debug.log"), "minecraft/logs/debug.log", included);
            addRecentLogs(zip, gameDir.resolve("crash-reports"), "minecraft/crash-reports", 5, included);

            String diagnostics = NeoForgeBeltDebugLog.snapshotCombined().stream()
                    .map(NeoForgeBeltDebugLog::format)
                    .collect(java.util.stream.Collectors.joining("\n"));
            if (!diagnostics.isBlank()) {
                zip.putNextEntry(new ZipEntry("universalutilitybelt/diagnostics.log"));
                zip.write(diagnostics.getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
                included.incrementAndGet();
            }

            String info = "Universal Utility Belt diagnostic export\n"
                    + "Created: " + LocalDateTime.now() + "\n"
                    + "Minecraft version: " + SharedConstants.getCurrentVersion().name() + "\n"
                    + "Loader: NeoForge\n"
                    + "Java version: " + System.getProperty("java.version") + "\n"
                    + "Files included: " + included.get() + "\n"
                    + "\nCreated locally. This archive has not been uploaded or sent.\n";
            zip.putNextEntry(new ZipEntry("diagnostic-info.txt"));
            zip.write(info.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(archive);
            status = "Export failed: " + e.getMessage();
            if (e instanceof IOException io) throw io;
            throw new IOException("Could not create diagnostic archive", e);
        }

        status = "Saved " + archive.getFileName() + " (" + included.get() + " files)";
        return archive;
    }

    private static void addRecentLogs(ZipOutputStream zip, Path directory, String prefix,
                                      int limit, AtomicInteger included) throws IOException {
        if (!Files.isDirectory(directory)) return;
        try (var paths = Files.walk(directory, 3)) {
            List<Path> files = paths.filter(Files::isRegularFile)
                    .filter(NeoForgeBeltLogExporter::isTextLog)
                    .sorted(Comparator.comparingLong(NeoForgeBeltLogExporter::modified).reversed())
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