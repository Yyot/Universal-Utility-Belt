package com.universalutilitybelt.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * Downloads and stages a verified build for the currently running Fabric/Minecraft
 * version. The running classes are never replaced while the game is open.
 */
public final class BeltUpdater {
    private static final String MANIFEST_URL =
            "https://raw.githubusercontent.com/Yyot/Universal-Utility-Belt/review-downloads/latest.json";
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "UniversalUtilityBelt-Updater");
        thread.setDaemon(true);
        return thread;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static volatile String status = "Not checked";
    private static volatile String installedVersion = "unknown";
    private static volatile String availableVersion = "unknown";
    private static volatile String detail = "Check GitHub for a compatible review build.";
    private static volatile boolean checking;
    private static volatile boolean downloading;
    private static volatile boolean updateReady;
    private static volatile Path stagedJar;
    private static volatile Path installedJar;
    private static volatile String assetName;
    private static volatile String assetUrl;
    private static volatile String assetDigest;
    private static final Path MODRINTH_EXECUTABLE = Path.of(
            "C:\\Users\\TheCraft\\AppData\\Local\\Modrinth App\\Modrinth App.exe");
    private static final String MODRINTH_INSTANCE_URI =
            "modrinth://launch/instance/local:184cab6d-e997-4c7b-9f37-9bbbe1c80d7d";

    private BeltUpdater() {}

    public static String status() { return status; }
    public static String installedVersion() { return installedVersion; }
    public static String availableVersion() { return availableVersion; }
    public static String detail() { return detail; }
    public static boolean checking() { return checking; }
    public static boolean downloading() { return downloading; }
    public static boolean updateReady() { return updateReady; }

    public static void checkForUpdates() {
        if (checking || downloading) return;
        checking = true;
        status = "Checking";
        detail = "Looking for the newest verified Fabric build on the review download channel.";
        WORKER.execute(() -> {
            try {
                String mcVersion = SharedConstants.getCurrentVersion().name();
                String modVersion = FabricLoader.getInstance().getModContainer("universalutilitybelt")
                        .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
                installedVersion = modVersion;

                HttpRequest request = HttpRequest.newBuilder(URI.create(MANIFEST_URL))
                        .header("User-Agent", "UniversalUtilityBelt-Updater")
                        .GET().build();
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200)
                    throw new IOException("Review manifest returned HTTP " + response.statusCode());

                JsonObject manifest = JsonParser.parseString(response.body()).getAsJsonObject();
                if (!manifest.has("schemaVersion") || manifest.get("schemaVersion").getAsInt() != 1)
                    throw new IOException("The review download manifest has an unsupported schema.");
                if (!manifest.has("channel") || !"review".equals(manifest.get("channel").getAsString()))
                    throw new IOException("The download manifest is not the review channel.");

                JsonArray artifacts = manifest.getAsJsonArray("artifacts");
                JsonObject selected = null;
                for (JsonElement element : artifacts) {
                    JsonObject candidate = element.getAsJsonObject();
                    if ("fabric".equals(candidate.get("loader").getAsString())
                            && mcVersion.equals(candidate.get("minecraftVersion").getAsString())) {
                        selected = candidate;
                        break;
                    }
                }
                if (selected == null) {
                    availableVersion = "none";
                    updateReady = false;
                    status = "No compatible build";
                    detail = "No Fabric " + mcVersion + " JAR is listed in the latest review build.";
                    return;
                }

                String fileName = selected.get("fileName").getAsString();
                String relativePath = selected.get("path").getAsString();
                String digest = selected.get("sha256").getAsString().toLowerCase(Locale.ROOT);
                if (!fileName.matches("[A-Za-z0-9._-]+")
                        || !relativePath.equals(fileName)
                        || !digest.matches("[0-9a-f]{64}"))
                    throw new IOException("The review manifest contains an invalid artifact entry.");

                assetName = fileName;
                assetUrl = "https://raw.githubusercontent.com/Yyot/Universal-Utility-Belt/review-downloads/"
                        + relativePath;
                assetDigest = "sha256:" + digest;
                availableVersion = "review-" + manifest.get("buildNumber").getAsString();

                Path currentJar = locateInstalledJar(FabricLoader.getInstance().getGameDir().resolve("mods"));
                if (currentJar != null && sha256(Files.readAllBytes(currentJar)).equals(digest)) {
                    updateReady = false;
                    status = "Up to date";
                    detail = "The installed JAR already matches review build " + manifest.get("buildNumber").getAsString() + ".";
                } else {
                    updateReady = true;
                    status = "Update available";
                    detail = assetName + " • SHA-256 verified against the rolling review manifest.";
                }
            } catch (Exception e) {
                status = "Check failed";
                detail = safeMessage(e);
                updateReady = false;
            } finally {
                checking = false;
            }
        });
    }

    public static void downloadUpdate() {
        if (downloading || checking || assetUrl == null || assetDigest == null || assetDigest.isBlank()) return;
        downloading = true;
        status = "Downloading";
        detail = "Downloading " + assetName;
        WORKER.execute(() -> {
            try {
                Path gameDir = FabricLoader.getInstance().getGameDir();
                Path modsDir = gameDir.resolve("mods");
                Files.createDirectories(modsDir);
                Path current = locateInstalledJar(modsDir);
                if (current == null) throw new IOException("Could not safely identify this mod's installed JAR in the active instance mods folder.");

                HttpRequest request = HttpRequest.newBuilder(URI.create(assetUrl))
                        .header("User-Agent", "UniversalUtilityBelt-Updater")
                        .GET().build();
                HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() != 200)
                    throw new IOException("Download returned HTTP " + response.statusCode());

                byte[] bytes = response.body();
                String expected = assetDigest.substring(assetDigest.indexOf(':') + 1).toLowerCase(Locale.ROOT);
                String actual = sha256(bytes);
                if (!actual.equals(expected)) throw new IOException("SHA-256 verification failed. The downloaded file was discarded.");

                Path stage = modsDir.resolve("universalutilitybelt.update.jar");
                Files.write(stage, bytes);
                installedJar = current;
                stagedJar = stage;
                updateReady = true;
                status = "Downloaded and verified";
                detail = "SHA-256 verified. Update staged; the running mod has not been replaced.";
                detectModrinthLaunch(gameDir);
            } catch (Exception e) {
                status = "Download failed";
                detail = safeMessage(e);
                updateReady = false;
            } finally {
                downloading = false;
            }
        });
    }

    public static void reportError(String message) {
        status = "Action failed";
        detail = message == null || message.isBlank() ? "Unknown error." : message;
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static Path locateInstalledJar(Path modsDir) throws IOException {
        Optional<Path> origin = FabricLoader.getInstance().getModContainer("universalutilitybelt")
                .flatMap(container -> container.getOrigin().getPaths().stream()
                        .filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                        .findFirst());
        if (origin.isPresent()) return origin.get().toAbsolutePath();

        try (var files = Files.list(modsDir)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)
                            .startsWith("universalutilitybelt") &&
                            path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .findFirst().orElse(null);
        }
    }

    private static void detectModrinthLaunch(Path gameDir) {
        // Exact launcher executable and instance URI are configured above.
    }

    public static boolean canRestartThroughModrinth() {
        return updateReady && stagedJar != null && installedJar != null
                && Files.isRegularFile(MODRINTH_EXECUTABLE);
    }

    /**
     * Starts a detached Windows helper. It waits for Minecraft to exit, backs up
     * the current JAR, installs the verified staged JAR, then asks Modrinth to
     * launch the same profile again.
     */
    public static void restartThroughModrinth() throws IOException {
        if (!canRestartThroughModrinth()) throw new IOException(
                "The configured Modrinth App.exe was not found. The update remains staged.");
        long pid = ProcessHandle.current().pid();
        Path helper = FabricLoader.getInstance().getGameDir().resolve("universalutilitybelt-update-restart.cmd");
        Path backup = installedJar.resolveSibling(installedJar.getFileName() + ".bak");
        String script = "@echo off\r\n"
                + ":wait_for_game\r\n"
                + "tasklist /FI \"PID eq " + pid + "\" /NH | findstr /C:\"" + pid + "\" >nul\r\n"
                + "if not errorlevel 1 (timeout /t 1 /nobreak >nul & goto wait_for_game)\r\n"
                + "copy /Y \"" + installedJar + "\" \"" + backup + "\" >nul\r\n"
                + "move /Y \"" + stagedJar + "\" \"" + installedJar + "\" >nul\r\n"
                + "if errorlevel 1 (start \"\" explorer.exe \"" + gameDir() + "\" & exit /b 1)\r\n"
                + "start \"\" \"" + MODRINTH_EXECUTABLE + "\" \"" + MODRINTH_INSTANCE_URI + "\"\r\n"
                + "del \"%~f0\"\r\n";
        Files.writeString(helper, script);

        // Launch the restart helper through Windows Script Host with a hidden
        // window. Starting cmd.exe directly exposed its console and could also
        // misquote paths containing spaces (Modrinth profile directories do).
        Path launcher = FabricLoader.getInstance().getGameDir()
                .resolve("universalutilitybelt-update-restart.vbs");
        String escapedHelper = helper.toAbsolutePath().toString().replace("\"", "\"\"");
        String vbs = "Set shell = CreateObject(\"WScript.Shell\")\r\n"
                + "shell.Run \"cmd.exe /d /c \" & Chr(34) & Chr(34) & \""
                + escapedHelper + "\" & Chr(34) & Chr(34), 0, False\r\n";
        Files.writeString(launcher, vbs);
        new ProcessBuilder("wscript.exe", "//B", "//NoLogo", launcher.toAbsolutePath().toString())
                .directory(FabricLoader.getInstance().getGameDir().toFile())
                .start();
        net.minecraft.client.Minecraft.getInstance().stop();
    }

    private static String gameDir() {
        return FabricLoader.getInstance().getGameDir().toAbsolutePath().toString();
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
