package com.bankapp.exception;

/**
 * UNCHECKED exception (extends RuntimeException) thrown when a monetary
 * amount is zero or negative.
 *
 * Checked vs. unchecked is a deliberate design choice here:
 * a non-positive amount is a programming/input error that validation
 * should have prevented — like IllegalArgumentException or
 * ArrayIndexOutOfBoundsException — so the compiler does not force every
 * caller to catch it. Business outcomes the caller must plan for
 * (insufficient funds) are checked instead.
 */
public class InvalidAmountException extends RuntimeException {

    public InvalidAmountException(double amount) {
        super(String.format("Amount must be greater than zero (got $%.2f).", amount));
    }
}
