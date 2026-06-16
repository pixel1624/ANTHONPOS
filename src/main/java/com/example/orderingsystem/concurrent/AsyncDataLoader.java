package com.example.orderingsystem.concurrent;

import javafx.concurrent.Task;
import javafx.scene.control.ProgressIndicator;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * PHASE 2 — Async Data Loader
 *
 * Provides a simple, consistent pattern for running database work on a
 * background thread and delivering results back to the JavaFX thread.
 *
 * Usage example (in a controller):
 *
 *   AsyncDataLoader.run(
 *       () -> OrderDAO.getAllOrders(),          // runs on background thread
 *       orders -> ordersTable.setItems(         // runs back on FX thread
 *                     FXCollections.observableArrayList(orders)),
 *       ex -> showError(ex.getMessage()),       // error handler on FX thread
 *       progressIndicator                       // shown while loading (optional)
 *   );
 *
 * This completely eliminates UI freezes caused by SQL calls on the FX thread.
 */
public final class AsyncDataLoader {

    /**
     * Shared thread pool for background DB tasks.
     * - Daemon threads so the JVM can exit cleanly.
     * - Fixed at 4 threads to match HikariCP's connection pool sizing.
     */
    private static final ExecutorService EXECUTOR =
            Executors.newFixedThreadPool(4, r -> {
                Thread t = new Thread(r, "POS-DBWorker");
                t.setDaemon(true);
                return t;
            });

    private AsyncDataLoader() {}

    // ── Core method ───────────────────────────────────────────────────────────

    /**
     * Runs {@code backgroundWork} on a daemon thread pool thread.
     * On success, calls {@code onSuccess} on the JavaFX Application Thread.
     * On failure, calls {@code onError} on the JavaFX Application Thread.
     *
     * @param backgroundWork  Supplier that does SQL / heavy work (NOT on FX thread)
     * @param onSuccess       Consumer called with the result (on FX thread)
     * @param onError         Consumer called with the exception (on FX thread)
     * @param indicator       Optional ProgressIndicator — shown while loading,
     *                        hidden when done. Pass null to skip.
     */
    public static <T> void run(
            Supplier<T> backgroundWork,
            Consumer<T> onSuccess,
            Consumer<Exception> onError,
            ProgressIndicator indicator) {

        // Show spinner immediately (we are already on the FX thread here)
        if (indicator != null) {
            indicator.setVisible(true);
            indicator.setManaged(true);
        }

        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return backgroundWork.get();
            }
        };

        task.setOnSucceeded(evt -> {
            if (indicator != null) {
                indicator.setVisible(false);
                indicator.setManaged(false);
            }
            onSuccess.accept(task.getValue());
        });

        task.setOnFailed(evt -> {
            if (indicator != null) {
                indicator.setVisible(false);
                indicator.setManaged(false);
            }
            Throwable ex = task.getException();
            onError.accept(ex instanceof Exception e ? e
                    : new RuntimeException(ex.getMessage(), ex));
        });

        EXECUTOR.submit(task);
    }

    // ── Convenience overload — no ProgressIndicator ────────────────────────────

    public static <T> void run(
            Supplier<T> backgroundWork,
            Consumer<T> onSuccess,
            Consumer<Exception> onError) {
        run(backgroundWork, onSuccess, onError, null);
    }

    // ── Fire-and-forget (for write operations) ────────────────────────────────

    /**
     * Runs a Runnable on the background pool. Useful for INSERT/UPDATE/DELETE
     * where you don't need a return value on the UI.
     *
     * @param work      The database write operation
     * @param onDone    Called on the FX thread after success (may be null)
     * @param onError   Called on the FX thread on failure
     */
    public static void runVoid(
            Runnable work,
            Runnable onDone,
            Consumer<Exception> onError) {

        run(
                () -> { work.run(); return null; },
                ignored -> { if (onDone != null) onDone.run(); },
                onError
        );
    }

    // ── Graceful shutdown ─────────────────────────────────────────────────────

    /**
     * Signals the thread pool to shut down and waits up to 5 seconds.
     * Call from Application.stop().
     */
    public static void shutdown() {
        EXECUTOR.shutdown();
        try {
            if (!EXECUTOR.awaitTermination(5, TimeUnit.SECONDS)) {
                EXECUTOR.shutdownNow();
            }
        } catch (InterruptedException e) {
            EXECUTOR.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}