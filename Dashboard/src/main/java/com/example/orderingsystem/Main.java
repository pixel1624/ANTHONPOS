package com.example.orderingsystem;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage stage) throws Exception {

        FXMLLoader loader = new FXMLLoader(
                Main.class.getResource("Home/MainLayout.fxml")
        );

        Scene scene = new Scene(loader.load(), 1200, 800);
        stage.setTitle("Anthon System");
        stage.setMaximized(true);
        stage.setScene(scene);
        stage.show();
    }
}


