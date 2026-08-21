package com.bankapp.model;

import com.bankapp.exception.InsufficientFundsException;
import com.bankapp.exception.InvalidAmountException;

/**
 * Abstract base class for every account type in the bank.
 *
 * This class is the heart of the object-oriented design:
 *
 * - Abstraction: {@code Account} defines WHAT every account can do
 *   (deposit, withdraw, report its type) while hiding HOW. The parts that
 *   differ by product — the withdrawal policy — are left abstract for
 *   subclasses to define. You can never do {@code new Account(...)}.
 *
 * - Encapsulation: {@code balance} is private. Nothing outside this class
 *   can set it directly; money only moves through {@link #deposit(double)},
 *   {@link #withdraw(double)} and the protected {@link #debit(double)}
 *   helper, all of which enforce the business rules.
 *
 * - Inheritance and polymorphism: {@link CheckingAccount} and
 *   {@link SavingsAccount} extend this class and override
 *   {@code withdraw}. Code that holds an {@code Account} reference calls
 *   {@code account.withdraw(...)} and the JVM dispatches to the right
 *   subclass implementation at runtime.
 */
public abstract class Account {

    private int id;
    private final String accountNumber;   // final: assigned once, never reassigned
    private final int customerId;
    private double balance;
    private String ownerName;             // display-only, populated by JOIN queries

    /**
     * Constructor chaining with {@code this(...)}: this two-argument
     * constructor delegates to the full constructor with a zero opening
     * balance, so the validation logic lives in exactly one place.
     */
    protected Account(String accountNumber, int customerId) {
        this(accountNumber, customerId, 0.0);
    }

    /**
     * Constructors are protected: only subclasses may call them (via
     * {@code super(...)}), which reinforces that Account itself is
     * never instantiated directly.
     */
    protected Account(String accountNumber, int customerId, double openingBalance) {
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new IllegalArgumentException("Account number is required.");
        }
        if (openingBalance < 0) {
            throw new InvalidAmountException(openingBalance);
        }
        this.accountNumber = accountNumber;
        this.customerId = customerId;
        this.balance = round(openingBalance);
    }

    /**
     * Depositing works the same for every account type, so the behavior is
     * implemented once here and inherited by all subclasses.
     */
    public void deposit(double amount) {
        requirePositive(amount);
        balance = round(balance + amount);
    }

    /**
     * Withdrawal rules differ by account type (overdraft vs. minimum
     * balance), so each subclass must supply its own implementation.
     *
     * Declares a checked exception with {@code throws}: any caller is
     * forced by the compiler to handle the possibility of failure.
     */
    public abstract void withdraw(double amount) throws InsufficientFundsException;

    /** e.g. "CHECKING" or "SAVINGS" — each subclass identifies itself. */
    public abstract String getAccountType();

    /**
     * Protected + final: subclasses use this to reduce the balance inside
     * their own withdraw() logic, but they cannot override it and bypass
     * the rounding rule. This is the only way the balance ever goes down.
     */
    protected final void debit(double amount) {
        balance = round(balance - amount);
    }

    /** Shared validation used by this class and its subclasses. */
    protected static void requirePositive(double amount) {
        if (amount <= 0) {
            throw new InvalidAmountException(amount);
        }
    }

    /**
     * static: utility that belongs to the class, not to any one instance.
     * Keeps every monetary value rounded to 2 decimal places.
     */
    protected static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public int getId() {
        return id;
    }

    /** The DAO sets the id after the database generates it. */
    public void setId(int id) {
        this.id = id;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public int getCustomerId() {
        return customerId;
    }

    public double getBalance() {
        return balance;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    @Override
    public String toString() {
        return String.format("%s %s [customer %d] balance=$%.2f",
                getAccountType(), accountNumber, customerId, balance);
    }
}
