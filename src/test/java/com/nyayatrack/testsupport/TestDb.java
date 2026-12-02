package com.nyayatrack.testsupport;

import com.nyayatrack.db.Database;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Puts the TEST database back to the data in db/Judiciary.sql, so every test class starts from the same rows.
 * It only ever touches the container "judiciary-test-db" (port 1522), never the demo database.
 */
public final class TestDb {

    private static final String CONTAINER = "judiciary-test-db";

    private TestDb() {
    }

    public static void reset() {
        // safety: the tests must be reading src/test/resources/db.properties (port 1522)
        if (!Database.describe().contains(":1522/")) {
            throw new IllegalStateException("Refusing to reset: tests are not pointed at the test database ("
                    + Database.describe() + ")");
        }
        try {
            Process sqlplus = new ProcessBuilder(
                    "docker", "exec", "-i", CONTAINER,
                    "sqlplus", "-s", "judiciary/judiciary@//localhost/FREEPDB1")
                    .redirectInput(new File("db/Judiciary.sql"))
                    .redirectErrorStream(true)
                    .start();
            String output = new String(sqlplus.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int exit = sqlplus.waitFor();
            if (exit != 0 || !output.contains("Commit complete")) {
                throw new IllegalStateException("Could not load Judiciary.sql into " + CONTAINER
                        + " (is it running? db\\setup-test-db.bat). Output:\n" + output);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not run docker. Is Docker Desktop running?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /**
     * Reads rows straight from the test database with plain SQL (not through the app's DAO code),
     * so a test can check what was really stored. Each row comes back as "value|value|...".
     */
    public static List<String> rows(String sql, Object... params) {
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                int columns = rs.getMetaData().getColumnCount();
                List<String> rows = new ArrayList<>();
                while (rs.next()) {
                    List<String> values = new ArrayList<>();
                    for (int c = 1; c <= columns; c++) {
                        values.add(rs.getString(c));
                    }
                    rows.add(String.join("|", values));
                }
                return rows;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One number from a COUNT(*) query, e.g. count("SELECT COUNT(*) FROM cases"). */
    public static int count(String sql, Object... params) {
        return Integer.parseInt(rows(sql, params).get(0));
    }
}
