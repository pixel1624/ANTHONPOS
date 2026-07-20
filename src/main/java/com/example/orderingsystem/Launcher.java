package com.example.orderingsystem;

import javafx.application.Application;

/**
 * Indirect entry point for the packaged .exe.
 *
 * Deliberately does NOT extend javafx.application.Application. When the
 * main class passed to the JVM directly extends Application, the Java
 * launcher runs a special check for a proper JavaFX module on the module
 * path — and fails with "Error: JavaFX runtime components are missing"
 * if JavaFX is only present on the classpath (which is the case here,
 * since we package classpath-style rather than using a jlinked module
 * runtime — see the packaging notes in pom.xml).
 *
 * Routing through this separate, non-Application class sidesteps that
 * check entirely; Application.launch(...) works fine from here even
 * though JavaFX is "just" on the classpath.
 */
public class Launcher {
    public static void main(String[] args) {
        Application.launch(HelloApplication.class, args);
    }
}