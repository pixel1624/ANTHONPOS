package com.example.orderingsystem.concurrent;

import com.example.orderingsystem.Cache.AppCache;
import javafx.application.Platform;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * PHASE 1 — Background Refresh Service
 *
 * Automatically keeps all AppCache ObservableLists current without any
 * manual Refresh button clicks.
 *
 * Refresh intervals (tuned for Supabase free tier — avoids rate limits):
 *   - Orders / Active Orders : every 5 seconds  (high volatility)
 *   - Inventory Ingredients  : every 10 seconds (changes on order completion)
 *   - Packaging              : every 15 seconds
 *   - Categories             : every 60 seconds (rarely changes)
 *   - Reservation Packages   : every 60 seconds (admin edits only)
 *
 * All refreshes run on daemon threads. AppCache.refresh*() methods use
 * Platform.runLater internally, so the FX thread is never blocked.
 *
 * Duplicate-request guard:
 *   Each refresh slot has an AtomicBoolean "in-flight" flag. If a refresh
 *   is already running when the next tick fires, the tick is skipped.
 *   This prevents queue build-up on a slow network connection.
 *
 * Usage:
 *   BackgroundRefreshService.getInstance().start();   // after login
 *   BackgroundRefreshService.getInstance().stop();    // on logout / app stop
 *   BackgroundRefreshService.getInstance().forceRefreshAll(); // manual trigger
 */
public final class BackgroundRefreshService {

    // ── Singleton ─────────────────────────────────────────────────────────────

    private static volatile BackgroundRefreshService instance;

    public static BackgroundRefreshService getInstance() {
        if (instance == null) {
            synchronized (BackgroundRefreshService.class) {
                if (instance == null) instance = new BackgroundRefreshService();
            }
        }
        return instance;
    }

    private BackgroundRefreshService() {}

    // ── Internal state ────────────────────────────────────────────────────────

    private ScheduledExecutorService scheduler;
    private volatile boolean running = false;

    // In-flight guards — prevent overlapping requests
    private final AtomicBoolean ordersInFlight      = new AtomicBoolean(false);
    private final AtomicBoolean ingredientsInFlight = new AtomicBoolean(false);
    private final AtomicBoolean packagingInFlight   = new AtomicBoolean(false);
    private final AtomicBoolean categoriesInFlight  = new AtomicBoolean(false);
    private final AtomicBoolean packagesInFlight    = new AtomicBoolean(false);

    // ── Start / Stop ──────────────────────────────────────────────────────────

    /**
     * Starts the background refresh scheduler.
     * Safe to call multiple times — subsequent calls are no-ops if already running.
     */
    public synchronized void start() {
        if (running) return;

        scheduler = Executors.newScheduledThreadPool(3, r -> {
            Thread t = new Thread(r, "POS-BgRefresh");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY); // DB threads should not starve the FX thread
            return t;
        });

        // Orders — most volatile (5 s)
        scheduler.scheduleAtFixedRate(
                guardedRefresh(ordersInFlight, AppCache.getInstance()::refreshOrders),
                3, 5, TimeUnit.SECONDS);

        // Ingredients — changes when orders are completed (10 s)
        scheduler.scheduleAtFixedRate(
                guardedRefresh(ingredientsInFlight, AppCache.getInstance()::refreshIngredients),
                5, 10, TimeUnit.SECONDS);

        // Packaging (15 s)
        scheduler.scheduleAtFixedRate(
                guardedRefresh(packagingInFlight, AppCache.getInstance()::refreshPackaging),
                7, 15, TimeUnit.SECONDS);

        // Categories + Reservation Packages (60 s)
        scheduler.scheduleAtFixedRate(
                guardedRefresh(categoriesInFlight, AppCache.getInstance()::refreshCategories),
                10, 60, TimeUnit.SECONDS);

        scheduler.scheduleAtFixedRate(
                guardedRefresh(packagesInFlight, AppCache.getInstance()::refreshReservationPackages),
                12, 60, TimeUnit.SECONDS);

        running = true;
    }

    /**
     * Stops all scheduled refreshes.
     * Call on logout or Application.stop().
     */
    public synchronized void stop() {
        if (!running || scheduler == null) return;
        scheduler.shutdown();
        try {
            scheduler.awaitTermination(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        running = false;
    }

    /**
     * Triggers an immediate refresh of all data buckets.
     * Useful when the user manually clicks a Refresh button or after a write operation.
     * Runs on a new daemon thread so the FX thread is not blocked.
     */
    public void forceRefreshAll() {
        Thread t = new Thread(() -> {
            AppCache cache = AppCache.getInstance();
            cache.refreshOrders();
            cache.refreshIngredients();
            cache.refreshPackaging();
            cache.refreshCategories();
            cache.refreshReservationPackages();
        }, "POS-ForceRefresh");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Triggers an immediate refresh of only the orders.
     * Called after placing or updating an order.
     */
    public void forceRefreshOrders() {
        Thread t = new Thread(
                AppCache.getInstance()::refreshOrders,
                "POS-ForceRefreshOrders");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Triggers an immediate refresh of inventory.
     * Called after completing an order (stock deducted).
     */
    public void forceRefreshInventory() {
        Thread t = new Thread(
                AppCache.getInstance()::refreshIngredients,
                "POS-ForceRefreshInventory");
        t.setDaemon(true);
        t.start();
    }

    public boolean isRunning() { return running; }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Wraps a Runnable with an in-flight guard.
     * If the flag is already true (a previous run hasn't finished), the tick is skipped.
     */
    private Runnable guardedRefresh(AtomicBoolean flag, Runnable work) {
        return () -> {
            if (flag.compareAndSet(false, true)) {
                try {
                    work.run();
                } catch (Exception e) {
                    System.err.println("[BgRefresh] Error: " + e.getMessage());
                } finally {
                    flag.set(false);
                }
            }
            // else: previous tick still running — skip this one
        };
    }
}
