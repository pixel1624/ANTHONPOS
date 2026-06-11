package com.example.orderingsystem.Home;

import com.example.orderingsystem.Auth.SessionManager;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;

import java.io.IOException;
import java.net.URL;

public class MainController {

    @FXML private BorderPane contentPane;
    @FXML private Button     managementButton;

    private String currentPage = "";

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
        loadHome();
    }

    private void loadPage(String absoluteFxmlPath) {
        if (absoluteFxmlPath.contains("MainLayout")) {
            System.err.println("[MainController] BLOCKED attempt to load MainLayout into contentPane!");
            return;
        }
        if (absoluteFxmlPath.equals(currentPage)) return;

        try {
            URL url = MainController.class.getResource(absoluteFxmlPath);
            if (url == null) {
                System.err.println("[MainController] FXML not found: " + absoluteFxmlPath);
                return;
            }
            Node view = FXMLLoader.load(url);
            contentPane.setCenter(view);
            currentPage = absoluteFxmlPath;
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void loadHome() {
        loadPage("/com/example/orderingsystem/Home/Main.fxml");
    }

    @FXML
    public void loadOrder() {
        loadPage("/com/example/orderingsystem/Ordering/Order.fxml");
    }

    @FXML
    public void loadStocks() {
        loadPage("/com/example/orderingsystem/Inventory/Inventory.fxml");
    }

    @FXML
    public void loadReservation() {
        loadPage("/com/example/orderingsystem/Reservation/Reservation.fxml");
    }

    @FXML
    public void loadManagement() {
        // Only admins should reach here, but double-check anyway
        if (!SessionManager.getInstance().isAdmin()) {
            System.err.println("[MainController] Non-admin attempted to access Management. Blocked.");
            return;
        }
        loadPage("/com/example/orderingsystem/Management/Management.fxml");
    }
}