package com.bankapp.exception;

/**
 * Checked exception thrown when a withdrawal or transfer asks for more
 * money than the account's rules allow.
 *
 * Carries the numbers involved so the caller (and the API response) can
 * explain exactly why the operation failed — a custom exception can hold
 * any extra state that is useful to whoever catches it.
 */
public class InsufficientFundsException extends BankException {

    private final double requested;
    private final double available;

    public InsufficientFundsException(String accountNumber, double requested, double available) {
        super(String.format(
                "Insufficient funds in account %s: requested $%.2f but only $%.2f is available.",
                accountNumber, requested, available));
        this.requested = requested;
        this.available = available;
    }

    public double getRequested() {
        return requested;
    }

    public double getAvailable() {
        return available;
    }
}
