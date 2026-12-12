package com.expense.dao;

import com.expense.model.User;
import com.expense.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * JDBC Data Access Object for User authentication and registration.
 */
public class UserDAO {

    public User findByEmail(String email) throws SQLException {
        String sql = "SELECT id, full_name, email, password_hash FROM users WHERE email = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    public User findById(int id) throws SQLException {
        String sql = "SELECT id, full_name, email, password_hash FROM users WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    /**
     * Registers a new user and seeds default categories atomically using a JDBC transaction.
     */
    public User createUser(String fullName, String email, String passwordHash) throws SQLException {
        String insertUserSql = "INSERT INTO users (full_name, email, password_hash) VALUES (?, ?, ?)";
        String insertCatSql = "INSERT INTO categories (user_id, name, type, monthly_budget) VALUES (?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement userPs = conn.prepareStatement(insertUserSql, Statement.RETURN_GENERATED_KEYS)) {
                userPs.setString(1, fullName.trim());
                userPs.setString(2, email.trim().toLowerCase());
                userPs.setString(3, passwordHash);
                userPs.executeUpdate();

                int userId;
                try (ResultSet keys = userPs.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Failed to retrieve generated user ID.");
                    }
                    userId = keys.getInt(1);
                }

                Object[][] defaults = {
                        {"Salary / Allowance", "INCOME", 0.00},
                        {"Freelance / Bonus", "INCOME", 0.00},
                        {"Food & Dining", "EXPENSE", 4000.00},
                        {"Rent & Hostel", "EXPENSE", 6000.00},
                        {"Travel & Commute", "EXPENSE", 1500.00},
                        {"Utilities & Recharge", "EXPENSE", 1200.00},
                        {"Shopping & Other", "EXPENSE", 2000.00}
                };
                try (PreparedStatement catPs = conn.prepareStatement(insertCatSql)) {
                    for (Object[] row : defaults) {
                        catPs.setInt(1, userId);
                        catPs.setString(2, (String) row[0]);
                        catPs.setString(3, (String) row[1]);
                        catPs.setDouble(4, (Double) row[2]);
                        catPs.addBatch();
                    }
                    catPs.executeBatch();
                }

                conn.commit();
                return new User(userId, fullName.trim(), email.trim().toLowerCase(), passwordHash);
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt("id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("password_hash")
        );
    }
}
