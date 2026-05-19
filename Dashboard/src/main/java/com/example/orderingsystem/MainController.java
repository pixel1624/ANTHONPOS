package com.example.orderingsystem;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;

import java.io.IOException;

public class MainController {

    @FXML
    private BorderPane contentPane;

    @FXML
    public void initialize() {
        try {
            loadPage("Home/Home.fxml");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void loadPage(String fxml) throws IOException {
        Node view = FXMLLoader.load(getClass().getResource(fxml));
        contentPane.setCenter(view);
    }

    @FXML
    public void loadHome() {
        try {
            loadPage("Home/Home.fxml");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void loadOrder() {
        try {
            loadPage("Ordering/Order.fxml");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void loadStocks() {
        try {
            loadPage("Inventory/Inventory.fxml");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void loadReservation() {
        try {
            loadPage("Reservation/Reservation.fxml");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void loadSales() {
        try {
            loadPage("SalesReport/Sales Report.fxml");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    @FXML
    public void loadMenuManagement() {
        try {
            loadPage("MenuManagement/MenuManagement.fxml");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}