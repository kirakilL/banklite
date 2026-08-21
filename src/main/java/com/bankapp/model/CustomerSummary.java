package com.bankapp.model;

/**
 * Read-only view object produced by an aggregate SQL query
 * (LEFT JOIN + GROUP BY): one row per customer with the number of
 * accounts they hold and their combined balance.
 *
 * Customers with zero accounts still appear — that is exactly what a
 * LEFT JOIN guarantees and an INNER JOIN would not.
 */
public class CustomerSummary {

    private final int id;
    private final String fullName;
    private final String email;
    private final int accountCount;
    private final double totalBalance;

    public CustomerSummary(int id, String fullName, String email,
                           int accountCount, double totalBalance) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.accountCount = accountCount;
        this.totalBalance = totalBalance;
    }

    public int getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public int getAccountCount() {
        return accountCount;
    }

    public double getTotalBalance() {
        return totalBalance;
    }
}
