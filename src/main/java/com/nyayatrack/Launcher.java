package com.nyayatrack;

import javafx.application.Application;

/**
 * Plain main() that starts the JavaFX app.
 * Use this as the "Run" class in an IDE: starting a class that extends Application
 * straight from the classpath fails with "JavaFX runtime components are missing".
 */
public class Launcher {
    public static void main(String[] args) {
        Application.launch(App.class, args);
    }
}
