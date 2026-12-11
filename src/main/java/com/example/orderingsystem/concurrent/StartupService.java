package com.example.orderingsystem.concurrent;

import com.example.orderingsystem.Cache.AppCache;
import javafx.application.Platform;
import javafx.concurrent.Task;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * PHASE 10 — Startup Preloader
 * PHASE 11 — Background Refresh Scheduler
 *
 * StartupService is responsible for:
 *
 * 1. PRELOADING (Phase 10)
 *    After a successful login, call preloadAfterLogin() to:
 *      - Warm the HikariCP connection pool (first connection is slightly slow)
 *      - Load AppCache: categories, inventory ingredients, packaging, packages
 *    This runs on a background thread so the login screen stays responsive.
 *    Once done, it calls the onComplete callback on the JavaFX thread so
 *    MainController can open the dashboard.
 *
 * 2. BACKGROUND REFRESH (Phase 11)
 *    After the dashboard is showing, call startBackgroundRefresh() to:
 *      - Refresh inventory quantities every 60 seconds (stock can change on other terminals)
 *      - Refresh reservation packages every 5 minutes (admin edits)
 *      - Refresh categories every 5 minutes
 *    All refreshes happen on background threads; the cache is updated
 *    atomically so reads on the FX thread always see a consistent snapshot.
 *
 * Usage:
 *   // In LoginController after successful login:
 *   StartupService.preloadAfterLogin(
 *       () -> openMainApp(),           // called on FX thread when done
 *       ex -> showError(ex)            // called on FX thread on error
 *   );
 *
 *   // In MainController after the window is shown:
 *   StartupService.startBackgroundRefresh();
 *
 *   // In Application.stop():
 *   StartupService.shutdown();
 */
public final class StartupService {

    private static volatile ScheduledFuture<?> refreshHandle;

    private static final ScheduledExecutorService SCHEDULER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "POS-BgRefresh");
                t.setDaemon(true);
                return t;
            });

    private StartupService() {}

    // ── Phase 10: Preload after login ─────────────────────────────────────────

    /**
     * Loads the entire AppCache on a background thread.
     * Calls {@code onComplete} on the FX thread when finished.
     * Calls {@code onError} on the FX thread if any exception occurs.
     *
     * Flow:
     *   LoginController  --success-->  preloadAfterLogin()
     *                                      |
     *                              [background thread]
     *                                AppCache.loadAll()
     *                                      |
     *                              [FX thread callback]
     *                                  onComplete.run()
     *                                  → openMainApp()
     */
    public static void preloadAfterLogin(Runnable onComplete, Consumer<Exception> onError) {
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                updateMessage("Loading app data…");
                AppCache cache = AppCache.getInstance();
                CompletableFuture<Void> f1 = CompletableFuture.runAsync(cache::loadCategories);
                CompletableFuture<Void> f2 = CompletableFuture.runAsync(cache::loadIngredients);
                CompletableFuture<Void> f3 = CompletableFuture.runAsync(cache::loadPackaging);
                CompletableFuture<Void> f4 = CompletableFuture.runAsync(cache::loadReservationPackages);
                CompletableFuture.allOf(f1, f2, f3, f4).join();
                return null;
            }
        };

        task.setOnSucceeded(evt -> Platform.runLater(onComplete));
        task.setOnFailed(evt -> {
            Throwable ex = task.getException();
            Platform.runLater(() -> onError.accept(
                    ex instanceof Exception e ? e : new RuntimeException(ex)));
        });

        Thread t = new Thread(task, "POS-Preloader");
        t.setDaemon(true);
        t.start();
    }

    // ── Phase 11: Background cache refresh ────────────────────────────────────

    /**
     * Starts the background refresh scheduler.
     * Call this once after the main window is visible.
     *
     * Schedule:
     *   - Inventory ingredients: every 60 seconds (quantities change on orders)
     *   - Packaging:             every 90 seconds
     *   - Categories / Packages: every 5 minutes (very rarely change)
     */
    public static void startBackgroundRefresh() {
        if (refreshHandle != null && !refreshHandle.isCancelled()) {
            return; // Already running
        }

        // Inventory — most volatile; refresh every 60 s
        refreshHandle = SCHEDULER.scheduleAtFixedRate(() -> {
            try {
                AppCache.getInstance().loadIngredients();
            } catch (Exception e) {
                System.err.println("[BgRefresh] Ingredient refresh failed: " + e.getMessage());
            }
        }, 60, 60, TimeUnit.SECONDS);

        // Packaging — refresh every 90 s
        SCHEDULER.scheduleAtFixedRate(() -> {
            try {
                AppCache.getInstance().loadPackaging();
            } catch (Exception e) {
                System.err.println("[BgRefresh] Packaging refresh failed: " + e.getMessage());
            }
        }, 90, 90, TimeUnit.SECONDS);

        // Categories + reservation packages — refresh every 5 min
        SCHEDULER.scheduleAtFixedRate(() -> {
            try {
                AppCache.getInstance().loadCategories();
                AppCache.getInstance().loadReservationPackages();
            } catch (Exception e) {
                System.err.println("[BgRefresh] Category/Package refresh failed: " + e.getMessage());
            }
        }, 300, 300, TimeUnit.SECONDS);
    }

    /**
     * Stops the background refresh scheduler.
     * Call from Application.stop().
     */
    public static void shutdown() {
        SCHEDULER.shutdown();
        try {
            SCHEDULER.awaitTermination(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            SCHEDULER.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}