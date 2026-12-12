package com.expense.dao;

import com.expense.model.Category;
import com.expense.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC Data Access Object for user categories and monthly budget limits.
 */
public class CategoryDAO {

    public List<Category> findByUser(int userId) throws SQLException {
        String sql = "SELECT id, user_id, name, type, monthly_budget FROM categories " +
                     "WHERE user_id = ? ORDER BY type DESC, name ASC";
        List<Category> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public Category findByIdAndUser(int categoryId, int userId) throws SQLException {
        String sql = "SELECT id, user_id, name, type, monthly_budget FROM categories WHERE id = ? AND user_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    public Category create(int userId, String name, String type, double monthlyBudget) throws SQLException {
        String sql = "INSERT INTO categories (user_id, name, type, monthly_budget) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, userId);
            ps.setString(2, name.trim());
            ps.setString(3, type);
            ps.setDouble(4, Math.max(0.0, monthlyBudget));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return new Category(keys.getInt(1), userId, name.trim(), type, Math.max(0.0, monthlyBudget));
                }
            }
        }
        throw new SQLException("Failed to create category.");
    }

    public boolean updateBudget(int categoryId, int userId, double monthlyBudget) throws SQLException {
        String sql = "UPDATE categories SET monthly_budget = ? WHERE id = ? AND user_id = ? AND type = 'EXPENSE'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, Math.max(0.0, monthlyBudget));
            ps.setInt(2, categoryId);
            ps.setInt(3, userId);
            return ps.executeUpdate() > 0;
        }
    }

    private Category mapRow(ResultSet rs) throws SQLException {
        return new Category(
                rs.getInt("id"),
                rs.getInt("user_id"),
                rs.getString("name"),
                rs.getString("type"),
                rs.getDouble("monthly_budget")
        );
    }
}
