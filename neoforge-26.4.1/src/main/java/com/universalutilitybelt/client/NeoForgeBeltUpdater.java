package com.universalutilitybelt.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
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


    private static volatile byte[] selectedJarBytes;

    private static JsonObject getJson(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "UniversalUtilityBelt-Updater")
                .timeout(Duration.ofSeconds(30)).GET().build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200)
            throw new IOException("GitHub API returned HTTP " + response.statusCode());
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private static byte[] getBytes(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "UniversalUtilityBelt-Updater")
                .timeout(Duration.ofSeconds(90)).GET().build();
        HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200)
            throw new IOException("GitHub artifact download returned HTTP " + response.statusCode());
        return response.body();
    }

    /** Selects the newest successful Actions run across every branch, then requires its exact artifact. */
    private static void loadLatestSuccessfulArtifact(String artifactName, String jarPrefix) throws Exception {
        JsonObject selectedRun = null;
        for (int page = 1; page <= 20 && selectedRun == null; page++) {
            String runsUrl = "https://api.github.com/repos/Yyot/Universal-Utility-Belt/actions/workflows/build.yml/runs?status=completed&per_page=100&page=" + page;
            JsonArray runs = getJson(runsUrl).getAsJsonArray("workflow_runs");
            if (runs.size() == 0) break;
            java.util.List<JsonObject> ordered = new java.util.ArrayList<>();
            for (JsonElement element : runs) ordered.add(element.getAsJsonObject());
            ordered.sort(java.util.Comparator.comparing(
                    (JsonObject run) -> run.get("created_at").getAsString()).reversed());
            for (JsonObject run : ordered) {
                if ("completed".equals(run.get("status").getAsString())
                        && "success".equals(run.get("conclusion").getAsString())) {
                    selectedRun = run;
                    break;
                }
            }
        }
        if (selectedRun == null)
            throw new IOException("No successful completed build was found in the latest 2,000 Actions runs.");

        long runId = selectedRun.get("id").getAsLong();
        String branch = selectedRun.has("head_branch") ? selectedRun.get("head_branch").getAsString() : "unknown";
        String runLabel = "#" + selectedRun.get("run_number").getAsString() + " (" + branch + ")";
        JsonArray artifacts = getJson("https://api.github.com/repos/Yyot/Universal-Utility-Belt/actions/runs/"
                + runId + "/artifacts?per_page=100").getAsJsonArray("artifacts");
        JsonObject selectedArtifact = null;
        for (JsonElement element : artifacts) {
            JsonObject artifact = element.getAsJsonObject();
            if (artifactName.equals(artifact.get("name").getAsString())) {
                selectedArtifact = artifact;
                break;
            }
        }
        if (selectedArtifact == null)
            throw new IOException("Newest successful build " + runLabel
                    + " does not contain required artifact " + artifactName + ". No older build was substituted.");
        if (selectedArtifact.get("expired").getAsBoolean())
            throw new IOException("Required artifact " + artifactName + " from newest successful build "
                    + runLabel + " has expired. No older build was substituted.");

        byte[] archiveBytes = getBytes(selectedArtifact.get("archive_download_url").getAsString());
        byte[] jarBytes = null;
        String jarName = null;
        String manifest = null;
        try (java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(
                new java.io.ByteArrayInputStream(archiveBytes))) {
            java.util.zip.ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                String name = java.nio.file.Path.of(entry.getName()).getFileName().toString();
                if (name.equals("SHA256SUMS")) {
                    manifest = new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                } else if (name.endsWith(".jar") && !name.endsWith("-sources.jar") && !name.endsWith("-javadoc.jar")) {
                    if (jarBytes != null) throw new IOException("Artifact contains multiple matching runtime JARs.");
                    jarName = name;
                    jarBytes = zip.readAllBytes();
                }
            }
        }
        if (jarBytes == null || manifest == null)
            throw new IOException("Artifact " + artifactName + " is missing its runtime JAR or SHA256SUMS manifest.");
        String digest = null;
        for (String line : manifest.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.endsWith(jarName)) {
                String candidate = trimmed.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
                if (candidate.matches("[0-9a-f]{64}")) digest = candidate;
                break;
            }
        }
        if (digest == null)
            throw new IOException("SHA256SUMS does not contain a valid SHA-256 entry for " + jarName + ".");
        if (!sha256(jarBytes).equals(digest))
            throw new IOException("Downloaded Actions artifact failed its SHA-256 manifest check.");
        selectedJarBytes = jarBytes;
        assetName = jarName;
        assetDigest = digest;
        assetUrl = selectedArtifact.get("archive_download_url").getAsString();
        availableVersion = runLabel;
    }

    public static void checkForUpdates() {
        if (checking || downloading) return;
        checking = true;
        updateReady = false;
        status = "Checking";
        detail = "Finding the newest successful GitHub Actions build across all branches.";
        WORKER.execute(() -> {
            try {
                String mcVersion = SharedConstants.getCurrentVersion().name();
                Path modsDir = FMLPaths.GAMEDIR.get().resolve("mods");
                installedJar = locateInstalledJar(modsDir);
                installedVersion = installedJar == null ? "not found" : installedJar.getFileName().toString();
                String artifactName = "UniversalUtilityBelt-NeoForge-" + mcVersion;
                loadLatestSuccessfulArtifact(artifactName, "UniversalUtilityBelt-NeoForge-" + mcVersion);
                if (installedJar == null) {
                    updateReady = false;
                    status = "Installed JAR not found";
                    detail = "Could not identify the NeoForge mod JAR in this profile's mods folder.";
                    return;
                }
                if (sha256(Files.readAllBytes(installedJar)).equals(assetDigest)) {
                    updateReady = false;
                    status = "Up to date";
                    detail = "Installed JAR already matches the newest successful Actions build " + availableVersion + ".";
                } else {
                    updateReady = true;
                    status = "Update available";
                    detail = assetName + " from successful Actions build " + availableVersion + " • SHA-256 verified.";
                }
            } catch (Exception e) {
                selectedJarBytes = null;
                updateReady = false;
                status = "Check failed";
                detail = safeMessage(e);
            } finally {
                checking = false;
            }
        });
    }

    public static void downloadUpdate() {
        if (downloading || checking || !updateReady || selectedJarBytes == null || assetDigest == null) return;
        downloading = true;
        status = "Downloading";
        detail = "Staging " + assetName + " from Actions build " + availableVersion;
        WORKER.execute(() -> {
            try {
                Path modsDir = FMLPaths.GAMEDIR.get().resolve("mods");
                Files.createDirectories(modsDir);
                Path current = locateInstalledJar(modsDir);
                if (current == null) throw new IOException("Could not safely identify the installed NeoForge JAR.");
                byte[] bytes = selectedJarBytes;
                String expected = assetDigest;
                if (!sha256(bytes).equals(expected))
                    throw new IOException("SHA-256 verification failed. The staged file was discarded.");
                Path stage = modsDir.resolve("universalutilitybelt.update");
                Files.write(stage, bytes);
                installedJar = current;
                stagedJar = stage;
                stagedDigest = expected;
                updateReady = true;
                status = "Downloaded and verified";
                detail = "Verified and staged from Actions build " + availableVersion + ". Restart will replace the old JAR after Minecraft exits.";
                NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.SUCCESS, "Updater",
                        "Staged " + assetName + " from Actions build " + availableVersion + " with SHA-256 verification");
            } catch (Exception e) {
                status = "Download failed";
                detail = safeMessage(e);
                updateReady = false;
                NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.ERROR, "Updater", safeMessage(e));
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
