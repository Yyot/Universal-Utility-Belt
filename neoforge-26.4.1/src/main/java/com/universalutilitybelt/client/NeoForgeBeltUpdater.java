package com.universalutilitybelt.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** Checks and stages SHA-256 verified NeoForge builds without replacing a live JAR. */
public final class NeoForgeBeltUpdater {
    private static final String RELEASES_API =
            "https://api.github.com/repos/Yyot/Universal-Utility-Belt/releases?per_page=30";
    private static final String ASSET_PREFIX = "UniversalUtilityBelt-NeoForge-";
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "UniversalUtilityBelt-NeoForge-Updater");
        thread.setDaemon(true);
        return thread;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();

    private static volatile String status = "Not checked";
    private static volatile String installedVersion = "unknown";
    private static volatile String availableVersion = "unknown";
    private static volatile String detail = "Check GitHub for a compatible NeoForge review build.";
    private static volatile boolean checking;
    private static volatile boolean downloading;
    private static volatile boolean updateReady;
    private static volatile Path stagedJar;
    private static volatile String stagedDigest;
    private static volatile Path installedJar;
    private static volatile String assetName;
    private static volatile String assetUrl;
    private static volatile String assetDigest;

    private NeoForgeBeltUpdater() {}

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
        detail = "Looking for a NeoForge " + SharedConstants.getCurrentVersion().name() + " release.";
        WORKER.execute(() -> {
            try {
                String mcVersion = SharedConstants.getCurrentVersion().name();
                Path modsDir = FMLPaths.GAMEDIR.get().resolve("mods");
                installedJar = locateInstalledJar(modsDir);
                installedVersion = installedJar == null ? "not found" : installedJar.getFileName().toString();
                String expectedPrefix = ASSET_PREFIX + mcVersion + "__";

                HttpRequest request = HttpRequest.newBuilder(URI.create(RELEASES_API))
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "UniversalUtilityBelt-NeoForge-Updater")
                        .timeout(Duration.ofSeconds(30))
                        .GET().build();
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200)
                    throw new IOException("GitHub returned HTTP " + response.statusCode());

                JsonArray releases = JsonParser.parseString(response.body()).getAsJsonArray();
                JsonObject selectedAsset = null;
                String selectedTag = null;
                for (JsonElement releaseElement : releases) {
                    JsonObject release = releaseElement.getAsJsonObject();
                    if (release.has("draft") && release.get("draft").getAsBoolean()) continue;
                    if (!release.has("tag_name") || !release.get("tag_name").getAsString()
                            .startsWith("review-feature-in-game-mod-updater-current-")) continue;
                    if (!release.has("assets")) continue;
                    for (JsonElement assetElement : release.getAsJsonArray("assets")) {
                        JsonObject asset = assetElement.getAsJsonObject();
                        String name = asset.get("name").getAsString();
                        if (name.startsWith(expectedPrefix) && name.endsWith(".jar")) {
                            selectedAsset = asset;
                            selectedTag = release.get("tag_name").getAsString();
                            break;
                        }
                    }
                    if (selectedAsset != null) break;
                }
                if (selectedAsset == null) {
                    availableVersion = "none";
                    updateReady = false;
                    status = "No compatible build";
                    detail = "No NeoForge " + mcVersion + " JAR was found in the latest 30 releases.";
                    return;
                }

                assetName = selectedAsset.get("name").getAsString();
                assetUrl = selectedAsset.get("browser_download_url").getAsString();
                assetDigest = selectedAsset.has("digest") && !selectedAsset.get("digest").isJsonNull()
                        ? selectedAsset.get("digest").getAsString() : "";
                availableVersion = selectedTag;
                if (assetDigest.isBlank()) {
                    updateReady = false;
                    status = "Cannot verify update";
                    detail = assetName + " has no published SHA-256 digest; download is disabled.";
                    return;
                }

                if (installedJar == null) {
                    updateReady = false;
                    status = "Installed JAR not found";
                    detail = "Could not identify the NeoForge mod JAR in this profile's mods folder.";
                    return;
                }
                String expected = digestValue(assetDigest);
                if (sha256(Files.readAllBytes(installedJar)).equals(expected)) {
                    updateReady = false;
                    status = "Up to date";
                    detail = "The installed JAR already matches " + selectedTag + ".";
                } else {
                    updateReady = true;
                    status = "Update available";
                    detail = assetName + " • published SHA-256 digest available.";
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
        if (downloading || checking || !updateReady || assetUrl == null || assetDigest == null || assetDigest.isBlank()) return;
        downloading = true;
        status = "Downloading";
        detail = "Downloading " + assetName;
        WORKER.execute(() -> {
            try {
                Path modsDir = FMLPaths.GAMEDIR.get().resolve("mods");
                Files.createDirectories(modsDir);
                Path current = locateInstalledJar(modsDir);
                if (current == null) throw new IOException("Could not safely identify the installed NeoForge JAR.");

                HttpRequest request = HttpRequest.newBuilder(URI.create(assetUrl))
                        .header("User-Agent", "UniversalUtilityBelt-NeoForge-Updater")
                        .timeout(Duration.ofSeconds(30))
                        .GET().build();
                HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() != 200)
                    throw new IOException("Download returned HTTP " + response.statusCode());

                byte[] bytes = response.body();
                String expected = digestValue(assetDigest);
                if (!sha256(bytes).equals(expected))
                    throw new IOException("SHA-256 verification failed. The downloaded file was discarded.");

                Path stage = modsDir.resolve("universalutilitybelt.update");
                Files.write(stage, bytes);
                installedJar = current;
                stagedJar = stage;
                stagedDigest = expected;
                updateReady = true;
                status = "Downloaded and verified";
                detail = "Verified and staged. Restart will replace the old JAR after Minecraft exits.";
                NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.SUCCESS, "Updater",
                        "Downloaded and SHA-256 verified " + assetName);
            } catch (Exception e) {
                status = "Download failed";
                detail = safeMessage(e);
                updateReady = false;
                NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.ERROR, "Updater", detail);
            } finally {
                downloading = false;
            }
        });
    }

    public static boolean canRestartThroughModrinth() {
        return stagedJar != null && installedJar != null
                && Files.isRegularFile(stagedJar) && Files.isRegularFile(installedJar);
    }

    /** Installs the verified update after shutdown, then relaunches this Modrinth profile. */
    public static void restartThroughModrinth() throws IOException {
        if (!canRestartThroughModrinth()) throw new IOException("Download and verify an update first.");
        try {
            ModrinthRestartHelper.installAndRestart(FMLPaths.GAMEDIR.get(), stagedJar, installedJar, stagedDigest);
        } catch (ModrinthRestartHelper.UnsupportedEnvironmentException unsupported) {
            // Not a Windows/Modrinth profile: keep the verified file staged and
            // let the player finish the swap by hand.
            if (!java.awt.Desktop.isDesktopSupported())
                throw new IOException(unsupported.getMessage()
                        + " Replace the old mod JAR with universalutilitybelt.update in the mods folder manually.");
            java.awt.Desktop.getDesktop().open(stagedJar.getParent().toFile());
            status = "Update staged";
            detail = "Automatic restart is unavailable here. Close Minecraft, replace the old mod JAR with universalutilitybelt.update, then relaunch.";
            return;
        }
        status = "Restarting";
        detail = "Minecraft is closing. The verified JAR will be installed and this Modrinth profile will relaunch.";
    }

    public static void reportError(String message) {
        status = "Action failed";
        detail = message == null || message.isBlank() ? "Unknown error." : message;
    }

    private static Path locateInstalledJar(Path modsDir) throws IOException {
        if (!Files.isDirectory(modsDir)) return null;
        try (var files = Files.list(modsDir)) {
            var matches = files.filter(Files::isRegularFile)
                    .filter(path -> {
                        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                        return name.startsWith("universalutilitybelt") && name.contains("neoforge")
                                && name.endsWith(".jar") && !name.endsWith(".update.jar");
                    }).toList();
            if (matches.size() > 1) throw new IOException(
                    "More than one NeoForge Universal Utility Belt JAR is in the mods folder.");
            return matches.isEmpty() ? null : matches.get(0).toAbsolutePath();
        }
    }

    private static String digestValue(String digest) throws IOException {
        int separator = digest.indexOf(':');
        if (separator < 0 || !digest.substring(0, separator).equalsIgnoreCase("sha256"))
            throw new IOException("The release asset does not provide a SHA-256 digest.");
        return digest.substring(separator + 1).toLowerCase(Locale.ROOT);
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static String safeMessage(Exception error) {
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }
}
