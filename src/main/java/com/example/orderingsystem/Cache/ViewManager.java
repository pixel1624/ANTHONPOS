package com.example.orderingsystem.Cache;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;

import java.io.IOException;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/**
 * PHASE 4 — ViewManager: Cached FXML Loading
 *
 * Problem being solved:
 *   MainController.loadPage() calls FXMLLoader.load(url) on every navigation
 *   click. FXMLLoader parses XML, instantiates the controller, and builds
 *   the full scene graph every time — even for the same FXML.
 *
 * Solution:
 *   Load each FXML once, cache the root Node and its controller.
 *   On subsequent navigations, return the cached node instantly.
 *
 * Usage in MainController:
 *
 *   // Replace:
 *   Node view = FXMLLoader.load(url);
 *
 *   // With:
 *   ViewManager.CachedView cached = ViewManager.getInstance().getView(path);
 *   Node view = cached.root;
 *   // Optionally call a refresh method on the controller:
 *   if (cached.controller instanceof HomeController c) c.refresh();
 *
 * Important notes:
 *  - Controllers whose initialize() loads data from DB will only execute ONCE.
 *    Add a public refresh() method to any controller that needs re-fresh
 *    when its tab is navigated back to.
 *  - The Management FXML (heavy, admin-only) is pre-loaded lazily on first click.
 *  - Dialogs (Add Food, FoodSettings, etc.) should NOT be cached here because
 *    they carry per-invocation state. Use new FXMLLoader each time for those.
 */
public class ViewManager {

    // ── Singleton ─────────────────────────────────────────────────────────────

    private static volatile ViewManager instance;

    public static ViewManager getInstance() {
        if (instance == null) {
            synchronized (ViewManager.class) {
                if (instance == null) instance = new ViewManager();
            }
        }
        return instance;
    }

    private ViewManager() {}

    // ── Cache ─────────────────────────────────────────────────────────────────

    /**
     * Holds both the scene-graph root and the controller instance.
     * Callers can cast controller to the specific type to call refresh().
     */
    public static final class CachedView {
        public final Node   root;
        public final Object controller;

        CachedView(Node root, Object controller) {
            this.root       = root;
            this.controller = controller;
        }
    }

    /** Key: absolute FXML resource path (e.g. "/com/example/orderingsystem/Home/Main.fxml") */
    private final Map<String, CachedView> cache = new HashMap<>();

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Returns a CachedView for the given FXML path, loading it the first time
     * and returning the cached version on every subsequent call.
     *
     * @param fxmlPath absolute resource path starting with "/"
     * @return CachedView containing root node and controller, or null on error
     */
    public CachedView getView(String fxmlPath) {
        if (cache.containsKey(fxmlPath)) {
            return cache.get(fxmlPath);
        }
        return loadAndCache(fxmlPath);
    }

    /**
     * Force-reloads an FXML (bypassing cache).
     * Use this when a view must be fully re-initialised (e.g., after major data change).
     */
    public CachedView reload(String fxmlPath) {
        cache.remove(fxmlPath);
        return loadAndCache(fxmlPath);
    }

    /**
     * Returns true if the FXML has already been loaded and cached.
     */
    public boolean isCached(String fxmlPath) {
        return cache.containsKey(fxmlPath);
    }

    /**
     * Removes a specific view from the cache so it will be reloaded next time.
     */
    public void invalidate(String fxmlPath) {
        cache.remove(fxmlPath);
    }

    /** Clears all cached views. Call on logout to release memory. */
    public void clearAll() {
        cache.clear();
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private CachedView loadAndCache(String fxmlPath) {
        try {
            URL url = ViewManager.class.getResource(fxmlPath);
            if (url == null) {
                System.err.println("[ViewManager] FXML not found: " + fxmlPath);
                return null;
            }
            FXMLLoader loader = new FXMLLoader(url);
            Parent root       = loader.load();
            Object controller = loader.getController();
            CachedView view   = new CachedView(root, controller);
            cache.put(fxmlPath, view);
            return view;
        } catch (IOException e) {
            System.err.println("[ViewManager] Failed to load FXML: " + fxmlPath);
            e.printStackTrace();
            return null;
        }
    }

    // ── FXML path constants (avoids magic strings in controllers) ─────────────

    public static final String HOME        = "/com/example/orderingsystem/Home/Main.fxml";
    public static final String ORDER       = "/com/example/orderingsystem/Ordering/Order.fxml";
    public static final String INVENTORY   = "/com/example/orderingsystem/Inventory/Inventory.fxml";
    public static final String RESERVATION = "/com/example/orderingsystem/Reservation/Reservation.fxml";
    public static final String MANAGEMENT  = "/com/example/orderingsystem/Management/Management.fxml";
    public static final String SALES_REPORT = "/com/example/orderingsystem/SalesReport/SalesReport.fxml";
}