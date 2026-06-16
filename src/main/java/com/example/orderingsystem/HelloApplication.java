package com.example.orderingsystem;

import com.example.orderingsystem.Cache.ViewManager;
import com.example.orderingsystem.Database.DatabasePool;
import com.example.orderingsystem.concurrent.AsyncDataLoader;
import com.example.orderingsystem.concurrent.BackgroundRefreshService;
import com.example.orderingsystem.concurrent.StartupService;
import com.example.orderingsystem.realtime.SupabaseRealtimeService;
import com.example.orderingsystem.sync.LocalDatabase;
import com.example.orderingsystem.sync.SyncManager;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class HelloApplication extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        URL loginUrl = HelloApplication.class
                .getResource("/com/example/orderingsystem/Auth/Login.fxml");

        if (loginUrl == null) {
            throw new RuntimeException("Cannot find Login.fxml — check resource path.");
        }

        FXMLLoader fxmlLoader = new FXMLLoader(loginUrl);
        Scene scene = new Scene(fxmlLoader.load(), 600, 640);
        stage.setTitle("POS System — Login");
        stage.setScene(scene);
        stage.setResizable(false);
        stage.show();

        // Phase 4: Start sync manager (initialises local SQLite DB on first run)
        SyncManager.getInstance().start();
    }

    @Override
    public void stop() throws Exception {
        System.out.println("[App] Shutting down…");

        // Stop services in order (fastest to slowest)
        BackgroundRefreshService.getInstance().stop();
        SupabaseRealtimeService.getInstance().disconnect();
        StartupService.shutdown();
        AsyncDataLoader.shutdown();
        SyncManager.getInstance().stop();

        // Close connections
        DatabasePool.shutdown();
        LocalDatabase.close();

        // Clear caches
        ViewManager.getInstance().clearAll();

        System.out.println("[App] Shutdown complete.");
        super.stop();
    }
}
