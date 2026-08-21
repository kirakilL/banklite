package com.bankapp.dao;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Central place for obtaining JDBC connections and bootstrapping the
 * schema. SQLite is an embedded relational database: the whole database
 * lives in a single local file (bank.db), so the project runs anywhere
 * with zero setup, while the SQL itself (DDL, DML, joins, transactions)
 * is standard.
 *
 * The class is final (not meant to be extended) with a private
 * constructor (never instantiated) — everything here is static because
 * connection management is application-level, not per-object, state.
 */
public final class Database {

    private static final String DEFAULT_URL = "jdbc:sqlite:bank.db";

    /** Overridable so tests can point at a throwaway database file. */
    private static String url = DEFAULT_URL;

    private Database() {
        // Utility class: no instances.
    }

    public static void useDatabase(String jdbcUrl) {
        url = jdbcUrl;
    }

    /**
     * Opens a new connection. SQLite needs foreign-key enforcement
     * switched on per connection — without it, FOREIGN KEY constraints
     * are parsed but silently ignored.
     */
    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(url);
        try (Statement pragma = conn.createStatement()) {
            pragma.execute("PRAGMA foreign_keys = ON");
        }
        return conn;
    }

    /**
     * Creates the tables (DDL) and inserts seed data (DML) the first time
     * the application runs against an empty database file.
     */
    public static void initialize() throws SQLException {
        // try-with-resources: the connection is closed automatically at the
        // end of the block, even if an exception is thrown inside it.
        try (Connection conn = getConnection()) {
            if (tableExists(conn, "customers")) {
                return; // schema already in place
            }
            runScript(conn, "/schema.sql");
            runScript(conn, "/seed.sql");
        }
    }

    private static boolean tableExists(Connection conn, String tableName) throws SQLException {
        String sql = "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?";
        try (var stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tableName);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Reads a .sql file from the classpath and executes it statement by statement. */
    private static void runScript(Connection conn, String resourcePath) throws SQLException {
        String script = readResource(resourcePath);

        // Strip line comments, then split the script on semicolons.
        StringBuilder cleaned = new StringBuilder();
        for (String line : script.split("\n")) {
            String trimmed = line.trim();
            if (!trimmed.startsWith("--")) {
                cleaned.append(line).append('\n');
            }
        }

        try (Statement stmt = conn.createStatement()) {
            for (String statementSql : cleaned.toString().split(";")) {
                if (!statementSql.isBlank()) {
                    stmt.execute(statementSql);
                }
            }
        }
    }

    private static String readResource(String resourcePath) {
        InputStream in = Database.class.getResourceAsStream(resourcePath);
        if (in == null) {
            throw new IllegalStateException("Missing classpath resource: " + resourcePath);
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            // Classic while loop: keep reading until the stream is exhausted.
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to read resource " + resourcePath, e);
        }
        return sb.toString();
    }
}
