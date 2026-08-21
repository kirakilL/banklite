package com.bankapp.model;

/**
 * An immutable record of one ledger entry (deposit, withdrawal, transfer
 * leg, or interest credit) against an account.
 *
 * Implements {@link Comparable} so a List&lt;Transaction&gt; can be sorted
 * with {@code Collections.sort(...)} — newest entries first.
 */
public class Transaction implements Comparable<Transaction> {

    private int id;
    private final int accountId;
    private final TransactionType type;
    private final double amount;
    private final double balanceAfter;
    private final String description;
    private final Integer relatedAccountId; // counterparty account for transfers, else null
    private String createdAt;               // set by the database (DEFAULT datetime('now'))

    // Display-only fields populated by JOIN queries:
    private String accountNumber;
    private String ownerName;

    public Transaction(int accountId, TransactionType type, double amount,
                       double balanceAfter, String description, Integer relatedAccountId) {
        this.accountId = accountId;
        this.type = type;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.description = description;
        this.relatedAccountId = relatedAccountId;
    }

    /** Overloaded constructor for the common case with no counterparty. */
    public Transaction(int accountId, TransactionType type, double amount,
                       double balanceAfter, String description) {
        this(accountId, type, amount, balanceAfter, description, null);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getAccountId() {
        return accountId;
    }

    public TransactionType getType() {
        return type;
    }

    public double getAmount() {
        return amount;
    }

    public double getBalanceAfter() {
        return balanceAfter;
    }

    public String getDescription() {
        return description;
    }

    public Integer getRelatedAccountId() {
        return relatedAccountId;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    /**
     * Natural ordering: newest first. Database ids are assigned in
     * insertion order, so a larger id means a more recent transaction.
     */
    @Override
    public int compareTo(Transaction other) {
        return Integer.compare(other.id, this.id);
    }

    @Override
    public String toString() {
        return String.format("Transaction{id=%d, account=%d, %s $%.2f -> balance $%.2f}",
                id, accountId, type, amount, balanceAfter);
    }
}
