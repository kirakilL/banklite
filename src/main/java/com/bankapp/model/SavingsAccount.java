package com.bankapp.model;

import com.bankapp.exception.InsufficientFundsException;

/**
 * A savings account: earns interest, but must always keep a minimum
 * balance.
 *
 * Demonstrates that a class can extend one class AND implement an
 * interface at the same time. {@link InterestBearing} marks the
 * capability "earns interest" — checking accounts do not implement it,
 * so interest logic can never be applied to them by mistake.
 */
public class SavingsAccount extends Account implements InterestBearing {

    /** Class-level constants (static final). */
    public static final double MINIMUM_BALANCE = 25.00;
    public static final double DEFAULT_ANNUAL_RATE = 0.045; // 4.5% APR

    /** Per-instance state: each savings account can have its own rate. */
    private final double annualInterestRate;

    public SavingsAccount(String accountNumber, int customerId, double openingBalance) {
        // Constructor chaining across the overloads, then up to super(...).
        this(accountNumber, customerId, openingBalance, DEFAULT_ANNUAL_RATE);
    }

    public SavingsAccount(String accountNumber, int customerId,
                          double openingBalance, double annualInterestRate) {
        super(accountNumber, customerId, openingBalance);
        if (annualInterestRate < 0) {
            throw new IllegalArgumentException("Interest rate cannot be negative.");
        }
        this.annualInterestRate = annualInterestRate;
    }

    /**
     * Savings policy: no overdraft — the balance may never drop below
     * MINIMUM_BALANCE. Same method signature as CheckingAccount.withdraw,
     * completely different behavior: that is polymorphism.
     */
    @Override
    public void withdraw(double amount) throws InsufficientFundsException {
        requirePositive(amount);
        double available = getBalance() - MINIMUM_BALANCE;
        if (amount > available) {
            throw new InsufficientFundsException(getAccountNumber(), amount, Math.max(available, 0));
        }
        debit(amount);
    }

    @Override
    public String getAccountType() {
        return "SAVINGS";
    }

    // ---- InterestBearing implementation -------------------------------

    @Override
    public double getAnnualInterestRate() {
        return annualInterestRate;
    }

    /**
     * Credits one month of simple interest and returns the amount added.
     * MONTHS_IN_YEAR comes from the interface, where fields are
     * implicitly public static final.
     */
    @Override
    public double applyMonthlyInterest() {
        double interest = round(getBalance() * annualInterestRate / MONTHS_IN_YEAR);
        if (interest > 0) {
            deposit(interest);
        }
        return interest;
    }
}
