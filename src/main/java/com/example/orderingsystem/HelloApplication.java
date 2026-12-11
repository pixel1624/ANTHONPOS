package com.example.orderingsystem;

import com.example.orderingsystem.Cache.ViewManager;
import com.example.orderingsystem.Database.DatabasePool;
import com.example.orderingsystem.Home.HomeController;
import com.example.orderingsystem.Management.ManagementController;
import com.example.orderingsystem.SalesReport.SalesReportService;
import com.example.orderingsystem.concurrent.AsyncDataLoader;
import com.example.orderingsystem.concurrent.BackgroundRefreshService;
import com.example.orderingsystem.concurrent.StartupService;
import com.example.orderingsystem.realtime.SupabaseRealtimeService;
import com.example.orderingsystem.sync.LocalDatabase;
import com.example.orderingsystem.sync.SyncManager;
import javafx.application.Application;
import javafx.scene.image.Image;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class HelloApplication extends Application {

    // Bump this on every release you tag on GitHub
    public static final String CURRENT_VERSION = "1.1.5";

    @Override
    public void start(Stage stage) throws IOException {
        URL loginUrl = HelloApplication.class
                .getResource("/com/example/orderingsystem/Auth/Login.fxml");

        if (loginUrl == null) {
            throw new RuntimeException("Cannot find Login.fxml — check resource path.");
        }

        FXMLLoader fxmlLoader = new FXMLLoader(loginUrl);
        Scene scene = new Scene(fxmlLoader.load(), 600, 640);
        stage.setTitle("Zeny's Cuisine " + "Version: " + CURRENT_VERSION);
        stage.setScene(scene);
        stage.setResizable(false);

        Image logoIcon = new Image(getClass().getResourceAsStream("/com/example/orderingsystem/Zeny's & Kids Cuisine Image/ZenyKidsCuisine.png"));
        stage.getIcons().add(logoIcon);


        stage.show();

        // Check for updates once the login screen is visible, so the
        // "Proceed / Do it later" dialog appears on top of it.
        // manualTrigger=false: stay silent if already up to date, only
        // surface a dialog when there's actually a newer version.
        UpdateChecker.checkForUpdate(stage, CURRENT_VERSION, false);

        // Phase 4: Start sync manager (initializes local SQLite DB on first run)
        SyncManager.getInstance().start();
    }

    @Override
    public void stop() throws Exception {
        System.out.println("[App] Shutting down…");

        // Stop HomeController & ManagementController auto-refresh schedulers
        stopHomeControllerAutoRefresh();
        stopManagementAutoRefresh();

        // Stop services in order (fastest to slowest)
        BackgroundRefreshService.getInstance().stop();
        SupabaseRealtimeService.getInstance().disconnect();
        StartupService.shutdown();
        AsyncDataLoader.shutdown();
        SyncManager.getInstance().stop();
        SalesReportService.shutdown();

        // Close connections
        DatabasePool.shutdown();
        LocalDatabase.close();

        // Clear caches
        ViewManager.getInstance().clearAll();

        System.out.println("[App] Shutdown complete.");
        super.stop();
    }

    /**
     * Stops the HomeController's auto-refresh schedulers if the home view
     * has been loaded and cached. This prevents thread leaks on shutdown.
     */
    private void stopHomeControllerAutoRefresh() {
        try {
            // Check if HOME view was ever loaded and cached
            if (ViewManager.getInstance().isCached(ViewManager.HOME)) {
                ViewManager.CachedView homeView = ViewManager.getInstance().getView(ViewManager.HOME);
                if (homeView != null && homeView.controller instanceof HomeController) {
                    HomeController homeController = (HomeController) homeView.controller;
                    homeController.stopAutoRefresh();
                    System.out.println("[App] HomeController auto-refresh stopped.");
                }
            }
        } catch (Exception e) {
            System.err.println("[App] Error stopping HomeController auto-refresh: " + e.getMessage());
        }
    }

    private void stopManagementAutoRefresh() {
        try {
            if (ViewManager.getInstance().isCached(ViewManager.MANAGEMENT)) {
                ViewManager.CachedView mgmtView = ViewManager.getInstance().getView(ViewManager.MANAGEMENT);
                if (mgmtView != null && mgmtView.controller instanceof ManagementController mc) {
                    mc.stopSalesAutoRefresh();
                    System.out.println("[App] ManagementController sales auto-refresh stopped.");
                }
            }
        } catch (Exception e) {
            System.err.println("[App] Error stopping ManagementController auto-refresh: " + e.getMessage());
        }
    }
}