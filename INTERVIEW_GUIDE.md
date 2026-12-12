# Cognizant On-Campus Interview Guide: Personal Expense & Budget Tracker

Use this sheet to explain your project clearly in 2–3 minutes and answer follow-up questions with confidence.

---

## 1. 60-Second Project Pitch
> "I built a **Personal Expense & Budget Tracker** using **Core Java (JDK HttpServer), JDBC, MySQL, and HTML/CSS/JavaScript**.
> It allows users to register and log in, add income and expense transactions, set monthly budget limits per category, get alerts when spending crosses a category limit, filter transactions by month/category/keyword, and export monthly reports to CSV.
> I intentionally avoided heavy frameworks so I could focus on clean **OOP design**, **layered architecture (Model–DAO–Server)**, **JDBC `PreparedStatement` security**, and **normalized MySQL queries**."

---

## 2. Architecture & Package Structure (Easy to Draw on a Whiteboard)
```
Browser (HTML + CSS + Vanilla JS)
        │  HTTP / JSON (fetch API)
        ▼
Java Server Layer (com.expense.server)
  ├── ExpenseServer.java   -> Built-in JDK HttpServer serving static files & /api/*
  └── ApiHandler.java      -> Validates inputs, manages sessions, routes REST calls
        │
        ▼
DAO Layer (com.expense.dao)
  ├── UserDAO.java         -> Login, registration + atomic category seeding (transaction)
  ├── CategoryDAO.java     -> Fetch/create categories, update monthly budgets
  └── TransactionDAO.java  -> CRUD + SQL SUM/GROUP BY/JOIN aggregations
        │
        ▼
MySQL Database (expense_tracker)
  ├── users
  ├── categories
  └── transactions
```

---

## 3. Key OOP & Java Concepts Used (Interview Questions)
1. **Encapsulation:** Model classes (`User`, `Category`, `Transaction`, `BudgetStatus`) keep fields `private` and expose getters/setters and business helpers like `BudgetStatus.getUsagePercent()`.
2. **Separation of Concerns (DAO Pattern):** All SQL queries stay inside `dao/` classes, while `ApiHandler` handles HTTP/JSON and validation.
3. **Exception Handling & Resource Management:** Every JDBC call uses **try-with-resources** (`try (Connection conn = ...; PreparedStatement ps = ...)`) so connections, statements, and result sets close automatically without memory leaks.
4. **Transactions (`commit` / `rollback`):** In `UserDAO.createUser()`, inserting the user and seeding default categories runs inside `conn.setAutoCommit(false)` so either both succeed or both roll back.
5. **Security Basics:**
   - Passwords are hashed using **SHA-256** (`PasswordUtil.sha256`) instead of plain text.
   - All SQL queries use **`PreparedStatement`** (`?` placeholders) to prevent **SQL Injection**.
   - Session tokens are stored in `HttpOnly` cookies, and every query checks `user_id = ?` so one user cannot view or edit another user's records.

---

## 4. Key MySQL & DBMS Concepts Used (Interview Questions)
1. **Normalized 3-Table Schema:**
   - `users (1) ───< categories (N)` via `fk_category_user` (`ON DELETE CASCADE`)
   - `users (1) ───< transactions (N)` via `fk_txn_user` (`ON DELETE CASCADE`)
   - `categories (1) ───< transactions (N)` via `fk_txn_category` (`ON DELETE RESTRICT` so a category with transactions isn't accidentally wiped)
2. **Constraints & Indexing:**
   - `UNIQUE (email)` on `users`
   - `UNIQUE (user_id, name, type)` on `categories`
   - `CHECK (amount > 0)` on `transactions`
   - Composite index `idx_txn_user_date (user_id, txn_date)` to speed up monthly filtering.
3. **Important SQL Queries in This Project:**
   - **INNER JOIN:** Fetching transactions with their category names (`transactions t INNER JOIN categories c ON t.category_id = c.id`).
   - **Conditional Aggregation:** Computing monthly income and expense totals in a single scan using `SUM(CASE WHEN type = 'INCOME' THEN amount ELSE 0 END)`.
   - **LEFT JOIN + GROUP BY:** Computing budget vs. spent amount for every expense category—even categories with zero transactions this month!

---

## 5. Common Follow-Up Questions & Crisp Answers
- **Q: Why didn't you use Spring Boot or React?**
  *A: I wanted to master core Java, JDBC, HTTP request handling, and SQL fundamentals first without framework magic hiding how connections, JSON parsing, and SQL queries actually work.*
- **Q: What challenge did you face and how did you solve it?**
  *A: When rendering monthly budget bars, an `INNER JOIN` skipped categories that had 0 expenses in the selected month. Switching to a `LEFT JOIN` with `COALESCE(SUM(t.amount), 0)` and putting the date filter inside the `ON` clause fixed it so all categories appear accurately.*
- **Q: How would you scale this in production?**
  *A: Add a connection pool like HikariCP instead of opening a new `DriverManager` connection per request, move session storage to Redis or JWT, and upgrade password hashing to BCrypt/Argon2 with per-user salts.*
