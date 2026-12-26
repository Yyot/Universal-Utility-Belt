package com.universalutilitybelt.client;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Hands a verified updater download to a detached Windows process. The helper
 * waits for Minecraft to exit, replaces the JAR, then asks Modrinth to launch
 * the exact profile that owns the active game directory.
 */
public final class ModrinthRestartHelper {
    private static final String POWERSHELL = """
            param(
                [long]$MinecraftPid,
                [string]$Stage,
                [string]$Target,
                [string]$ProfileName,
                [string]$ModsDir,
                [string]$ExpectedSha256
            )
            $ErrorActionPreference = 'Stop'
            try {
                Wait-Process -Id $MinecraftPid -ErrorAction SilentlyContinue
                Start-Sleep -Milliseconds 750

                # Remove the legacy JAR-suffixed staging file before Modrinth relaunches.
                $staleUpdateJar = Join-Path $ModsDir 'universalutilitybelt.update.jar'
                if (Test-Path -LiteralPath $staleUpdateJar -PathType Leaf) {
                    Remove-Item -LiteralPath $staleUpdateJar -Force
                }

                if (-not (Test-Path -LiteralPath $Stage -PathType Leaf)) {
                    throw "Verified update file is missing: $Stage"
                }
                if (-not (Test-Path -LiteralPath $Target -PathType Leaf)) {
                    throw "Installed mod JAR is missing: $Target"
                }

                $actual = (Get-FileHash -LiteralPath $Stage -Algorithm SHA256).Hash
                if ($actual -ine $ExpectedSha256) {
                    throw "Staged update failed SHA-256 verification (expected $ExpectedSha256, found $actual). Nothing was installed."
                }

                $backup = "$Target.previous"
                if (Test-Path -LiteralPath $backup) {
                    $backup = "$Target.previous.$([DateTime]::UtcNow.ToString('yyyyMMddHHmmss'))"
                }
                Move-Item -LiteralPath $Target -Destination $backup
                try {
                    Move-Item -LiteralPath $Stage -Destination $Target
                } catch {
                    if (-not (Test-Path -LiteralPath $Target) -and (Test-Path -LiteralPath $backup)) {
                        Move-Item -LiteralPath $backup -Destination $Target
                    }
                    throw
                }

                $launcher = Get-CimInstance Win32_Process -ErrorAction SilentlyContinue |
                    Where-Object { $_.Name -match '^Modrinth App([.]exe)?$' -and $_.ExecutablePath } |
                    Select-Object -First 1 -ExpandProperty ExecutablePath

                if (-not $launcher) {
                    $candidate = Join-Path $env:LOCALAPPDATA 'Programs/Modrinth App/Modrinth App.exe'
                    if (Test-Path -LiteralPath $candidate -PathType Leaf) {
                        $launcher = $candidate
                    }
                }

                if (-not $launcher) {
                    $uninstallRoots = @(
                        'HKCU:/Software/Microsoft/Windows/CurrentVersion/Uninstall/*',
                        'HKLM:/Software/Microsoft/Windows/CurrentVersion/Uninstall/*',
                        'HKLM:/Software/WOW6432Node/Microsoft/Windows/CurrentVersion/Uninstall/*'
                    )
                    foreach ($root in $uninstallRoots) {
                        $entry = Get-ItemProperty $root -ErrorAction SilentlyContinue |
                            Where-Object { $_.DisplayName -like '*Modrinth*' } |
                            Select-Object -First 1
                        if ($entry -and $entry.DisplayIcon) {
                            $candidate = ([string]$entry.DisplayIcon -replace ',[0-9]+$','').Trim('"')
                            if (Test-Path -LiteralPath $candidate -PathType Leaf) {
                                $launcher = $candidate
                                break
                            }
                        }
                    }
                }

                if (-not $launcher) {
                    throw 'The update was installed, but Modrinth App could not be located. Open the profile in Modrinth manually.'
                }

                Start-Process -FilePath $launcher -ArgumentList @('--launch', ('"' + $ProfileName + '"'))
            } catch {
                $log = Join-Path $env:TEMP 'UniversalUtilityBelt-updater.log'
                Add-Content -LiteralPath $log -Value ("[{0}] {1}" -f (Get-Date), $_)
            } finally {
                Remove-Item -LiteralPath $PSCommandPath -Force -ErrorAction SilentlyContinue
            }
            """;

    /** Thrown when automatic install-and-relaunch cannot apply here; the caller may fall back to a manual swap. */
    public static final class UnsupportedEnvironmentException extends IOException {
        public UnsupportedEnvironmentException(String message) { super(message); }
    }

    private ModrinthRestartHelper() {}

    public static void installAndRestart(Path gameDir, Path stagedJar, Path installedJar, String expectedSha256) throws IOException {
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) {
            throw new UnsupportedEnvironmentException("Automatic Modrinth restart is currently supported on Windows.");
        }

        Path profileDir = gameDir.toAbsolutePath().normalize();
        Path profilesDir = profileDir.getParent();
        // Modrinth allows users to move its app directory. Validate the stable
        // profiles/<instance> layout, not the parent directory's default name.
        // Requiring the parent to be named "ModrinthApp" incorrectly disables
        // automatic updates for every custom app-directory location.
        if (profilesDir == null
                || !"profiles".equalsIgnoreCase(profilesDir.getFileName().toString())) {
            throw new UnsupportedEnvironmentException("This game directory is not inside a Modrinth profiles folder: " + profileDir);
        }

        Path stage = stagedJar.toAbsolutePath().normalize();
        Path target = installedJar.toAbsolutePath().normalize();
        if (!Files.isRegularFile(stage)) throw new IOException("The verified update file is missing.");
        if (!Files.isRegularFile(target)) throw new IOException("The installed Universal Utility Belt JAR could not be found.");

        if (expectedSha256 == null || expectedSha256.isBlank())
            throw new IOException("No verified SHA-256 is recorded for the staged update; download it again.");
        String expected = expectedSha256.toLowerCase(Locale.ROOT);
        String actual = sha256(stage);
        if (!actual.equals(expected))
            throw new IOException("The staged update no longer matches its verified SHA-256 and was not installed.");

        String profileName = profileDir.getFileName().toString();
        Path script = Files.createTempFile("uub-modrinth-restart-", ".ps1");
        Files.writeString(script, POWERSHELL, StandardCharsets.UTF_8);

        Path log = Path.of(System.getProperty("java.io.tmpdir"), "UniversalUtilityBelt-restart-helper.log");
        Process helper = new ProcessBuilder(
                "powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                "-WindowStyle", "Hidden", "-File", script.toString(),
                "-MinecraftPid", Long.toString(ProcessHandle.current().pid()),
                "-Stage", stage.toString(),
                "-Target", target.toString(),
                "-ProfileName", profileName,
                "-ModsDir", target.getParent().toString(),
                "-ExpectedSha256", expected)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();

        if (!helper.isAlive()) {
            throw new IOException("The Modrinth update helper could not be started.");
        }

        Minecraft.getInstance().stop();
    }

    private static String sha256(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) > 0) digest.update(buffer, 0, read);
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 is unavailable on this JVM.", e);
        }
    }
}
