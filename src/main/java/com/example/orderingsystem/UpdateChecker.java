package com.example.orderingsystem;

import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks GitHub Releases for a newer ANTHONPOS build, prompts the user, and
 * downloads/launches the installer if they choose to proceed.
 *
 * Ported from the AnthonSoftware testbed. The download step deliberately
 * reads the body as an InputStream rather than using
 * HttpResponse.BodyHandlers.ofFile(...), since combining a file-based body
 * handler with HttpClient.Redirect.ALWAYS produced intermittent
 * NoSuchFileException failures during testing (GitHub's asset URLs redirect
 * through 2 hops before reaching the actual file).
 */
public class UpdateChecker {

    // Shared repo — both collaborators publish releases here.
    private static final String GITHUB_REPO = "pixel1624/ANTHONPOS";

    private static final String UPDATE_DIR_NAME = "ANTHONPOS";
    private static final String INSTALLER_FILE_NAME = "ANTHONPOS-Update.exe";

    // Pulls "tag_name":"v1.0.1" out of the raw JSON without needing a JSON library.
    private static final Pattern TAG_PATTERN = Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"]+)\"");

    // Pulls the first "browser_download_url":"....exe" out of the assets array.
    private static final Pattern EXE_URL_PATTERN =
            Pattern.compile("\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.exe)\"");

    /**
     * @param owner          the Stage to attach dialogs to
     * @param currentVersion e.g. "1.0.0"
     * @param manualTrigger  if true, also informs the user when already up to date
     */
    public static void checkForUpdate(Stage owner, String currentVersion, boolean manualTrigger) {
        new Thread(() -> {
            try {
                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .build();

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create("https://api.github.com/repos/" + GITHUB_REPO + "/releases/latest"))
                        .header("Accept", "application/vnd.github+json")
                        .timeout(Duration.ofSeconds(10))
                        .GET()
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    if (manualTrigger) {
                        final int statusCode = response.statusCode();
                        Platform.runLater(() -> showInfo(owner, "Update check failed",
                                "Couldn't reach the update server (HTTP " + statusCode + ")."));
                    }
                    return;
                }

                String body = response.body();

                Matcher tagMatcher = TAG_PATTERN.matcher(body);
                Matcher urlMatcher = EXE_URL_PATTERN.matcher(body);

                if (!tagMatcher.find() || !urlMatcher.find()) {
                    if (manualTrigger) {
                        Platform.runLater(() -> showInfo(owner, "Update check failed",
                                "Latest release found, but no .exe asset was attached to it."));
                    }
                    return;
                }

                String latestTag = tagMatcher.group(1); // e.g. "v1.0.1"
                String latestVersion = latestTag.startsWith("v") ? latestTag.substring(1) : latestTag;
                String downloadUrl = urlMatcher.group(1);

                if (isNewer(latestVersion, currentVersion)) {
                    Platform.runLater(() -> promptUpdate(owner, currentVersion, latestVersion, downloadUrl));
                } else if (manualTrigger) {
                    Platform.runLater(() -> showInfo(owner, "You're up to date",
                            "You already have the latest version (" + currentVersion + ")."));
                }

            } catch (Exception e) {
                if (manualTrigger) {
                    String msg = "Error: " + e.getMessage();
                    Platform.runLater(() -> showInfo(owner, "Update check failed", msg));
                }
            }
        }).start();
    }

    private static boolean isNewer(String latest, String current) {
        String[] l = latest.split("\\.");
        String[] c = current.split("\\.");
        int len = Math.max(l.length, c.length);
        for (int i = 0; i < len; i++) {
            int lp = i < l.length ? parseIntSafe(l[i]) : 0;
            int cp = i < c.length ? parseIntSafe(c[i]) : 0;
            if (lp != cp) return lp > cp;
        }
        return false;
    }

    private static int parseIntSafe(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); }
        catch (Exception e) { return 0; }
    }

    private static void promptUpdate(Stage owner, String currentVersion, String latestVersion, String downloadUrl) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(owner);
        alert.setTitle("Update available");
        alert.setHeaderText("A new version is available: " + latestVersion);
        alert.setContentText("You're currently on version " + currentVersion + ".\nWould you like to update now?");

        ButtonType proceedBtn = new ButtonType("Proceed");
        ButtonType laterBtn = new ButtonType("Do it later");
        alert.getButtonTypes().setAll(proceedBtn, laterBtn);

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == proceedBtn) {
            downloadAndInstall(owner, downloadUrl);
        }
    }

    private static void downloadAndInstall(Stage owner, String downloadUrl) {
        new Thread(() -> {
            Path updateDir = Paths.get(System.getenv("LOCALAPPDATA"), UPDATE_DIR_NAME, "Updates");
            Path installerFile = updateDir.resolve(INSTALLER_FILE_NAME);
            Path tempFile = updateDir.resolve(INSTALLER_FILE_NAME + ".tmp");

            try {
                HttpClient client = HttpClient.newBuilder()
                        .followRedirects(HttpClient.Redirect.ALWAYS)
                        .connectTimeout(Duration.ofSeconds(15))
                        .build();
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(downloadUrl))
                        .timeout(Duration.ofSeconds(60))
                        .GET()
                        .build();

                Exception lastError = null;
                boolean success = false;

                for (int attempt = 1; attempt <= 4 && !success; attempt++) {
                    try {
                        Files.createDirectories(updateDir);

                        HttpResponse<InputStream> response =
                                client.send(request, HttpResponse.BodyHandlers.ofInputStream());

                        if (response.statusCode() != 200) {
                            final int statusCode = response.statusCode();
                            throw new IOException("Server returned HTTP " + statusCode);
                        }

                        try (InputStream in = response.body();
                             OutputStream out = Files.newOutputStream(tempFile,
                                     StandardOpenOption.CREATE,
                                     StandardOpenOption.WRITE,
                                     StandardOpenOption.TRUNCATE_EXISTING)) {
                            in.transferTo(out);
                        }

                        Files.move(tempFile, installerFile, StandardCopyOption.REPLACE_EXISTING);
                        success = true;
                    } catch (Exception attemptError) {
                        lastError = attemptError;
                        Files.deleteIfExists(tempFile);
                        if (attempt < 4) {
                            Thread.sleep(500L * attempt);
                        }
                    }
                }

                if (!success) {
                    throw lastError != null ? lastError : new IOException("Download failed after retries.");
                }

                new ProcessBuilder(installerFile.toString()).start();
                Platform.runLater(() -> {
                    Platform.exit();
                    System.exit(0);
                });

            } catch (Exception e) {
                java.io.StringWriter sw = new java.io.StringWriter();
                e.printStackTrace(new java.io.PrintWriter(sw));
                String fullTrace = sw.toString();
                Platform.runLater(() -> showInfo(owner, "Update failed", fullTrace));
            }
        }).start();
    }

    private static void showInfo(Stage owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setResizable(true);

        javafx.scene.control.TextArea textArea = new javafx.scene.control.TextArea(message);
        textArea.setEditable(false);
        textArea.setWrapText(true);
        textArea.setPrefWidth(500);
        textArea.setPrefHeight(200);

        alert.getDialogPane().setContent(textArea);
        alert.showAndWait();
    }
}