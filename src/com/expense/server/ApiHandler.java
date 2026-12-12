package com.expense.server;

import com.expense.dao.CategoryDAO;
import com.expense.dao.TransactionDAO;
import com.expense.dao.UserDAO;
import com.expense.model.BudgetStatus;
import com.expense.model.Category;
import com.expense.model.Transaction;
import com.expense.model.User;
import com.expense.util.JsonUtil;
import com.expense.util.PasswordUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * REST API handler for authentication, categories, budgets, transactions, and CSV export.
 */
public class ApiHandler implements HttpHandler {
    private static final String SESSION_COOKIE = "EXPENSE_SESSION";
    private final Map<String, Integer> sessions = new ConcurrentHashMap<>();

    private final UserDAO userDAO = new UserDAO();
    private final CategoryDAO categoryDAO = new CategoryDAO();
    private final TransactionDAO transactionDAO = new TransactionDAO();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod().toUpperCase(Locale.ROOT);

        try {
            if ("/api/register".equals(path) && "POST".equals(method)) {
                handleRegister(exchange);
            } else if ("/api/login".equals(path) && "POST".equals(method)) {
                handleLogin(exchange);
            } else if ("/api/logout".equals(path) && "POST".equals(method)) {
                handleLogout(exchange);
            } else if ("/api/me".equals(path) && "GET".equals(method)) {
                handleMe(exchange);
            } else if ("/api/categories".equals(path) && "GET".equals(method)) {
                handleGetCategories(exchange);
            } else if ("/api/categories".equals(path) && "POST".equals(method)) {
                handleCreateCategory(exchange);
            } else if ("/api/categories/budget".equals(path) && "PUT".equals(method)) {
                handleUpdateBudget(exchange);
            } else if ("/api/transactions".equals(path) && "GET".equals(method)) {
                handleGetTransactions(exchange);
            } else if ("/api/transactions".equals(path) && "POST".equals(method)) {
                handleCreateTransaction(exchange);
            } else if ("/api/transactions".equals(path) && "PUT".equals(method)) {
                handleUpdateTransaction(exchange);
            } else if ("/api/transactions".equals(path) && "DELETE".equals(method)) {
                handleDeleteTransaction(exchange);
            } else if ("/api/summary".equals(path) && "GET".equals(method)) {
                handleSummary(exchange);
            } else if ("/api/export".equals(path) && "GET".equals(method)) {
                handleExportCsv(exchange);
            } else {
                sendJson(exchange, 404, JsonUtil.errorJson("Endpoint not found"));
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            sendJson(exchange, 500, JsonUtil.errorJson("Database error: " + ex.getMessage()));
        } catch (Exception ex) {
            ex.printStackTrace();
            sendJson(exchange, 400, JsonUtil.errorJson("Invalid request: " + ex.getMessage()));
        }
    }

    private void handleRegister(HttpExchange exchange) throws IOException, SQLException {
        Map<String, String> body = readJsonBody(exchange);
        String fullName = trimOrEmpty(body.get("fullName"));
        String email = trimOrEmpty(body.get("email")).toLowerCase(Locale.ROOT);
        String password = body.get("password");

        if (fullName.length() < 2) {
            sendJson(exchange, 400, JsonUtil.errorJson("Full name must be at least 2 characters."));
            return;
        }
        if (!email.contains("@") || !email.contains(".")) {
            sendJson(exchange, 400, JsonUtil.errorJson("Please enter a valid email address."));
            return;
        }
        if (password == null || password.length() < 6) {
            sendJson(exchange, 400, JsonUtil.errorJson("Password must be at least 6 characters."));
            return;
        }
        if (userDAO.findByEmail(email) != null) {
            sendJson(exchange, 409, JsonUtil.errorJson("An account with this email already exists."));
            return;
        }

        User user = userDAO.createUser(fullName, email, PasswordUtil.sha256(password));
        createSessionCookie(exchange, user.getId());
        sendJson(exchange, 201, userJson(user));
    }

    private void handleLogin(HttpExchange exchange) throws IOException, SQLException {
        Map<String, String> body = readJsonBody(exchange);
        String email = trimOrEmpty(body.get("email")).toLowerCase(Locale.ROOT);
        String password = body.get("password");

        if (email.isEmpty() || password == null || password.isEmpty()) {
            sendJson(exchange, 400, JsonUtil.errorJson("Email and password are required."));
            return;
        }

        User user = userDAO.findByEmail(email);
        if (user == null || !user.getPasswordHash().equals(PasswordUtil.sha256(password))) {
            sendJson(exchange, 401, JsonUtil.errorJson("Invalid email or password."));
            return;
        }

        createSessionCookie(exchange, user.getId());
        sendJson(exchange, 200, userJson(user));
    }

