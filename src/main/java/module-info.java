module com.example.orderingsystem {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires com.zaxxer.hikari;
    requires okhttp3;
    requires com.google.gson;
    requires org.slf4j;
    requires org.xerial.sqlitejdbc;
    requires java.desktop;
    requires java.net.http;
    requires jdk.crypto.ec;

    opens com.example.orderingsystem to javafx.fxml;
    exports com.example.orderingsystem;

    exports com.example.orderingsystem.MenuManagement;
    opens com.example.orderingsystem.MenuManagement to javafx.fxml;

    exports com.example.orderingsystem.Reservation;
    opens com.example.orderingsystem.Reservation to javafx.fxml;

    exports com.example.orderingsystem.AddFood;
    opens com.example.orderingsystem.AddFood to javafx.fxml;

    exports com.example.orderingsystem.Order;
    opens com.example.orderingsystem.Order to javafx.fxml;

    exports com.example.orderingsystem.Inventory;
    opens com.example.orderingsystem.Inventory to javafx.fxml;

    exports com.example.orderingsystem.Home;
    opens com.example.orderingsystem.Home to javafx.fxml;

    exports com.example.orderingsystem.Database;
    opens com.example.orderingsystem.Database to javafx.fxml;

    exports com.example.orderingsystem.Management;
    opens com.example.orderingsystem.Management to javafx.fxml;

    exports com.example.orderingsystem.Auth;
    opens com.example.orderingsystem.Auth to javafx.fxml;

    exports com.example.orderingsystem.Cache;
    opens com.example.orderingsystem.Cache to javafx.fxml;

    exports com.example.orderingsystem.concurrent;
    opens com.example.orderingsystem.concurrent to javafx.fxml;

    exports com.example.orderingsystem.realtime;
    opens com.example.orderingsystem.realtime to javafx.fxml;

    exports com.example.orderingsystem.sync;
    opens com.example.orderingsystem.sync to javafx.fxml;

    exports com.example.orderingsystem.SalesReport;
    opens com.example.orderingsystem.SalesReport to javafx.fxml;
}