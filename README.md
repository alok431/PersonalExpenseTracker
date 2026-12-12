# Personal Expense & Budget Tracker

A clean, medium-level full-stack web application built with **Core Java 17 (JDK `HttpServer`), JDBC, MySQL 8, and HTML/CSS/JavaScript** — designed to be easy to run, modify, and explain in technical interviews.

## Features
- **User Authentication:** Sign up & sign in with SHA-256 password hashing and `HttpOnly` session cookies (plus a 1-click Demo Account).
- **Income & Expense Tracking:** Add, edit, and delete transactions with server-side validation.
- **Monthly Category Budgets & Alerts:** Set monthly spending limits per expense category, track progress bars (amber at >=80%, red when >100%), and see automatic over-budget alerts.
- **SQL Filtering & Aggregation:** Filter by month (`YYYY-MM`), category, or keyword search; view live total income, total expenses, net balance, and overall budget usage.
- **CSV Export:** Download the selected month's transactions as `expenses-YYYY-MM.csv`.

## Tech Stack
- **Backend:** Java 17 (`com.sun.net.httpserver.HttpServer`, `java.sql.*` JDBC)
- **Database:** MySQL 8.4 (`mysql-connector-j-8.4.0.jar`)
- **Frontend:** HTML5, CSS3, Vanilla JavaScript (`fetch` API)

## Project Structure
```
PersonalExpenseTracker/
├── config.properties              # DB URL, username, password, server port
├── database/
│   └── schema.sql                 # Normalized 3-table schema + demo seed data
├── lib/
│   └── mysql-connector-j-8.4.0.jar
├── src/com/expense/
│   ├── model/                     # User, Category, Transaction, BudgetStatus
│   ├── util/                      # Config, DatabaseConnection, PasswordUtil, JsonUtil
│   ├── dao/                       # UserDAO, CategoryDAO, TransactionDAO
│   └── server/                    # ExpenseServer, ApiHandler
├── web/                           # index.html, styles.css, app.js
├── run.bat                        # Compile & run the Java server
├── start-mysql.bat                # Start local portable MySQL server
└── INTERVIEW_GUIDE.md             # Cognizant interview pitch & Q&A notes
```

## Quick Start
1. Copy `config.example.properties` to `config.properties` and update your MySQL credentials.
2. Ensure MySQL is running (`start-mysql.bat` if using the local MySQL setup in `C:\tools\mysql-8.4.9-winx64`).
3. Load the database schema (only needed once):
   ```powershell
   mysql -u root -proot123 < database\schema.sql
   ```
4. Run the application:
   ```powershell
   .\run.bat
   ```
5. Open **http://localhost:8080** in your browser.
## Demo Login
- **Email:** `alok@example.com`
- **Password:** `demo1234`

## Screenshots

### Sign In & Registration
![Sign In Page](docs/screenshots/login.png)

### Dashboard, Monthly KPIs & Budget Progress Bars
![Dashboard Overview](docs/screenshots/dashboard-overview.png)

### Category Setup & Transactions Table
![Transactions and Filters](docs/screenshots/dashboard-transactions.png)
