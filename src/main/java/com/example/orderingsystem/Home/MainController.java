package com.example.orderingsystem.Home;

import com.example.orderingsystem.Auth.SessionManager;
import com.example.orderingsystem.Cache.AppCache;
import com.example.orderingsystem.Cache.ViewManager;
import com.example.orderingsystem.concurrent.StartupService;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;

/**
 * PHASE 4 — MainController using ViewManager
 *
 * Changes from original:
 *   1. Navigation uses ViewManager.getView() instead of FXMLLoader.load().
 *      Each FXML is loaded once and then served from cache instantly.
 *
 *   2. After opening, startBackgroundRefresh() is called so inventory
 *      quantities stay current without manual Refresh clicks (Phase 11).
 *
 *   3. Management FXML is only loaded on the first click (lazy load),
 *      not pre-loaded at startup, to keep startup time fast.
 *
 * Everything else (admin guard, nav button logic) is identical to the original.
 */
public class MainController {

    @FXML private StackPane responsiveViewport;
    @FXML private Group      scaleGroup;
    @FXML private BorderPane designRoot;
    @FXML private BorderPane contentPane;
    @FXML private Button     managementButton;

    /*
     * Reference canvas taken from the approved dashboard layout.
     * The entire application is uniformly scaled from this size so every
     * device keeps the same positions, proportions, and visual hierarchy.
     */
    private static final double DESIGN_WIDTH  = 1920.0;
    private static final double DESIGN_HEIGHT = 1010.0;

    private String currentPath = "";

    @FXML
    public void initialize() {
        SessionManager session = SessionManager.getInstance();
        if (session.isAdmin()) {
            managementButton.setVisible(true);
            managementButton.setManaged(true);
        } else {
            managementButton.setVisible(false);
            managementButton.setManaged(false);
        }

        // Start background cache refreshes so inventory numbers stay current
        StartupService.startBackgroundRefresh();

        configureResponsiveScaling();
        loadHome();
    }

    // ── Responsive fixed-ratio application scaling ───────────────────────────

    /**
     * Keeps the approved dashboard composition visually identical on laptops,
     * desktops, and monitors with different resolutions. The whole UI scales
     * uniformly instead of allowing individual sections to stretch differently.
     *
     * Different aspect ratios may show small empty margins. That is intentional:
     * it prevents distortion and preserves the exact approved layout.
     */
    private void configureResponsiveScaling() {
        if (responsiveViewport == null || scaleGroup == null || designRoot == null) {
            System.err.println("[MainController] Responsive layout nodes are missing.");
            return;
        }

        designRoot.setMinSize(DESIGN_WIDTH, DESIGN_HEIGHT);
        designRoot.setPrefSize(DESIGN_WIDTH, DESIGN_HEIGHT);
        designRoot.setMaxSize(DESIGN_WIDTH, DESIGN_HEIGHT);

        responsiveViewport.widthProperty().addListener((obs, oldValue, newValue) -> updateResponsiveScale());
        responsiveViewport.heightProperty().addListener((obs, oldValue, newValue) -> updateResponsiveScale());

        // Run after the first JavaFX layout pass, when viewport dimensions exist.
        Platform.runLater(this::updateResponsiveScale);
    }

    private void updateResponsiveScale() {
        double availableWidth  = responsiveViewport.getWidth();
        double availableHeight = responsiveViewport.getHeight();

        if (availableWidth <= 0 || availableHeight <= 0) return;

        double scale = Math.min(
                availableWidth / DESIGN_WIDTH,
                availableHeight / DESIGN_HEIGHT
        );

        scaleGroup.setScaleX(scale);
        scaleGroup.setScaleY(scale);
    }

    // ── Navigation ────────────────────────────────────────────────────────────

    /**
     * Navigates to the view at the given FXML path.
     *
     * On the FIRST call for a path: ViewManager loads and caches the FXML.
     * On subsequent calls: the cached Node is returned immediately — no SQL,
     * no XML parsing, no new controller instantiation.
     *
     * If the controller implements Refreshable, its refresh() method is called
     * so the view can pull fresh data after being navigated back to.
     */
    private void loadPage(String fxmlPath) {
        // Safety guard — never load the layout into itself
        if (fxmlPath.contains("MainLayout")) {
            System.err.println("[MainController] BLOCKED attempt to load MainLayout into contentPane!");
            return;
        }
        // Do nothing if already showing this page
        if (fxmlPath.equals(currentPath)) return;

        ViewManager.CachedView cached = ViewManager.getInstance().getView(fxmlPath);
        if (cached == null) {
            System.err.println("[MainController] Failed to load: " + fxmlPath);
            return;
        }

        contentPane.setCenter(cached.root);
        currentPath = fxmlPath;

        // If the controller supports explicit refresh, call it
        // so returning to a tab always shows up-to-date data.
        if (cached.controller instanceof Refreshable r) {
            r.refresh();
        }
    }

    // ── Nav button handlers ───────────────────────────────────────────────────

    @FXML
    public void loadHome() {
        loadPage(ViewManager.HOME);
    }

    @FXML
    public void loadOrder() {
        loadPage(ViewManager.ORDER);
    }

    @FXML
    public void loadStocks() {
        loadPage(ViewManager.INVENTORY);
    }

    @FXML
    public void loadReservation() {
        loadPage(ViewManager.RESERVATION);
    }

    @FXML
    public void loadManagement() {
        if (!SessionManager.getInstance().isAdmin()) {
            System.err.println("[MainController] Non-admin attempted to access Management. Blocked.");
            return;
        }
        loadPage(ViewManager.MANAGEMENT);
    }

    // ── Refreshable interface ─────────────────────────────────────────────────

    /**
     * Controllers that want to refresh their data when navigated back to
     * should implement this interface.
     *
     * Example:
     *   public class InventoryController implements Refreshable {
     *       @Override public void refresh() { loadAll(); }
     *   }
     */
    public interface Refreshable {
        void refresh();
    }
}