    private void handleLogout(HttpExchange exchange) throws IOException {
        String token = extractCookie(exchange, SESSION_COOKIE);
        if (token != null) {
            sessions.remove(token);
        }
        exchange.getResponseHeaders().add("Set-Cookie",
                SESSION_COOKIE + "=; Path=/; HttpOnly; Max-Age=0; SameSite=Lax");
        sendJson(exchange, 200, "{\"ok\":true}");
    }

    private void handleMe(HttpExchange exchange) throws IOException, SQLException {
        User user = requireAuth(exchange);
        if (user == null) return;
        sendJson(exchange, 200, userJson(user));
    }

    private void handleGetCategories(HttpExchange exchange) throws IOException, SQLException {
        User user = requireAuth(exchange);
        if (user == null) return;
        List<Category> categories = categoryDAO.findByUser(user.getId());
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < categories.size(); i++) {
            Category c = categories.get(i);
            if (i > 0) sb.append(",");
            sb.append(categoryJson(c));
        }
        sb.append("]");
        sendJson(exchange, 200, sb.toString());
    }

    private void handleCreateCategory(HttpExchange exchange) throws IOException, SQLException {
        User user = requireAuth(exchange);
        if (user == null) return;

        Map<String, String> body = readJsonBody(exchange);
        String name = trimOrEmpty(body.get("name"));
        String type = trimOrEmpty(body.get("type")).toUpperCase(Locale.ROOT);
        double budget = parseDoubleOrDefault(body.get("monthlyBudget"), 0.0);

        if (name.isEmpty()) {
            sendJson(exchange, 400, JsonUtil.errorJson("Category name is required."));
            return;
        }
        if (!"INCOME".equals(type) && !"EXPENSE".equals(type)) {
            sendJson(exchange, 400, JsonUtil.errorJson("Type must be INCOME or EXPENSE."));
            return;
        }

        try {
            Category created = categoryDAO.create(user.getId(), name, type, "INCOME".equals(type) ? 0.0 : budget);
            sendJson(exchange, 201, categoryJson(created));
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) {
                sendJson(exchange, 409, JsonUtil.errorJson("Category already exists for this type."));
            } else {
                throw e;
            }
        }
    }

    private void handleUpdateBudget(HttpExchange exchange) throws IOException, SQLException {
        User user = requireAuth(exchange);
        if (user == null) return;

        Map<String, String> body = readJsonBody(exchange);
        int categoryId = parseIntOrDefault(body.get("categoryId"), -1);
        double monthlyBudget = parseDoubleOrDefault(body.get("monthlyBudget"), -1);

        if (categoryId <= 0 || monthlyBudget < 0) {
            sendJson(exchange, 400, JsonUtil.errorJson("Valid categoryId and non-negative monthlyBudget are required."));
            return;
        }

        boolean updated = categoryDAO.updateBudget(categoryId, user.getId(), monthlyBudget);
        if (!updated) {
            sendJson(exchange, 404, JsonUtil.errorJson("Expense category not found."));
            return;
        }
        sendJson(exchange, 200, "{\"ok\":true}");
    }

    private void handleGetTransactions(HttpExchange exchange) throws IOException, SQLException {
        User user = requireAuth(exchange);
        if (user == null) return;

        Map<String, String> query = parseQueryParams(exchange.getRequestURI().getRawQuery());
        String month = resolveYearMonth(query.get("month"));
        Integer categoryId = parseNullablePositiveInt(query.get("categoryId"));
        String search = query.get("search");

        List<Transaction> list = transactionDAO.findByUserAndMonth(user.getId(), month, categoryId, search);
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(transactionJson(list.get(i)));
        }
        sb.append("]");
        sendJson(exchange, 200, sb.toString());
    }

    private void handleCreateTransaction(HttpExchange exchange) throws IOException, SQLException {
        User user = requireAuth(exchange);
        if (user == null) return;

        Transaction txn = validateAndBuildTransaction(user.getId(), readJsonBody(exchange), false);
        if (txn == null) {
            sendJson(exchange, 400, JsonUtil.errorJson("Invalid transaction fields (check category, amount > 0, date YYYY-MM-DD)."));
            return;
        }

        Transaction created = transactionDAO.create(txn);
        sendJson(exchange, 201, transactionJson(created));
    }

    private void handleUpdateTransaction(HttpExchange exchange) throws IOException, SQLException {
        User user = requireAuth(exchange);
        if (user == null) return;

        Transaction txn = validateAndBuildTransaction(user.getId(), readJsonBody(exchange), true);
        if (txn == null) {
            sendJson(exchange, 400, JsonUtil.errorJson("Invalid transaction fields for update."));
            return;
        }

        boolean updated = transactionDAO.update(txn);
        if (!updated) {
            sendJson(exchange, 404, JsonUtil.errorJson("Transaction not found."));
            return;
        }
        sendJson(exchange, 200, transactionJson(txn));
    }

    private void handleDeleteTransaction(HttpExchange exchange) throws IOException, SQLException {
        User user = requireAuth(exchange);
        if (user == null) return;

        Map<String, String> query = parseQueryParams(exchange.getRequestURI().getRawQuery());
        int id = parseIntOrDefault(query.get("id"), -1);
        if (id <= 0) {
            sendJson(exchange, 400, JsonUtil.errorJson("Transaction id is required."));
            return;
        }

        boolean deleted = transactionDAO.delete(id, user.getId());
        if (!deleted) {
            sendJson(exchange, 404, JsonUtil.errorJson("Transaction not found."));
            return;
        }
        sendJson(exchange, 200, "{\"ok\":true}");
    }

    private void handleSummary(HttpExchange exchange) throws IOException, SQLException {
        User user = requireAuth(exchange);
        if (user == null) return;

        Map<String, String> query = parseQueryParams(exchange.getRequestURI().getRawQuery());
        String month = resolveYearMonth(query.get("month"));

        double[] totals = transactionDAO.getMonthlyTotals(user.getId(), month);
        double totalIncome = totals[0];
        double totalExpense = totals[1];
        double netBalance = totalIncome - totalExpense;

        List<BudgetStatus> budgets = transactionDAO.getBudgetStatuses(user.getId(), month);
        double totalBudget = 0.0;
        for (BudgetStatus b : budgets) {
            totalBudget += b.getMonthlyBudget();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"month\":").append(JsonUtil.quote(month)).append(",");
        sb.append("\"totalIncome\":").append(formatAmount(totalIncome)).append(",");
        sb.append("\"totalExpense\":").append(formatAmount(totalExpense)).append(",");
        sb.append("\"netBalance\":").append(formatAmount(netBalance)).append(",");
        sb.append("\"totalBudget\":").append(formatAmount(totalBudget)).append(",");
        sb.append("\"budgets\":[");
        for (int i = 0; i < budgets.size(); i++) {
            BudgetStatus b = budgets.get(i);
            if (i > 0) sb.append(",");
            sb.append("{")
              .append("\"categoryId\":").append(b.getCategoryId()).append(",")
              .append("\"categoryName\":").append(JsonUtil.quote(b.getCategoryName())).append(",")
              .append("\"monthlyBudget\":").append(formatAmount(b.getMonthlyBudget())).append(",")
              .append("\"spentAmount\":").append(formatAmount(b.getSpentAmount())).append(",")
              .append("\"usagePercent\":").append(String.format(Locale.US, "%.1f", b.getUsagePercent()))
              .append("}");
        }
        sb.append("]}");
        sendJson(exchange, 200, sb.toString());
    }

    private void handleExportCsv(HttpExchange exchange) throws IOException, SQLException {
        User user = requireAuth(exchange);
        if (user == null) return;

        Map<String, String> query = parseQueryParams(exchange.getRequestURI().getRawQuery());
        String month = resolveYearMonth(query.get("month"));
        List<Transaction> list = transactionDAO.findByUserAndMonth(user.getId(), month, null, null);

        StringBuilder csv = new StringBuilder("Date,Type,Category,Description,Amount\n");
        for (Transaction t : list) {
            csv.append(csvEscape(t.getTxnDate())).append(",")
               .append(csvEscape(t.getType())).append(",")
               .append(csvEscape(t.getCategoryName())).append(",")
               .append(csvEscape(t.getDescription())).append(",")
               .append(formatAmount(t.getAmount())).append("\n");
        }

        byte[] bytes = csv.toString().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/csv; charset=utf-8");
        exchange.getResponseHeaders().set("Content-Disposition",
                "attachment; filename=\"expenses-" + month + ".csv\"");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private Transaction validateAndBuildTransaction(int userId, Map<String, String> body, boolean requireId)
            throws SQLException {
        int id = parseIntOrDefault(body.get("id"), -1);
        if (requireId && id <= 0) return null;

        int categoryId = parseIntOrDefault(body.get("categoryId"), -1);
        double amount = parseDoubleOrDefault(body.get("amount"), -1);
        String description = trimOrEmpty(body.get("description"));
        String txnDate = trimOrEmpty(body.get("txnDate"));

        if (categoryId <= 0 || amount <= 0 || description.isEmpty()) {
            return null;
        }
        try {
            LocalDate.parse(txnDate);
        } catch (DateTimeParseException e) {
            return null;
        }

        Category category = categoryDAO.findByIdAndUser(categoryId, userId);
        if (category == null) {
            return null;
        }

        Transaction txn = new Transaction();
        txn.setId(id);
        txn.setUserId(userId);
        txn.setCategoryId(category.getId());
        txn.setCategoryName(category.getName());
        txn.setType(category.getType());
        txn.setAmount(amount);
        txn.setDescription(description);
        txn.setTxnDate(txnDate);
        return txn;
    }

    private User requireAuth(HttpExchange exchange) throws IOException, SQLException {
        String token = extractCookie(exchange, SESSION_COOKIE);
        Integer userId = (token != null) ? sessions.get(token) : null;
        if (userId == null) {
            sendJson(exchange, 401, JsonUtil.errorJson("Please sign in to continue."));
            return null;
        }
        User user = userDAO.findById(userId);
        if (user == null) {
            sessions.remove(token);
            sendJson(exchange, 401, JsonUtil.errorJson("Session expired. Please sign in again."));
            return null;
        }
        return user;
    }

    private void createSessionCookie(HttpExchange exchange, int userId) {
        String token = UUID.randomUUID().toString();
        sessions.put(token, userId);
        exchange.getResponseHeaders().add("Set-Cookie",
                SESSION_COOKIE + "=" + token + "; Path=/; HttpOnly; SameSite=Lax");
    }

    private static String extractCookie(HttpExchange exchange, String name) {
        List<String> cookies = exchange.getRequestHeaders().get("Cookie");
        if (cookies == null) return null;
        for (String header : cookies) {
            for (String part : header.split(";")) {
                String[] kv = part.trim().split("=", 2);
                if (kv.length == 2 && name.equals(kv[0].trim())) {
                    return kv[1].trim();
                }
            }
        }
        return null;
    }

    private static Map<String, String> readJsonBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            String raw = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            return JsonUtil.parseFlatObject(raw);
        }
    }

    private static Map<String, String> parseQueryParams(String rawQuery) {
        Map<String, String> map = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) return map;
        for (String pair : rawQuery.split("&")) {
            String[] kv = pair.split("=", 2);
            String k = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String v = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            map.put(k, v);
        }
        return map;
    }

    private static String resolveYearMonth(String rawMonth) {
        if (rawMonth != null && !rawMonth.isBlank()) {
            try {
                return YearMonth.parse(rawMonth.trim()).toString();
            } catch (DateTimeParseException ignored) {
                // Fall back to current month
            }
        }
        return YearMonth.now().toString();
    }

    private static String userJson(User u) {
        return "{\"id\":" + u.getId()
                + ",\"fullName\":" + JsonUtil.quote(u.getFullName())
                + ",\"email\":" + JsonUtil.quote(u.getEmail()) + "}";
    }

    private static String categoryJson(Category c) {
        return "{\"id\":" + c.getId()
                + ",\"name\":" + JsonUtil.quote(c.getName())
                + ",\"type\":" + JsonUtil.quote(c.getType())
                + ",\"monthlyBudget\":" + formatAmount(c.getMonthlyBudget()) + "}";
    }

    private static String transactionJson(Transaction t) {
        return "{\"id\":" + t.getId()
                + ",\"categoryId\":" + t.getCategoryId()
                + ",\"categoryName\":" + JsonUtil.quote(t.getCategoryName())
                + ",\"amount\":" + formatAmount(t.getAmount())
                + ",\"type\":" + JsonUtil.quote(t.getType())
                + ",\"description\":" + JsonUtil.quote(t.getDescription())
                + ",\"txnDate\":" + JsonUtil.quote(t.getTxnDate()) + "}";
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String trimOrEmpty(String s) {
        return s == null ? "" : s.trim();
    }

    private static int parseIntOrDefault(String s, int def) {
        if (s == null || s.isBlank()) return def;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static Integer parseNullablePositiveInt(String s) {
        int val = parseIntOrDefault(s, -1);
        return val > 0 ? val : null;
    }

    private static double parseDoubleOrDefault(String s, double def) {
        if (s == null || s.isBlank()) return def;
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String formatAmount(double val) {
        return String.format(Locale.US, "%.2f", val);
    }

    private static String csvEscape(String val) {
        if (val == null) return "";
        String escaped = val.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
