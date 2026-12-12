package com.expense.dao;

import com.expense.model.BudgetStatus;
import com.expense.model.Transaction;
import com.expense.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC Data Access Object for income/expense transactions and monthly SQL aggregations.
 */
public class TransactionDAO {

    public List<Transaction> findByUserAndMonth(int userId, String yearMonth, Integer categoryId, String search)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT t.id, t.user_id, t.category_id, c.name AS category_name, " +
                "t.amount, t.type, t.description, DATE_FORMAT(t.txn_date, '%Y-%m-%d') AS txn_date " +
                "FROM transactions t " +
                "INNER JOIN categories c ON t.category_id = c.id " +
                "WHERE t.user_id = ? AND DATE_FORMAT(t.txn_date, '%Y-%m') = ? "
        );

        List<Object> params = new ArrayList<>();
        params.add(userId);
        params.add(yearMonth);

        if (categoryId != null && categoryId > 0) {
            sql.append("AND t.category_id = ? ");
            params.add(categoryId);
        }
        if (search != null && !search.isBlank()) {
            sql.append("AND (LOWER(t.description) LIKE ? OR LOWER(c.name) LIKE ?) ");
            String pattern = "%" + search.trim().toLowerCase() + "%";
            params.add(pattern);
            params.add(pattern);
        }
        sql.append("ORDER BY t.txn_date DESC, t.id DESC");

        List<Transaction> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Transaction t = new Transaction();
                    t.setId(rs.getInt("id"));
                    t.setUserId(rs.getInt("user_id"));
                    t.setCategoryId(rs.getInt("category_id"));
                    t.setCategoryName(rs.getString("category_name"));
                    t.setAmount(rs.getDouble("amount"));
                    t.setType(rs.getString("type"));
                    t.setDescription(rs.getString("description"));
                    t.setTxnDate(rs.getString("txn_date"));
                    list.add(t);
                }
            }
        }
        return list;
    }

    public Transaction create(Transaction txn) throws SQLException {
        String sql = "INSERT INTO transactions (user_id, category_id, amount, type, description, txn_date) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, txn.getUserId());
            ps.setInt(2, txn.getCategoryId());
            ps.setDouble(3, txn.getAmount());
            ps.setString(4, txn.getType());
            ps.setString(5, txn.getDescription().trim());
            ps.setDate(6, Date.valueOf(txn.getTxnDate()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    txn.setId(keys.getInt(1));
                }
            }
            return txn;
        }
    }

    public boolean update(Transaction txn) throws SQLException {
        String sql = "UPDATE transactions SET category_id = ?, amount = ?, type = ?, description = ?, txn_date = ? " +
                     "WHERE id = ? AND user_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, txn.getCategoryId());
            ps.setDouble(2, txn.getAmount());
            ps.setString(3, txn.getType());
            ps.setString(4, txn.getDescription().trim());
            ps.setDate(5, Date.valueOf(txn.getTxnDate()));
            ps.setInt(6, txn.getId());
            ps.setInt(7, txn.getUserId());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int id, int userId) throws SQLException {
        String sql = "DELETE FROM transactions WHERE id = ? AND user_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    /**
     * Returns [totalIncome, totalExpense] for a given user and month (YYYY-MM).
     */
    public double[] getMonthlyTotals(int userId, String yearMonth) throws SQLException {
        String sql = "SELECT " +
                     "COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE 0 END), 0) AS total_income, " +
                     "COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS total_expense " +
                     "FROM transactions " +
                     "WHERE user_id = ? AND DATE_FORMAT(txn_date, '%Y-%m') = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, yearMonth);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new double[]{rs.getDouble("total_income"), rs.getDouble("total_expense")};
                }
            }
        }
        return new double[]{0.0, 0.0};
    }

    /**
     * Aggregates monthly spending per expense category against its monthly budget limit.
     */
    public List<BudgetStatus> getBudgetStatuses(int userId, String yearMonth) throws SQLException {
        String sql = "SELECT c.id AS category_id, c.name AS category_name, c.monthly_budget, " +
                     "COALESCE(SUM(t.amount), 0) AS spent_amount " +
                     "FROM categories c " +
                     "LEFT JOIN transactions t ON t.category_id = c.id " +
                     "  AND t.user_id = c.user_id " +
                     "  AND t.type = 'EXPENSE' " +
                     "  AND DATE_FORMAT(t.txn_date, '%Y-%m') = ? " +
                     "WHERE c.user_id = ? AND c.type = 'EXPENSE' " +
                     "GROUP BY c.id, c.name, c.monthly_budget " +
                     "ORDER BY spent_amount DESC, c.name ASC";

        List<BudgetStatus> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, yearMonth);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new BudgetStatus(
                            rs.getInt("category_id"),
                            rs.getString("category_name"),
                            rs.getDouble("monthly_budget"),
                            rs.getDouble("spent_amount")
                    ));
                }
            }
        }
        return list;
    }
}
