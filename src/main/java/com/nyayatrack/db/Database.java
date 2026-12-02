package com.nyayatrack.db;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * The ONLY place where Java opens a connection to the Oracle database.
 * Settings come from src/main/resources/db.properties.
 */
public final class Database {

    private static final Properties SETTINGS = loadSettings();

    private Database() {
    }

    /** Reads db.url, db.user and db.password from db.properties on the classpath. */
    private static Properties loadSettings() {
        Properties props = new Properties();
        try (InputStream in = Database.class.getResourceAsStream("/db.properties")) {
            if (in == null) {
                throw new IllegalStateException("db.properties not found in src/main/resources");
            }
            props.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read db.properties", e);
        }
        return props;
    }

    /**
     * Opens a new JDBC connection. Callers close it with try-with-resources.
     * The Oracle driver (ojdbc11.jar) registers itself, so no Class.forName is needed.
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                SETTINGS.getProperty("db.url"),
                SETTINGS.getProperty("db.user"),
                SETTINGS.getProperty("db.password"));
    }

    /** Shown in the window footer so you can see which database the app uses. */
    public static String describe() {
        return SETTINGS.getProperty("db.user") + " @ " + SETTINGS.getProperty("db.url");
    }
}
