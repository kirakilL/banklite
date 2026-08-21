package com.bankapp.model;

import com.bankapp.exception.InsufficientFundsException;

/**
 * A checking account: everyday spending account that allows a small
 * overdraft.
 *
 * Demonstrates inheritance ({@code extends Account}) and runtime
 * polymorphism: {@link #withdraw(double)} overrides the abstract method
 * declared in {@link Account} with a checking-specific policy.
 */
public class CheckingAccount extends Account {

    /**
     * static final = a class-level constant: one copy shared by every
     * CheckingAccount, and it can never be reassigned.
     * The account may go negative, but never below -OVERDRAFT_LIMIT.
     */
    public static final double OVERDRAFT_LIMIT = 500.00;

    public CheckingAccount(String accountNumber, int customerId) {
        // super(...) invokes the parent class constructor.
        super(accountNumber, customerId);
    }

    /** Overloaded constructor for an account opened with a starting balance. */
    public CheckingAccount(String accountNumber, int customerId, double openingBalance) {
        super(accountNumber, customerId, openingBalance);
    }

    /**
     * Checking policy: the withdrawal may dip into the overdraft, so the
     * available funds are balance + OVERDRAFT_LIMIT.
     */
    @Override
    public void withdraw(double amount) throws InsufficientFundsException {
        requirePositive(amount);
        double available = getBalance() + OVERDRAFT_LIMIT;
        if (amount > available) {
            // 'throw' raises the exception; the method's 'throws' clause
            // passes responsibility for handling it to the caller.
            throw new InsufficientFundsException(getAccountNumber(), amount, available);
        }
        debit(amount);
    }

    @Override
    public String getAccountType() {
        return "CHECKING";
    }
}
