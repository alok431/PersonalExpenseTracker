package com.expense.model;

/**
 * Represents an income or expense category with an optional monthly budget limit.
 */
public class Category {
    private int id;
    private int userId;
    private String name;
    private String type; // "INCOME" or "EXPENSE"
    private double monthlyBudget;

    public Category() {}

    public Category(int id, int userId, String name, String type, double monthlyBudget) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.type = type;
        this.monthlyBudget = monthlyBudget;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public double getMonthlyBudget() { return monthlyBudget; }
    public void setMonthlyBudget(double monthlyBudget) { this.monthlyBudget = monthlyBudget; }
}
