package com.expense.model;

/**
 * Aggregated monthly spending vs. budget for an expense category.
 */
public class BudgetStatus {
    private int categoryId;
    private String categoryName;
    private double monthlyBudget;
    private double spentAmount;

    public BudgetStatus(int categoryId, String categoryName, double monthlyBudget, double spentAmount) {
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.monthlyBudget = monthlyBudget;
        this.spentAmount = spentAmount;
    }

    public int getCategoryId() { return categoryId; }
    public String getCategoryName() { return categoryName; }
    public double getMonthlyBudget() { return monthlyBudget; }
    public double getSpentAmount() { return spentAmount; }

    public double getUsagePercent() {
        if (monthlyBudget <= 0) return 0;
        return (spentAmount / monthlyBudget) * 100.0;
    }
}
