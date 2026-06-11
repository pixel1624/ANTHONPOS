package com.example.orderingsystem;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/com/example/orderingsystem/Auth/Login.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1000, 680);
        primaryStage.setScene(scene);
        primaryStage.setTitle("POS System — Login");
        primaryStage.setResizable(false);
        primaryStage.centerOnScreen();
        primaryStage.show();
    }
}


