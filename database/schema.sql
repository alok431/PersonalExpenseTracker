-- Personal Expense & Budget Tracker - MySQL Schema & Seed Data
-- Run: mysql -u root -p < database/schema.sql

CREATE DATABASE IF NOT EXISTS expense_tracker
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE expense_tracker;

-- 1. Users Table
CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 2. Categories Table (user-specific categories + optional monthly budget limit)
CREATE TABLE IF NOT EXISTS categories (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    name VARCHAR(60) NOT NULL,
    type ENUM('INCOME', 'EXPENSE') NOT NULL,
    monthly_budget DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    CONSTRAINT fk_category_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE CASCADE,
    CONSTRAINT uq_user_category UNIQUE (user_id, name, type)
);

-- 3. Transactions Table
CREATE TABLE IF NOT EXISTS transactions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    category_id INT NOT NULL,
    amount DECIMAL(10, 2) NOT NULL CHECK (amount > 0),
    type ENUM('INCOME', 'EXPENSE') NOT NULL,
    description VARCHAR(255) NOT NULL,
    txn_date DATE NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_txn_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_txn_category
        FOREIGN KEY (category_id) REFERENCES categories(id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_txn_user_date ON transactions(user_id, txn_date);

-- Demo User: email = alok@example.com | password = demo1234
-- SHA-256("demo1234") = 0ead2060b65992dca4769af601a1b3a35ef38cfad2c2c465bb160ea764157c5d
INSERT INTO users (id, full_name, email, password_hash)
VALUES (1, 'Alok Kumar Saw', 'alok@example.com', '0ead2060b65992dca4769af601a1b3a35ef38cfad2c2c465bb160ea764157c5d')
ON DUPLICATE KEY UPDATE full_name = VALUES(full_name), password_hash = VALUES(password_hash);

-- Default Categories for Demo User
INSERT IGNORE INTO categories (id, user_id, name, type, monthly_budget) VALUES
(1, 1, 'Allowance / Salary', 'INCOME', 0.00),
(2, 1, 'Freelance / Bonus', 'INCOME', 0.00),
(3, 1, 'Food & Dining', 'EXPENSE', 4500.00),
(4, 1, 'Rent & Hostel', 'EXPENSE', 6500.00),
(5, 1, 'Travel & Commute', 'EXPENSE', 1800.00),
(6, 1, 'Books & Courses', 'EXPENSE', 1500.00),
(7, 1, 'Utilities & Recharge', 'EXPENSE', 1200.00),
(8, 1, 'Entertainment', 'EXPENSE', 1500.00);

-- Sample Current-Month Transactions for Demo User (idempotent check via count)
INSERT INTO transactions (user_id, category_id, amount, type, description, txn_date)
SELECT 1, 1, 18000.00, 'INCOME', 'Monthly Allowance & Stipend', DATE_FORMAT(CURDATE(), '%Y-%m-01')
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE user_id = 1);

INSERT INTO transactions (user_id, category_id, amount, type, description, txn_date)
SELECT 1, 4, 6500.00, 'EXPENSE', 'Hostel & Mess Rent', DATE_FORMAT(CURDATE(), '%Y-%m-02')
WHERE (SELECT COUNT(*) FROM transactions WHERE user_id = 1) = 1;

INSERT INTO transactions (user_id, category_id, amount, type, description, txn_date)
SELECT 1, 3, 1450.00, 'EXPENSE', 'Groceries & Canteen Meals', DATE_FORMAT(CURDATE(), '%Y-%m-04')
WHERE (SELECT COUNT(*) FROM transactions WHERE user_id = 1) = 2;

INSERT INTO transactions (user_id, category_id, amount, type, description, txn_date)
SELECT 1, 5, 620.00, 'EXPENSE', 'Metro & Auto Commute', DATE_FORMAT(CURDATE(), '%Y-%m-05')
WHERE (SELECT COUNT(*) FROM transactions WHERE user_id = 1) = 3;

INSERT INTO transactions (user_id, category_id, amount, type, description, txn_date)
SELECT 1, 6, 999.00, 'EXPENSE', 'Java & SQL Interview Prep Book', DATE_FORMAT(CURDATE(), '%Y-%m-06')
WHERE (SELECT COUNT(*) FROM transactions WHERE user_id = 1) = 4;

INSERT INTO transactions (user_id, category_id, amount, type, description, txn_date)
SELECT 1, 7, 599.00, 'EXPENSE', 'Broadband & Mobile Recharge', DATE_FORMAT(CURDATE(), '%Y-%m-07')
WHERE (SELECT COUNT(*) FROM transactions WHERE user_id = 1) = 5;

INSERT INTO transactions (user_id, category_id, amount, type, description, txn_date)
SELECT 1, 3, 2100.00, 'EXPENSE', 'Weekend Dinner with Friends', DATE_FORMAT(CURDATE(), '%Y-%m-08')
WHERE (SELECT COUNT(*) FROM transactions WHERE user_id = 1) = 6;
