package com.universalutilitybelt.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;

import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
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
import java.time.Duration;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * Downloads and stages a verified build for the currently running Fabric/Minecraft
 * version. The running classes are never replaced while the game is open.
 */
public final class BeltUpdater {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "UniversalUtilityBelt-Updater");
        thread.setDaemon(true);
        return thread;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static volatile String status = "Not checked";
    private static volatile String installedVersion = "unknown";
    private static volatile String availableVersion = "unknown";
    private static volatile String detail = "Check GitHub for the newest compatible successful Actions build.";
    private static volatile boolean checking;
    private static volatile boolean downloading;
    private static volatile boolean updateReady;
    private static volatile Path stagedJar;
    private static volatile String stagedDigest;
    private static volatile Path installedJar;
    private static volatile String assetName;
    private static volatile String assetUrl;
    private static volatile String assetDigest;

    private BeltUpdater() {}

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

    /** Skips fork pull requests: only builds made from this repository's own branches. */
    private static boolean fromOwnRepository(JsonObject run) {
        var head = run.get("head_repository");
        if (head == null || !head.isJsonObject()) return false;
        var name = head.getAsJsonObject().get("full_name");
        return name != null && !name.isJsonNull()
                && "Yyot/Universal-Utility-Belt".equalsIgnoreCase(name.getAsString());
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
        JsonObject selectedArtifact = null;

        // Select the newest successful run that actually contains this exact
        // loader/version artifact. Other targets' successful runs are skipped.
        for (int page = 1; page <= 20 && selectedArtifact == null; page++) {
            String runsUrl = "https://api.github.com/repos/Yyot/Universal-Utility-Belt/actions/workflows/build.yml/runs?status=completed&per_page=100&page=" + page;
            JsonArray runs = getJson(runsUrl).getAsJsonArray("workflow_runs");
            if (runs.size() == 0) break;

            java.util.List<JsonObject> ordered = new java.util.ArrayList<>();
            for (JsonElement element : runs) ordered.add(element.getAsJsonObject());
            ordered.sort(java.util.Comparator.comparing(
                    (JsonObject run) -> run.get("created_at").getAsString()).reversed());

            for (JsonObject run : ordered) {
                if (!"completed".equals(run.get("status").getAsString())
                        || !"success".equals(run.get("conclusion").getAsString())) continue;
                if (!fromOwnRepository(run)) continue;

                long runId = run.get("id").getAsLong();
                JsonArray artifacts = getJson("https://api.github.com/repos/Yyot/Universal-Utility-Belt/actions/runs/"
                        + runId + "/artifacts?per_page=100").getAsJsonArray("artifacts");
                for (JsonElement element : artifacts) {
                    JsonObject artifact = element.getAsJsonObject();
                    if (artifactName.equals(artifact.get("name").getAsString())
                            && !artifact.get("expired").getAsBoolean()) {
                        selectedRun = run;
                        selectedArtifact = artifact;
                        break;
                    }
                }
                if (selectedArtifact != null) break;
            }
        }

        if (selectedRun == null || selectedArtifact == null)
            throw new IOException("No unexpired " + artifactName
                    + " artifact was found in the latest 2,000 completed successful Actions runs.");

        String branch = selectedRun.has("head_branch") ? selectedRun.get("head_branch").getAsString() : "unknown";
        String runLabel = "#" + selectedRun.get("run_number").getAsString() + " (" + branch + ")";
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
                Path modsDir = FabricLoader.getInstance().getGameDir().resolve("mods");
                cleanupStaleUpdateJar(modsDir);
                String modVersion = FabricLoader.getInstance().getModContainer("universalutilitybelt")
                        .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
                installedVersion = modVersion;
                String artifactName = "UniversalUtilityBelt-Fabric-" + mcVersion;
                loadLatestSuccessfulArtifact(artifactName, "UniversalUtilityBelt-Fabric-" + mcVersion);
                Path currentJar = locateInstalledJar(modsDir);
                if (currentJar == null) {
                    updateReady = false;
                    status = "Installed JAR not found";
                    detail = "Could not safely identify this Fabric mod JAR in the active instance mods folder.";
                    return;
                }
                String expectedDigest = assetDigest;
                if (currentJar != null && sha256(Files.readAllBytes(currentJar)).equals(expectedDigest)) {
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
                Path modsDir = FabricLoader.getInstance().getGameDir().resolve("mods");
                cleanupStaleUpdateJar(modsDir);
                Path current = locateInstalledJar(modsDir);
                if (current == null) throw new IOException("Could not safely identify this mod's installed JAR in the active instance mods folder.");
                byte[] bytes = selectedJarBytes;
                String actual = sha256(bytes);
                if (!actual.equals(assetDigest)) throw new IOException("SHA-256 verification failed. The staged file was discarded.");
                Path stage = modsDir.resolve("universalutilitybelt.update");
                Files.write(stage, bytes);
                installedJar = current;
                stagedJar = stage;
                stagedDigest = assetDigest;
                updateReady = true;
                status = "Downloaded and verified";
                detail = "SHA-256 verified. Update staged from Actions build " + availableVersion + "; the running mod has not been replaced.";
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
                        .filter(path -> {
                            String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                            return name.endsWith(".jar") && !name.endsWith(".update.jar")
                                    && !name.endsWith("-sources.jar") && !name.endsWith("-javadoc.jar");
                        }).findFirst());
        if (origin.isPresent()) return origin.get().toAbsolutePath();

        if (!Files.isDirectory(modsDir)) return null;
        try (var files = Files.list(modsDir)) {
            var matches = files.filter(Files::isRegularFile)
                    .filter(path -> {
                        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                        return name.startsWith("universalutilitybelt") && name.endsWith(".jar")
                                && !name.endsWith(".update.jar") && !name.endsWith("-sources.jar")
                                && !name.endsWith("-javadoc.jar");
                    }).toList();
            if (matches.size() > 1) throw new IOException(
                    "More than one Universal Utility Belt JAR is in the active mods folder.");
            return matches.isEmpty() ? null : matches.get(0).toAbsolutePath();
        }
    }

    private static void cleanupStaleUpdateJar(Path modsDir) throws IOException {
        Files.createDirectories(modsDir);
        String staleUpdateName = String.join(".", "universalutilitybelt", "update", "jar");
        Files.deleteIfExists(modsDir.resolve(staleUpdateName));
    }

    public static boolean canRestartThroughModrinth() {
        return !checking && !downloading && updateReady && stagedDigest != null && stagedDigest.equals(assetDigest)
                && stagedJar != null && installedJar != null
                && Files.isRegularFile(stagedJar) && Files.isRegularFile(installedJar);
    }

    /** Installs the verified update after shutdown, then relaunches this Modrinth profile. */
    public static void restartThroughModrinth() throws IOException {
        if (!canRestartThroughModrinth()) throw new IOException("Download and verify an update first.");
        try {
            ModrinthRestartHelper.installAndRestart(FabricLoader.getInstance().getGameDir(), stagedJar, installedJar, stagedDigest);
        } catch (ModrinthRestartHelper.UnsupportedEnvironmentException unsupported) {
            status = "Update staged";
            detail = "Automatic restart is unavailable here. Close Minecraft, replace the old mod JAR with "
                    + "universalutilitybelt.update in the active instance's mods folder, then relaunch.";
            return;
        }
        status = "Restarting";
        detail = "Minecraft is closing. The verified JAR will be installed and this Modrinth profile will relaunch.";
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
