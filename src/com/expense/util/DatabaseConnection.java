package com.expense.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Centralized JDBC connection factory for MySQL.
 */
public final class DatabaseConnection {
    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3306/expense_tracker?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("MySQL JDBC Driver not found on classpath.", e);
        }
    }

    private DatabaseConnection() {}

    public static Connection getConnection() throws SQLException {
        String url = Config.get("db.url", DEFAULT_URL);
        String user = Config.get("db.user", "root");
        String password = Config.get("db.password", "root123");
        return DriverManager.getConnection(url, user, password);
    }
}
